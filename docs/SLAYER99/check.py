"""Focused fallback for a skipped precheck: compile changed Kotlin plus targeted unit tests against the verified baseline."""
import json
import os
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[2]
install = Path('C:/RSPS/game/game')
package = install / (install / 'build/precheck-baseline.path').read_text().strip()
manifest = json.loads((package / 'manifest.json').read_text())
compiler = os.pathsep.join(str(package / p) for p in manifest['compiler'])
jars = [str(package / p) for p in manifest['jars']]
testdir = str(package / manifest['tests'][':game:plugins'])
out = root / 'build/slayer99-check'
out.mkdir(parents=True, exist_ok=True)
census = subprocess.check_output(['git','log','-1','--format=%H','--grep=SLAYER-99 part 1:'],cwd=root,text=True).strip()
if not census:
    raise RuntimeError('Cannot locate the census checkpoint')
changed = subprocess.check_output(['git','diff','--name-only',census],cwd=root,text=True).splitlines()
changed += subprocess.check_output(['git','ls-files','--others','--exclude-standard'],cwd=root,text=True).splitlines()
main = [root/p for p in sorted(set(changed)) if p.endswith('.kt') and '/src/main/' in p]
tests = [root/p for p in sorted(set(changed)) if p.endswith('Tests.kt') and '/src/test/' in p]

def compile(sources, target, cp):
    argsfile = out / (target.name+'.args')
    argsfile.write_text('\n'.join('"'+p.as_posix()+'"' for p in sources))
    args = ['java','-Xmx2g','-cp',compiler,'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','11',
            '-module-name','plugins','-Xfriend-paths='+','.join(jars+[testdir]),'-cp',os.pathsep.join(cp),'-d',str(target),'@'+str(argsfile)]
    javafile = out / (target.name+'.java.args')
    javafile.write_text('\n'.join('"'+a.replace('\\','/')+'"' for a in args[1:]))
    result = subprocess.run(['java','@'+str(javafile)],cwd=root,capture_output=True,text=True)
    print(result.stdout+result.stderr,flush=True)
    if result.returncode: sys.exit(result.returncode)

compile(main,out/'main',jars)
compile(tests,out/'test',[str(out/'main'),testdir]+jars)
classes = []
for p in tests:
    package_name = next(s.split()[1] for s in p.read_text().splitlines() if s.startswith('package '))
    if p.stem.endswith('HandlersTests'):
        print('Script handler test is compile-checked here and runs only in targeted Gradle: '+p.stem,flush=True)
    else:
        classes.append(package_name+'.'+p.stem)
cp = [str(out/'test'),str(out/'main'),str(root/'game/plugins/src/main/resources'),testdir]+jars
javafile = out / 'junit.java.args'
javafile.write_text('\n'.join('"'+a.replace('\\','/')+'"' for a in ['-Xmx2g','-cp',os.pathsep.join(cp),'org.junit.runner.JUnitCore']+classes))
result = subprocess.run(['java','@'+str(javafile)],cwd=root/'game/plugins',capture_output=True,text=True)
print(result.stdout[-18000:]+result.stderr[-4000:],flush=True)
sys.exit(result.returncode)
