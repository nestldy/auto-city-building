from pathlib import Path
import urllib.request as u, json, concurrent.futures as f,re,zipfile,hashlib,time,shutil,os,sys
home=Path.home()
cache=home/'.gradle/caches'
loom=cache/'fabric-loom'
modr=Path(os.environ['APPDATA'])/'ModrinthApp/meta'
out=Path('../../outputs/Gorod-1.11.1-Fabric')
vs=[v['id'] for v in json.loads(Path('manifest').read_bytes())['versions'] if v['type']=='release'][:11][::-1]
api={m:[a for a in re.findall(r'<version>(.*?)</version>',Path('api.xml').read_text()) if a.endswith('+'+m)][-1] for m in vs}
api['1.21.11']='0.141.3+1.21.11'
def get(url,p,sha=None):
 p=Path(p)
 def check(p):
  return p.exists() and (not sha or hashlib.sha1(p.read_bytes()).hexdigest()==sha)
 if check(p):return p
 p.parent.mkdir(parents=True,exist_ok=True)
 for i in range(4):
  try:
   with u.urlopen(url,timeout=60) as r: data=r.read()
   if sha and hashlib.sha1(data).hexdigest()!=sha:raise ValueError((url,len(data)))
   p.write_bytes(data)
   return p
  except Exception as e:
   if i==3:raise
   time.sleep(2**i)
def getlib(j):
 rel=Path(j['path'])
 for b in [modr/'libraries',home/'AppData/Roaming/.minecraft/libraries']:
  p=b/rel
  if p.exists() and hashlib.sha1(p.read_bytes()).hexdigest()==j['sha1']:return p
 for p in (cache/'modules-2/files-2.1'/'.'.join(rel.parts[:-3])/rel.parts[-3]/rel.parts[-2]).glob('*/'+rel.name):
  if hashlib.sha1(p.read_bytes()).hexdigest()==j['sha1']:return p
 return get(j['url'],Path('libs')/rel,j['sha1'])
def tools(m):
 p=Path(m)
 p.mkdir(exist_ok=True)
 j=json.loads(Path(m+'.json').read_bytes())['downloads']['client']
 client=loom/m/'minecraft-client.jar'
 if not client.exists() or hashlib.sha1(client.read_bytes()).hexdigest()!=j['sha1']:client=get(j['url'],p/'client.jar',j['sha1'])
 (p/'client.txt').write_text(str(client.resolve()))
 a=api[m]
 target='fabric-api-'+a+'.jar'
 fab=get('https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/'+a+'/'+target,p/target)
 with zipfile.ZipFile(fab) as z:
  print(m,json.loads(z.read('fabric.mod.json'))['depends'],flush=True)
  for n in z.namelist():
   if n.endswith('.jar') and n.startswith('META-INF/jars/'):z.extract(n,p)
def download():
 libs={}
 for m in vs:
  for lib in json.loads(Path(m+'.json').read_bytes())['libraries']:
   j=lib['downloads']['artifact']
   if 'natives-' in j['path'] and not j['path'].endswith('-natives-windows.jar'):continue
   libs[j['path']]=j
 with f.ThreadPoolExecutor(7) as ex: 
  jobs=[ex.submit(tools,m) for m in vs]+[ex.submit(getlib,j) for j in libs.values()]
  for job in f.as_completed(jobs):
   if job.exception():print(job.exception(),flush=True)
 print('done')
if __name__=='__main__': download()
