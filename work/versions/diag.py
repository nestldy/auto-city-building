from pathlib import Path
import re,sys
for m in sys.argv[1:]:
 p=Path(m)
 log=(p/'javac.log' if (p/'javac.log').exists() else p/'tool.log').read_text(encoding="utf-8",errors="replace").split('FAILURE:')[0].splitlines()
 errs={};dup={}
 for i,line in enumerate(log):
  if '.java:' not in line or ': error:' not in line:continue
  name,num,msg=line.replace('\\','/').split('/')[-1].split(':',2)
  if "cannot find symbol" in msg and i+3<len(log):msg=log[i+3].strip().replace('symbol:','').strip()
  elif 'does not override' in msg:msg=log[i+1].strip()[:66]
  if msg not in errs:errs[msg]=name[:-5]+':'+num
  dup[msg]=dup.get(msg,0)+1
 print(m,'total',sum(dup.values()),len(errs))
 for e,v in errs.items():print(v,e,dup[e] if dup[e]>1 else '')