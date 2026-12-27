from assemble import *
def digest(file):
 with file.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def finish():
 versions=[]
 snapshot=json.loads(Path('manifest').read_bytes())['versions']
 stable=[s['id'] for s in snapshot if s['type']=='release']
 targets=stable[:stable.index('1.21.8')+1][::-1]
 assert set(targets)==set(vs)
 assert {j.name for j in out.glob('*.jar')}=={artifact(m).name for m in targets}
 for m in targets:
  p=Path(m)
  jar=artifact(m)
  logs=(p/('tool.log' if m.startswith('1.') else 'tests.log')).read_text(encoding="utf-8",errors="replace")
  assert all(t in logs for t in ['Junction passes 216','Overlapping elbows and six-lane junctions 48','Overlapping T streets and shifted curves 28','Forest scatter','New designs: 148']), m
  assert (p/'smoke/verified.txt').read_text()==m+' 1.11.1+'+m,m
  smoke=(p/'smoke/probe.log').read_text(encoding="utf-8",errors="replace")
  assert 'Block states OK 366' in smoke and 'Gorod client init OK' in smoke and 'PASSED '+m in smoke,m
  assert 'Mixin apply failed' not in smoke and 'UNKNOWN ' not in smoke
  sha=digest(jar)
  assert sha==digest(p/'smoke/mods'/jar.name)
  assert digest(next(p.glob('fabric-api-*.jar')))==digest(next((p/'smoke/mods').glob('fabric-api-*.jar')))
  with zipfile.ZipFile(jar)as z:
   versions.append(dict(minecraft=m,filename=jar.name,sha256=sha,api=api[m],loader='0.20.1',java=json.loads(Path(m+'.json').read_bytes())['javaVersion']['majorVersion'],metadata=json.loads(z.read('fabric.mod.json'))['depends']))
 assert len({v['sha256'] for v in versions})==len(vs)
 Path('verified.json').write_text(json.dumps(versions,indent=2))
 note="""Город • Архитектор 1.11.1  |  nestl_dy
Minecraft Java Edition · Fabric

Установка
1. Выбери один JAR с точной версией Minecraft в конце имени файла.
2. Установи Fabric Loader и Fabric API для этой версии игры.
3. Убери предыдущий JAR мода «Город» из папки mods, затем положи туда выбранный файл.
4. Запусти игру. Открой редактор клавишей G или командой /gorod.

Для сетевой игры установи одну и ту же сборку мода на клиент и сервер.
При переходе на другую версию игры сохрани резервную копию мира.

Версии для запуска с Fabric Loader 0.20.1

Minecraft    Java    Fabric API
"""
 note+=''.join(f"{v['minecraft']:<13}{v['java']:<8}{v['api']}\n" for v in versions)
 note+="\nЗагрузчик и Fabric API в комплект не входят.\n"
 (out/'Установка.txt').write_text(note,encoding='utf-8-sig')
 print('Verified',len(versions),'files',sum(artifact(m).stat().st_size for m in vs),'bytes')
if __name__=='__main__':finish()
