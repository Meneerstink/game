"""Read-only Wiki evidence. Does not open or modify either game cache."""
import concurrent.futures
import json
import urllib.parse
import urllib.request
from pathlib import Path

folder = Path(__file__).resolve().parent / 'sources'
titles = ['Insatiable Bloodveld', 'Spiked Turoth', 'King kurask', 'Lizard', "V\'s shield", 'Zygomite', 'Temporary skill boost/Slayer', 'Black mask (i)', 'TzTok-Jad', 'Nieve', 'Steve']

def read(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'rsps-research-bot/1.0'}), timeout=40) as response:
        return response.read().decode('utf-8')

def fetch(title):
    url = 'https://oldschool.runescape.wiki/w/' + urllib.parse.quote(title.replace(' ', '_')) + '?action=raw'
    raw = read(url)
    (folder / (title.replace(' ', '_').replace('/', '_') + '.wiki')).write_text(raw, encoding='utf-8')
    return title, len(raw)

with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
    for title, length in pool.map(fetch, titles):
        print(title, length, flush=True)
query = urllib.parse.urlencode({'action':'query', 'format':'json', 'prop':'revisions', 'rvprop':'ids|timestamp', 'titles':'|'.join(titles)})
metadata = json.loads(read('https://oldschool.runescape.wiki/api.php?' + query))
(folder / 'remaining-revisions.json').write_text(json.dumps(metadata, indent=2), encoding='utf-8')
for page in metadata['query']['pages'].values():
    print(page['title'], page.get('revisions', [{}])[0].get('revid'))
