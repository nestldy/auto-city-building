from compile import *
from collections import defaultdict
def inspect(m,classes,code=False):
 p=Path(m)
 cp=(p/'cp.txt').read_text()
 need=defaultdict(list); jars=[]
 classes=classes.split()
 for path in cp.split(';'):
  if not re.search('client.jar|minecraft-merged|fabric-(?:rendering-v1|networking-api|key-mapping|command-api|lifecycle-events)',path):continue
  jars.append(path)
  with zipfile.ZipFile(path) as jar:
   for item in jar.namelist():
    if item.endswith('.class') and (name:=item.split('/')[-1][:-6]) in classes:need[name].append(item[:-6].replace('/','.'))
 dst=p/('bytecode' if code else 'ins')
 dst.mkdir(exist_ok=True)
 names=[]
 for name in classes:
  if (dst/(name+'.txt')).exists():continue
  if len(need[name])!=1: print(m,name,need[name]);continue
  names.append(need[name][0])
 if not names:return
 args=['-p','-classpath',';'.join(jars)]+(['-c'] if code else [])+names
 argfile=p/('codeopts.txt' if code else 'javapopts.txt')
 argfile.write_text('\n'.join('"'+str(a).replace('\\','/')+'"' for a in args))
 data=sp.check_output([jdk/'javap.exe',*args]).decode(errors='replace')
 blocks=re.split(r'(?m)^Compiled from ',data)[1:]
 if len(blocks)!=len(names): print('Mismatch',len(blocks),len(names));(dst/'all.txt').write_text(data);return
 for a,chunk in zip(names,blocks):(dst/(a.split('.')[-1]+'.txt')).write_text(chunk,encoding='utf-8')
if __name__=='__main__':
 for m in sys.argv[1].split(','): inspect(m,sys.argv[2],len(sys.argv)>3)
