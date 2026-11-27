"""SLAYER-99 source census. Read-only cache probe; writes this task's evidence only."""
import csv
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCES = Path(__file__).parent / 'sources'
OUT = Path(__file__).parent
PLUGIN = ROOT / 'game/plugins/src/main/kotlin/gg/rsmod/plugins'
sys.path.insert(0, 'C:/RSPS/tools/cache667')
from js5 import Cache
from npcs import decode


def links(text):
    return re.findall(r'\[\[([^]|]+)(?:\|[^]]+)?\]\]', text)


def plain(text):
    text = re.sub(r'<ref\b[^>]*>.*?</ref>|<ref\b[^/]*/>', '', text, flags=re.S)
    text = re.sub(r'\[\[(?:[^]|]+\|)?([^]]+)\]\]', r'\1', text)
    return re.sub(r'<[^>]*>', '', text).strip()


def norm(name):
    name = name.lower().replace('nechryael', 'nechryael').replace('nechryarch', 'nechryarch')
    name = re.sub(r'[^a-z0-9]', '', name)
    if name.endswith('jellies'): return name[:-7] + 'jelly'
    for plural, singular in [('wolves','wolf'),('elves','elf'),('dwarves','dwarf')]:
        if name.endswith(plural): return name[:-len(plural)] + singular
    return name.removesuffix('s')


def table(master):
    path = SOURCES / (master + '_Slayer_assignments.wiki')
    if not path.exists():
        path = SOURCES / (master + '.wiki')
    text = path.read_text(encoding='utf-8')
    if '==Tasks==' in text:
        text = text.split('==Tasks==')[1].split('\n==')[0]
    result = []
    for block in text.split('\n|-')[1:]:
        weight = re.search(r'weight\|(\d+)', block)
        if not weight:
            continue
        cells = [re.sub(r'^data-sort-value="[^"]*"\s*\|', '', s[1:].strip())
                 for s in block.splitlines() if s.startswith('|') and not s.startswith(('|-', '|}'))]
        # Krystilia uses rowspan for the boss category, kept as one census row.
        cells = [re.sub(r'^rowspan="\d+"\s*\|\s*', '', s) for s in cells]
        name = plain(cells[0]).split('{{')[0].strip()
        amount = re.search(r'(\d+)\s*[-–]\s*(\d+)', cells[1])
        assert amount, (master, cells[:2])
        requirements = next((s for s in cells[2:] if re.search(r'SCP|completion|[Uu]nlocked|started|progressed', s)), '')
        skills = dict((n, int(v)) for n, v in re.findall(r'\{\{SCP\|([^|}]+)\|(\d+)\}\}', requirements))
        extended = re.search(r'^(\d+)[-–](\d+)', cells[2]) if master != 'Turael' else None
        result.append(dict(master=master, name=name, min=int(amount[1]), max=int(amount[2]),
                           extended=[int(extended[1]), int(extended[2])] if extended else None,
                           weight=int(weight[1]), skills=skills, requirements=requirements,
                           alternatives=links(' '.join(cells[2:])), source=path.stem))
    return result


if __name__ == '__main__':
    cache = Cache()
    npcs = {}
    for group, files in cache.reference(18).items():
        for f in files:
            data = cache.file(18, group, f)
            if data:
                d = decode(data)
                if d['name']:
                    npcs[(group << 7) | f] = {'name': d['name'], 'ops': d['ops']}
    (OUT / 'local-npcs.json').write_text(json.dumps(npcs, ensure_ascii=False), encoding='utf-8')
    enum = (ROOT / 'game/src/main/kotlin/gg/rsmod/game/model/combat/SlayerAssignment.kt').read_text()
    assignments = {norm(v): k for k, v in re.findall(r'(\w+)\("([^"]+)"\)', enum)}
    assignments.update({norm('Lizards'): 'DESERT_LIZARD', norm('Ankou'): 'ANKOU', norm('Bloodveld'): 'BLOODVELD'})
    old = (PLUGIN / 'content/skills/slayer/data/SlayerMaster.kt').read_text()
    old = re.sub(r'//[^\n]*', '', old)
    masters = ['Turael', 'Spria', 'Mazchna', 'Vannaka', 'Chaeldar', 'Nieve', 'Steve', 'Duradel', 'Krystilia']
    rows = []
    for master in masters:
        donor = {'Steve': 'Nieve'}.get(master, master)
        for task in table(donor):
            task = dict(task, master=master)
            identifier = assignments.get(norm(task['name']))
            task['enum'] = identifier
            candidates = set(norm(v.split('/')[-1]) for v in task['alternatives']) | {norm(task['name'])}
            task['npc_ids'] = [k for k, v in npcs.items() if norm(v['name']) in candidates and any(o and o.lower() == 'attack' for o in v['ops'])]
            section = old.split('SlayerMaster.' + master.upper() + ' to')
            present = len(section) > 1 and identifier and ('SlayerAssignment.' + identifier) in section[1].split('SlayerMaster.')[0]
            task['status'] = 'WERKT/TE-CONTROLEREN' if master == 'Krystilia' else 'FOUT' if present else 'MIST'
            task['ours_amount'] = ''
            task['ours_weight'] = ''
            task['ours_requirements'] = ''
            if present:
                section = section[1].split('SlayerMaster.')[0]
                start = section.rfind('Assignment(', 0, section.index('SlayerAssignment.' + identifier))
                pos, depth = start + len('Assignment('), 1
                while depth:
                    depth += (section[pos] == '(') - (section[pos] == ')')
                    pos += 1
                body = section[start:pos]
                amount = re.search(r'amount\s*=\s*(\d+)\.\.(\d+)', body)
                task['ours_amount'] = '-'.join(amount.groups()) if amount else {'Turael':'15-50','Mazchna':'40-70','Vannaka':'60-120'}.get(master,'default')
                weight = re.search(r'weight\s*=\s*([\d.]+)', body)
                task['ours_weight'] = weight[1] if weight else '1'
                task['ours_requirements'] = ';'.join(re.findall(r'SkillRequirement\([^)]*\)|QuestPointRequirement\([^)]*\)', body))
            task['priority'] = 'P1' if task['npc_ids'] else 'P2'
            task['note'] = 'huidige tabel wijkt af; killdekking nog bewijzen' if present else 'taak/tabel ontbreekt'
            if any(x in task['name'].lower() for x in ['drake', 'wyrm', 'lizardmen', 'nagua', 'custodian', 'gryphon', 'aquanite', 'frost dragon']):
                task['note'] = 'geparkeerd gebied/nieuwe content; niet bouwen zonder bestaande route'
                task['priority'] = 'P2'
            rows.append(task)
    (OUT / 'tasks.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
    headers = ['master','task','osrs_slayer','osrs_combat','osrs_weight','osrs_min','osrs_max','osrs_extend','osrs_requirements','ours_status','ours_task','ours_amount','ours_weight','ours_requirements','ours_npc_ids','priority','note','source']
    target = Path('C:/RSPS/work/claude-scripts/lancering/slayer-census.tsv')
    target.parent.mkdir(parents=True, exist_ok=True)
    for path in [target, OUT / 'slayer-census.tsv']:
        with path.open('w', encoding='utf-8', newline='') as f:
            w = csv.writer(f, delimiter='\t'); w.writerow(headers)
            for t in rows:
                w.writerow([t['master'],t['name'],t['skills'].get('Slayer',1),t['skills'].get('Combat',0),t['weight'],t['min'],t['max'],t['extended'],plain(t['requirements']),t['status'],t['enum'],t['ours_amount'],t['ours_weight'],t['ours_requirements'],','.join(map(str,t['npc_ids'])),t['priority'],t['note'],t['source']])
    print('task rows',len(rows),'priorities', {p:sum(t['priority']==p for t in rows) for p in ['P0','P1','P2']})
    print('masters', {m:[(i,d['name']) for i,d in npcs.items() if d['name'].lower()==m.lower()] for m in masters+['Kuradal','Sumona','Lapalok']})
