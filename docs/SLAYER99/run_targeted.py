"""The task card's focused Gradle run; no local fallback and no unrelated automatic test filters."""
import json
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[2]
filters = json.loads((Path(__file__).parent / 'final-test-filters.json').read_text())
args = ['C:/Program Files/Git/bin/bash.exe', 'C:/RSPS/tools/remote/rgradle.sh', ':game:plugins:test']
for pattern in filters:
    args += ['--tests', pattern]
# rbuild.sh owns --console; adding it here makes Gradle reject the command before compiling.
args += ['--priority', 'low']
env = dict(os.environ, RGRADLE_NOFALLBACK='1', RGRADLE_NOAUTOTESTS='1')
result = subprocess.run(args, cwd=root, env=env)
print('SLAYER99 targeted Gradle exit', result.returncode, flush=True)
reports = []
for path in sorted((root / 'game/plugins/build/test-results/test').glob('TEST-*.xml')):
    suite = ET.parse(path).getroot()
    if '*.' + suite.get('name', '').rsplit('.', 1)[-1] not in filters:
        continue
    reports.append({key: suite.get(key) for key in ('name', 'tests', 'failures', 'errors', 'timestamp')})
if result.returncode == 0:
    (Path(__file__).parent / 'final-test-results.json').write_text(json.dumps(reports, indent=2) + '\n')
print('Selected XML classes', len(reports), 'of', len(filters), flush=True)
sys.exit(result.returncode)
