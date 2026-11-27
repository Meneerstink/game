"""Generate reviewed server task data from the pinned SLAYER-99 Wiki census.

Does not import assets, touch monster stats/drops, or rewrite the baseline census.
Excluded rows are explicit review work for Claude, never invented substitutes.
"""
import csv
import json
import re
from pathlib import Path
from census import ROOT, SOURCES, norm, links

base = ROOT / 'game/plugins/src/main/resources/slayer99'
base.mkdir(parents=True, exist_ok=True)
rows = json.loads((SOURCES.parent / 'tasks.json').read_text(encoding='utf-8'))
npcs = json.loads((SOURCES.parent / 'local-npcs.json').read_text(encoding='utf-8'))
enum_file = ROOT / 'game/src/main/kotlin/gg/rsmod/game/model/combat/SlayerAssignment.kt'
enum_text = enum_file.read_text()
declared = re.findall(r'(\w+)\("([^"]+)"\)', enum_text)
assert len({k for k,v in declared}) == len(declared), 'duplicate SlayerAssignment enum entry'
enums = {norm(v): k for k, v in re.findall(r'(\w+)\("([^"]+)"\)', enum_text)}
enums.update({norm('Lizards'): 'DESERT_LIZARD', norm('Ankou'): 'ANKOU', norm('Bloodveld'): 'BLOODVELD'})
quest_text = (ROOT / 'game/plugins/src/main/kotlin/gg/rsmod/plugins/content/quests/QuestList.kt').read_text()
quests = set(re.findall(r'QuestListEntry\(\d+, "([^"]+)"', quest_text))
aliases = {'Dragon Slayer I':'Dragon Slayer', 'Desert Treasure I':'Desert Treasure', "Mourning's End Part II":"Mourning's Ends Part II", 'Fairytale II - Cure a Queen':'Fairy Tale II - Cure a Queen'}
parked = {'Drakes','Wyrms','Lizardmen','Lesser Nagua','Custodian stalker','Gryphons','Aquanites','Frost dragons','Warped creatures','Fossil Island Wyverns','Araxytes','Smoke devils','Smoke Devils','Mutated zygomites','Mutated Zygomites','Scabarites','Terror dogs','Wall beasts'}
unlocks = {'Aviansie':'Watch the Birdie','Basilisks':'Basilocked','Red dragons':'Seeing Red','TzHaar':'Hot Stuff','Vampyres':'Actual Vampyre Slayer'}

# Global task list carries the complete list of named alternatives and superiors.
global_alts = {}
for block in (SOURCES / 'Slayer_task.wiki').read_text(encoding='utf-8').split('\n|-'):
    match = re.search(r'\[\[Slayer task/([^]|]+)', block)
    if not match:
        continue
    cells = re.split(r'\n\|(?=[^\-}])', block)
    if len(cells) > 3:
        global_alts[norm(match[1])] = links(cells[3])

names = {}
new = {}
for t in rows:
    key = norm(t['name'])
    if key not in enums:
        enum = re.sub(r'[^A-Z0-9]+', '_', t['name'].upper()).strip('_')
        enums[key] = enum
        if enum not in {k for k,v in declared}: new[enum] = t['name']
    enum = enums[key]
    candidates = set(norm(x.split('/')[-1]) for x in t['alternatives'] + global_alts.get(key, [])) | {key}
    # Lizards have local native desert/small variants; named in the Wiki category.
    if enum == 'DESERT_LIZARD': candidates |= {norm(x) for x in ['Desert lizard','Small lizard','Lizard']}
    if enum == 'WEREWOLVES': candidates.add(norm('Werewolf'))
    if enum == 'TZHAAR': candidates = {norm(x) for x in ['TzHaar-Hur','TzHaar-Mej','TzHaar-Xil','TzHaar-Ket']}
    found = {v['name'].lower() for v in npcs.values() if norm(v['name']) in candidates and 'Attack' in v['ops']}
    names.setdefault(enum, set()).update(found)

if new:
    closing = enum_text.rfind('}')
    enum_text = enum_text[:closing] + '\n    // SLAYER-99: identifiers from pinned OSRS task tables (existing saves keep their old identifiers).\n' + ''.join(
        '    ' + k + '(' + json.dumps(v) + '),\n' for k,v in new.items()) + enum_text[closing:]
    enum_file.write_text(enum_text, encoding='utf-8')

excluded = []
accepted = []
for t in rows:
    if t['master'] in ['Steve','Krystilia']:
        continue
    enum = enums[norm(t['name'])]
    reason = None
    if t['name'] in parked or 'Sailing' in t['skills']: reason = 'geparkeerd gebied / nieuwe content'
    elif t['name'] == 'Boss' or 'Wilderness bosses' in t['name']: reason = 'boss-keuzepool apart; geen verzonnen selectie'
    elif not names[enum]: reason = 'geen lokale attackable npc'
    req = re.sub(r'\{\{CiteTwitter.*', '', t['requirements'])
    quest_names = []
    if 'completion' in req.lower() or 'started' in req.lower():
        quest_names = [aliases.get(q,q) for q in links(req) if q not in ['Slayer reward points','Slayer reward point']]
        unknown = set(quest_names) - quests
        if unknown: reason = 'niet ondersteunde quest-gate: ' + ','.join(sorted(unknown))
    if 'Barbarian Training' in req: reason = 'Barbarian Training voortgang niet bewezen'
    if reason:
        excluded.append([t['master'],t['name'],reason]); continue
    # Existing quest service exposes NOT_STARTED/IN_PROGRESS/COMPLETED. Partial requirements accept started.
    quest_mode = 'started' if 'partial completion' in req.lower() or 'started' in req.lower() else 'complete'
    quest_op = 'or' if ' or ' in req else 'and'
    skills = ';'.join(n.upper()+'='+str(v) for n,v in t['skills'].items() if n not in ['Combat','Slayer','Strength','Agility'])
    unlock = next((v for k,v in unlocks.items() if norm(k)==norm(t['name'])), '')
    # Basic basilisk and vampyre tasks do not require their optional unlock at the low masters.
    if t['master'] not in ['Nieve','Duradel'] and unlock in ['Basilocked','Actual Vampyre Slayer']: unlock = ''
    if 'Unlocked' not in req and 'unlocked' not in req: unlock = ''
    accepted.append([t['master'].upper(),enum,t['min'],t['max'],t['weight'],
                     '-'.join(map(str,t['extended'])) if t['extended'] else '',t['skills'].get('Slayer',1),t['skills'].get('Combat',0),skills,
                     '|'.join(quest_names),quest_mode,quest_op,unlock,t['source']])
with (base / 'tasks.tsv').open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f,delimiter='\t'); w.writerow(['master','assignment','min','max','weight','extended','slayer','combat','skills','quests','quest_mode','quest_op','unlock','source']); w.writerows(accepted)
with (base / 'variants.tsv').open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f,delimiter='\t'); w.writerow(['assignment','names'])
    for key,values in sorted(names.items()):
        if values:w.writerow([key,'|'.join(sorted(values))])
with (SOURCES.parent / 'excluded-tasks.tsv').open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f,delimiter='\t'); w.writerow(['master','task','reason']); w.writerows(excluded)
print('accepted',len(accepted),'excluded',len(excluded),'variant categories',sum(bool(v) for v in names.values()))

extensions = []
text = (SOURCES / 'Slayer_Rewards.wiki').read_text(encoding='utf-8').split('===Extend===')[1].split('===Buy===')[0]
supported = {r[1] for r in accepted} | {r['enum'] for r in rows if r['master']=='Krystilia'}
for block in text.split('\n|-')[1:]:
    cells = [s[1:].strip() for s in block.splitlines() if s.startswith('|') and not s.startswith(('|-', '|}'))]
    if len(cells)<5:continue
    category = next((enums.get(norm(n)) for n in links(cells[4]) if enums.get(norm(n)) in supported),None)
    cost = re.fullmatch(r'\d+',cells[2])
    if category and cost:
        extensions.append([category,cells[1],int(cells[2]),'true' if '{{Yes' in cells[3] else 'false'])
with (base/'extends.tsv').open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f,delimiter='\t');w.writerow(['assignment','name','cost','free_toggle']);w.writerows(extensions)
print('extensions',len(extensions))
