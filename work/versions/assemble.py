from compile import *
from collections import Counter
resource=Path('../city/src/main/resources')
def artifact(m): return out/f'Gorod-1.11.1-Fabric-{m}.jar'
def checks(m):
 p=Path(m)
 cp=(p/'cp.txt').read_text()+';'+str((p/'classes').absolute())+';'+str(resource.absolute())
 with (p/'tests.log').open('wb') as log:
  for suite in ['JunctionCheck','ExpansionCheck']:
   sp.run([jdk/'java.exe','-Xmx920m','-cp',cp,'ru.gorod.'+suite],cwd=p,stdout=log,stderr=sp.STDOUT,check=True)
def assemble(m):
 jar=artifact(m);p=Path(m)
 if m.startswith('1.'):
  assert 'BUILD SUCCESSFUL' in (p/'tool.log').read_text()
  shutil.copyfile(p/'build/libs'/f'gorod-1.11.1+{m}.jar',jar)
 else:
  assert 'error:' not in (p/'javac.log').read_text(errors='replace')
  checks(m)
  info=json.loads((resource/'fabric.mod.json').read_bytes())
  info.update(version='1.11.1+'+m)
  with zipfile.ZipFile(next(p.glob('fabric-api-*.jar'))) as fa:
   d=json.loads(fa.read('fabric.mod.json'))['depends']
  info['depends'].update(minecraft=m,java='>=25',fabricloader=d['fabricloader'],**{'fabric-api':'>='+api[m].split('+')[0]})
  with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,compresslevel=5) as z:
   z.writestr('META-INF/MANIFEST.MF',f'Manifest-Version: 1.0\r\nFabric-Mapping-Namespace: official\r\nFabric-Minecraft-Version: {m}\r\nFabric-Loader-Version: 0.20.1\r\n\r\n')
   z.writestr('fabric.mod.json',json.dumps(info,ensure_ascii=False,indent=2))
   for file in resource.glob('*.mixins.json'):z.writestr(file.name,file.read_text().replace('JAVA_21','JAVA_25'))
   with zipfile.ZipFile((p/'client.txt').read_text()) as game:
    dim=json.loads(game.read('data/minecraft/dimension_type/overworld.json'))
    dim.update(min_y=-96,height=416,logical_height=416)
    z.writestr('data/gorod/dimension_type/deep_flat.json',json.dumps(dim,indent=2))
   for file in sorted((p/'classes/ru/gorod').rglob('*.class')):
    if file.name.split('$')[0].split('.')[0] not in ('JunctionCheck','ExpansionCheck'):
     z.write(file,file.relative_to(p/'classes'))
   for file in sorted((resource/'assets').rglob('*')):
    if file.is_file():z.write(file,file.relative_to(resource))
 verify(m)
def verify(m):
 jar=artifact(m)
 with zipfile.ZipFile(jar)as z:
  assert z.testzip() is None
  meta=json.loads(z.read('fabric.mod.json'))
  assert meta['depends']['minecraft']==m and meta['version']=='1.11.1+'+m
  assert meta['authors']==['nestl_dy']
  for name in ['Gorod','GorodClient','StreetCorner','StreetHub','Ghost','EditorScreen','Woodland','mixin/DeepWorldMixin','mixin/DeepChunkMixin','mixin/KeyboardMixin','mixin/MouseMixin']:
   data=z.read('ru/gorod/'+name+'.class')
   assert int.from_bytes(data[6:8],'big')==(65 if m.startswith('1.') else 69)
  assert len([n for n in z.namelist() if n.startswith('assets/') and not n.endswith('/')])>=3580
  assert not any(n.startswith(('net/','com/','org/')) or n.endswith(('JunctionCheck.class','ExpansionCheck.class')) for n in z.namelist())
  print(m,jar.stat().st_size,sum(n.endswith('.class') for n in z.namelist()),meta['depends'],flush=True)
if __name__=='__main__':
 import traceback
 for m in sys.argv[1:] or vs:
  try:assemble(m)
  except Exception:traceback.print_exc()
