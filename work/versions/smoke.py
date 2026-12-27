from assemble import *
def gen():
 c=Path('probe')
 c.mkdir(exist_ok=True)
 sp.run(['javac','-proc:none','-d',str(c),'-cp',str(fabriclibs()[-1]),'Smoke.java'],check=True)
 with zipfile.ZipFile('probe.jar','w')as z:
  z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id="zz_gorod_check",depends={"gorod":"*"},version="1.0",environment="client",entrypoints={"client":["probe.Smoke"]})))
  z.write(c/'probe/Smoke.class','probe/Smoke.class')
def smoke(m):
 p=Path(m)
 java=jdk/'java.exe' if m.startswith('26.') else Path(shutil.which('java'))
 d=p/'smoke'
 mods=d/'mods'
 mods.mkdir(exist_ok=True,parents=True)
 shutil.copyfile('states.txt',d/'states.txt')
 ai=json.loads(Path(m+'.json').read_bytes())['assetIndex']
 get(ai['url'],d/'assets/indexes'/(ai['id']+'.json'),ai['sha1'])
 valid=d/'verified.txt'
 if valid.exists():valid.unlink()
 cp=[*fabriclibs(),Path((p/'client.txt').read_text()),*[lib for lib in vanilla(m) if not lib.name.startswith("asm-")]]
 if m.startswith("1."):
  path=f"net/fabricmc/intermediary/{m}/intermediary-{m}.jar"
  cp.append(get('https://maven.fabricmc.net/'+path,Path('libs')/path))
 for file in [artifact(m),next(p.glob('fabric-api-*.jar')),Path('probe.jar')]:
  shutil.copyfile(file,mods/file.name)
 args=['-Xmx1320m','-XX:ActiveProcessorCount=4','-Djava.awt.headless=true','-Dfabric.noGui=true','-Duser.language=en','-cp',os.pathsep.join(str(a.resolve()) for a in cp),'net.fabricmc.loader.impl.launch.knot.KnotClient','--gameDir',str(d.resolve()),'--version',m,'--username','GorodTest','--uuid','3835d2440182425cb676510de82826b3','--accessToken','0','--assetsDir',str(d.resolve()/'assets'),'--assetIndex',ai['id']]
 (d/'options.txt').write_text('\n'.join('"'+str(a).replace('\\','/')+'"' for a in args))
 with (d/'probe.log').open('wb') as l:
  rc=sp.call([java,'@options.txt'],cwd=d,stdout=l,stderr=sp.STDOUT,timeout=140)
 print(m,'PASS' if valid.exists() and rc==0 else 'FAIL '+str(rc),flush=True)
if __name__=='__main__':
 gen()
 for m in sys.argv[1:] or vs:smoke(m)
