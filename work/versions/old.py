from deps import *
src=Path('../city')
for m in vs[:4]:
 p=Path(m)
 p.mkdir(exist_ok=True)
 for name in ('settings.gradle','gradle.properties'):shutil.copy(src/name,p/name)
 yarn=[a for a in re.findall(r'<version>(.*?)</version>',Path('yarn.xml').read_text()) if a.startswith(m+'+build.')][-1]
 t=(src/'build.gradle').read_text().replace('1.21.11+build.6',yarn).replace('0.141.3+1.21.11',api[m]).replace('1.21.11',m)
 t+="""
tasks.withType(JavaCompile).configureEach {options.compilerArgs += ['-Xmaxerrs','500']}
tasks.register('exportCP') {
 doLast { file("cp.txt").text = sourceSets.main.compileClasspath.asPath }
}
processResources {
 from('../../city/src/main/resources') {include 'assets/**'}
}
"""
 (p/'build.gradle').write_text(t)
 for k in ['main','junctionChecks']:
  if not (p/'src'/k/'java').exists():shutil.copytree(src/'src'/k/'java',p/'src'/k/'java')
 rr=p/'src/main/resources'
 rr.mkdir(parents=True,exist_ok=True)
 for k in (src/'src/main/resources').glob('*.json'):
  (rr/k.name).write_text(k.read_text(encoding='utf8').replace('1.21.11',m).replace('0.141.3',api[m].split('+')[0]),encoding='utf8')
 (rr/'data/gorod/dimension_type').mkdir(parents=True,exist_ok=True)
 with zipfile.ZipFile(Path((p/'client.txt').read_text())) as jar:
  dim=json.loads(jar.read('data/minecraft/dimension_type/overworld.json'))
  dim.update(height=416,logical_height=416,min_y=-96)
  (rr/'data/gorod/dimension_type/deep_flat.json').write_text(json.dumps(dim,indent=2))
