from deps import *
import subprocess as sp
jdk=Path('C:/Program Files/Microsoft/jdk-25.0.2.10-hotspot/bin')
def fabriclibs():
 r=[]
 for lib in json.loads(Path('profile.json').read_bytes())['libraries']:
  g,a,v=lib['name'].split(':')
  rel=f"{g.replace('.','/')}/{a}/{v}/{a}-{v}.jar"
  fp=modr/'libraries'/rel
  if not fp.exists():fp=get(lib['url']+rel,Path('libs')/rel)
  r.append(fp)
 return r
def vanilla(m):
 j=json.loads(Path(m+'.json').read_bytes())
 return [getlib(d['downloads']['artifact']) for d in j['libraries'] if 'natives-' not in d['name'] or d['name'].endswith(':natives-windows')]
def classpath(m):
 p=Path(m)
 cp=[Path((p/'client.txt').read_text()),*fabriclibs(),*vanilla(m),*p.glob('META-INF/jars/*.jar')]
 s=os.pathsep.join(str(a.resolve()) for a in cp)
 (p/'cp.txt').write_text(s)
 return s
def base(s,m):
 for old,new in [('ClientCommandManager','ClientCommands'),('keybinding.v1.KeyBindingHelper','keymapping.v1.KeyMappingHelper'),('KeyBindingHelper.registerKeyBinding','KeyMappingHelper.registerKeyMapping'),('rendering.v1.world.WorldRender','rendering.v1.level.LevelRender'),('WorldRenderContext','LevelRenderContext'),('WorldRenderEvents','LevelRenderEvents'),('method="onKey"','method="keyPress"'),('method="onMouseScroll"','method="onScroll"'),('method="onMouseButton"','method="onButton"'),('method="fromNbt"','method="parse"')]:
  s=s.replace(old,new)
 s=re.sub(r'\n{3,}', '\n\n',s)
 return s
def generate(m):
 p=Path(m)
 for file in Path('mapped').rglob('*.java'):
  t=p/'src'/file.relative_to('mapped')
  t.parent.mkdir(exist_ok=True,parents=True)
  s=base(file.read_text(encoding='utf8'),m)
  from modern import update
  s=update(s,m,file.stem)
  t.write_text(s,encoding='utf8')
def compile(m,check=False):
 p=Path(m)
 modern=m.startswith('26.')
 jbin=jdk if modern else Path(shutil.which('javac')).parent
 cp=classpath(m) if modern else (p/'cp.txt').read_text()
 classes=p/'classes'
 classes.mkdir(exist_ok=True)
 files=[str(a) for a in (p/'src').rglob('*.java')]
 args=[jbin/'javac.exe','-J-Xmx860m','-J-Duser.language=en','-cp',cp,'-encoding','UTF-8','-proc:none','-Xmaxerrs','1200','-d',str(classes),*files]
 (p/'options.txt').write_text('\n'.join('"'+str(a).replace('\\','/')+'"' for a in args[3:]))
 with (p/'javac.log').open('wb') as l:rc=sp.call(args[:3]+['@'+str(p/'options.txt')],stdout=l,stderr=sp.STDOUT)
 print(m,rc,(p/'javac.log').read_text(encoding='utf8',errors='replace').splitlines()[-1:],flush=True)
 return rc
if __name__=='__main__':
 for m in sys.argv[1:]:
  if m.startswith('26.'): generate(m)
  compile(m)
