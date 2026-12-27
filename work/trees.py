import numpy as np, collections, struct, os
from scipy.spatial import cKDTree
data=np.load("work/parsed_trees.npz")
locals().update(data)
ys,zs,xs=points.T

# Assign connected clusters to the cell containing the trunk, even if they project over a border.
# Split the one touching pair by the cell seam, then assign loose leaf clusters by nearest distance in 3D.
a=dom[comp].copy()
touch=np.where(comp==95)[0]
a[touch]=np.where(zs[touch]>=357,111,87)
main=np.isin(comp,roots)
_,idx=cKDTree(points[main]).query(points[~main])
nearest=a[main][idx]
from scipy.stats import mode
floating=comp[~main]
votes=collections.defaultdict(collections.Counter)
for i,n in zip(floating,nearest):votes[i][n]+=1
for i in votes:dom[i]=votes[i].most_common(1)[0][0]
a[~main]=dom[floating]
assert a.min()==1 and a.max()==370 and np.all(np.bincount(a)[1:]>0)
# Only explicitly enumerated model blocks are exported. No commands, signs, archives or entity tags.
woods=['oak','spruce','birch','jungle','acacia','dark_oak']
colors='white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()
def block(k,d):
 k,d=int(k),int(d)
 if k==5:return woods[d]+'_planks'
 if k in (17,162):
  wood=woods[(4 if k==162 else 0)+(d&3)]
  return wood+('_wood' if (d&12)==12 else '_log[axis='+['y','x','z'][d//4]+']')
 if k in (18,161):return woods[(4 if k==161 else 0)+(d&3)]+'_leaves[persistent=true]'
 if k in (35,95,159,160):return colors[d]+{35:'_wool',95:'_stained_glass',159:'_terracotta',160:'_stained_glass_pane'}[k]
 if k==164:return 'dark_oak_stairs[half='+['bottom','top'][d//4]+',facing='+['east','west','south','north'][d%4]+']'
 if k in (182,126):return ('red_sandstone' if k==182 else woods[d&7])+'_slab[type='+['bottom','top'][d//8]+']'
 if k==125:return woods[d&7]+'_slab[type=double]'
 if k==127:return 'cocoa[age='+str(d//4)+',facing='+['south','west','north','east'][d%4]+']'
 if k==86:return 'carved_pumpkin[facing='+['south','west','north','east'][d&3]+']'
 return {4:'cobblestone',30:'cobweb',40:'red_mushroom',85:'oak_fence',89:'glowstone',103:'melon',113:'nether_brick_fence',179:'cut_red_sandstone',188:'spruce_fence',190:'jungle_fence',191:'dark_oak_fence'}[k]
rgb=sorted({block(k,d) for k,d in set(zip(ids.tolist(),dat.tolist()))})
palette={s:i for i,s in enumerate(rgb)}
entries={(k,d):palette[block(k,d)] for k,d in set(zip(ids.tolist(),dat.tolist()))}
val=np.array([entries[k,d] for k,d in zip(ids,dat)],'u1')
assert len(rgb)<256
output="work/city/src/main/resources/assets/gorod/exsilit.bin"
sizes=[];heights=[];stats=[]
with open(output,'wb') as out:
 def integer(n):out.write(struct.pack('>I',int(n)))
 def string(s):
  raw=s.encode('utf8');out.write(struct.pack('>H',len(raw))+raw)
 integer(370)
 integer(len(rgb))
 for name in rgb:string(name)
 for i in range(1,371):
  ix=a==i
  p=points[ix];v=val[ix]
  base=p[p[:,0]==0]
  size=p.max(0)-p.min(0)+1
  widths=(int(size[2]),int(size[1]),int(size[0]))
  anchor=np.median(base,0)
  pivot=base[np.argmin(np.sum((base-anchor)**2,axis=1))]
  q=p-p.min(0)
  unique=collections.Counter()
  for k,n in collections.Counter(v.tolist()).items():
   sid=rgb[k].split('[')[0]
   if sid.endswith('_leaves'):unique[sid[:-7]]+=n
   elif sid.endswith('_wood') or sid.endswith('_log'):unique[sid.rsplit('_',1)[0]]+=n*0.25
   elif sid in ('pink_wool','magenta_terracotta','pink_terracotta'):unique['cherry']+=n*2
  label=unique.most_common(1)[0][0] if unique else 'other'
  if np.sum(ids[ix]==127)>2:label='palm'
  if np.sum((ids[ix]==17)|(ids[ix]==162))>len(p)*.90:label='dry'
  assert min(size)>0 and max(size)<255 and len(base)
  integer(len(p));out.write(bytes(widths));out.write(bytes([int(pivot[2]-p[:,2].min()),int(pivot[1]-p[:,1].min())]))
  string(label)
  out.write(np.c_[q[:,2],q[:,0],q[:,1],v].astype('u1').tobytes())
  sizes.append((len(p),i,widths,label));heights.append(int(size[0]));stats.append(label)
print('exsilit',os.stat(output).st_size,len(rgb),sum(i[0] for i in sizes))
print('heights',min(heights),max(heights),collections.Counter(stats))
print('large',sorted(sizes,reverse=True)[:6])
print('max spread',max(max(n[2]) for n in sizes))
print('short',sorted(sizes)[:5])
