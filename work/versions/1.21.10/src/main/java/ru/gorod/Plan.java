package ru.gorod;

import java.util.HashMap;
import java.util.Map;

/** Sparse local coordinate grid. A contiguous index keeps iteration independent of hash order. */
public final class Plan {
    final java.util.LinkedHashMap<String,Integer> features=new java.util.LinkedHashMap<>();
    void note(String name){note(name,1);}
    void note(String name,int count){if(count>0)features.merge(name,count,Integer::sum);}
    int featureCount(){int total=0;for(int n:features.values())total+=n;return total;}
    public interface Visitor { void visit(int x, int y, int z, String block); }
    private int[] keys = new int[4096], table = new int[8192];
    private String[] blocks = new String[4096];
    private int count, size;
    private int xmin=512,xmax=-512,ymin=512,ymax=-512,zmin=512,zmax=-512;
    private boolean dirty;
    private byte[] roles=new byte[4096];
    private final Map<String,Byte> assigned=new java.util.IdentityHashMap<>();
    // Endpoints are block-edge coordinates, not block centres.
    record Gate(int x,int z,int dir,int half,String asphalt,String paint,boolean main){
        Gate(int x,int z,int dir,int half,String asphalt,String paint){this(x,z,dir,half,asphalt,paint,true);}
        int x(int u,int v){return x+rx(u,v,dir);}
        int z(int u,int v){return z+rz(u,v,dir);}
    }
    final java.util.List<Gate> gates=new java.util.ArrayList<>();
    record Unit(int slot,int x,int y,int z){}
    final java.util.List<Unit> landings=new java.util.ArrayList<>();
    final java.util.List<Unit> units=new java.util.ArrayList<>();
    record Run(int x,int y,int z,int dx,int dz,int rise){
        Run(int x,int y,int z,int dx,int dz){this(x,y,z,dx,dz,4);}
    }
    final java.util.List<java.util.List<StreetLights.Part>> fixtures=new java.util.ArrayList<>();
    final java.util.List<double[]> spine=new java.util.ArrayList<>();
    final java.util.List<Run> runs=new java.util.ArrayList<>();
    void palette(String[] ids){
        for(int i=0;i<ids.length;i++){
            ids[i]=new String(ids[i]);
            assigned.put(ids[i],(byte)(i+1));
        }
    }
    int role(int x,int y,int z){
        int i=table[find(key(x,y,z))]-1;
        return i<0||blocks[i]==null?-1:roles[i]-1;
    }
    void role(int x,int y,int z,int slot){
        int i=table[find(key(x,y,z))]-1;
        if(i>=0)roles[i]=(byte)(slot+1);
    }
    void towerRun(int x,int y,int z,int dx,int dz){
        if(dx!=0||dz!=0)runs.add(new Run(x,y,z,dx,dz));
    }
    private static int key(int x,int y,int z){return ((x+512)<<20)|((z+512)<<10)|(y+512);}
    private int find(int k){
        int h=k*0x9E3779B9;
        int i=(h^(h>>>16)) & (table.length-1);
        while(table[i]!=0 && keys[table[i]-1]!=k)i=(i+1)&(table.length-1);
        return i;
    }
    private void expand(){
        keys=java.util.Arrays.copyOf(keys,keys.length*2);
        blocks=java.util.Arrays.copyOf(blocks,keys.length);roles=java.util.Arrays.copyOf(roles,keys.length);
        table=new int[keys.length*2];
        for(int i=0;i<count;i++)table[find(keys[i])]=i+1;
    }
    public void set(int x,int y,int z,String block){
        if(x< -512||x>=512||z< -512||z>=512||y< -512||y>=512)throw new IllegalArgumentException("Координаты вне плана");
        int k=key(x,y,z), slot=find(k), idx=table[slot]-1;
        if(block==null||block.equals("air")){
            if(idx>=0 && blocks[idx]!=null){blocks[idx]=null;size--;dirty=true;}
            return;
        }
        if(idx<0){
            if(count>=360000)throw new IllegalArgumentException("Слишком большой проект");
            if(count==keys.length){expand();slot=find(k);}
            idx=count++; keys[idx]=k;table[slot]=idx+1;
        }
        if(blocks[idx]==null){size++;include(x,y,z);}
        blocks[idx]=block;roles[idx]=assigned.getOrDefault(block,(byte)0);
    }
    private void include(int x,int y,int z){
        xmin=Math.min(xmin,x);xmax=Math.max(xmax,x);
        ymin=Math.min(ymin,y);ymax=Math.max(ymax,y);
        zmin=Math.min(zmin,z);zmax=Math.max(zmax,z);
    }
    private void bounds(){
        if(!dirty)return;
        xmin=ymin=zmin=512;xmax=ymax=zmax=-512;
        forEach((x,y,z,b)->include(x,y,z));dirty=false;
    }
    public String get(int x,int y,int z){
        if(x< -512||x>=512||z< -512||z>=512||y< -512||y>=512)return "air";
        int i=table[find(key(x,y,z))]-1;
        return i<0 || blocks[i]==null ? "air" : blocks[i];
    }
    public int minX(){bounds();return xmin;} public int maxX(){bounds();return xmax;}
    public int minY(){bounds();return ymin;} public int maxY(){bounds();return ymax;}
    public int minZ(){bounds();return zmin;} public int maxZ(){bounds();return zmax;}
    public int size(){return size;}
    public void forEach(Visitor v){
        for(int i=0;i<count;i++)if(blocks[i]!=null){
            int k=keys[i];
            v.visit((k>>>20)-512,(k&1023)-512,((k>>>10)&1023)-512,blocks[i]);
        }
    }
    public void fill(int x1,int y1,int z1,int x2,int y2,int z2,String block){
        for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)
            for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)
                for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)set(x,y,z,block);
    }
    public static int rx(int x,int z,int r){return switch(r&3){case 1->-z;case 2->-x;case 3->z;default->x;};}
    public static int rz(int x,int z,int r){return rx(z,-x,r);}
    static String turn(String b,int r){
        if(!b.contains("[")||r==0)return b;
        for(int j=0;j<(r&3);j++)b=b.replace("north","@").replace("west","north").replace("south","west")
                .replace("east","south").replace("@","east").replace("axis=x","axis=@").replace("axis=z","axis=x").replace("axis=@","axis=z");
        return b;
    }
    Plan fork(){
        Plan q=new Plan();
        q.keys=keys.clone();q.table=table.clone();q.blocks=blocks.clone();q.roles=roles.clone();
        q.size=size;q.count=count;q.dirty=dirty;
        q.xmin=xmin;q.xmax=xmax;q.ymin=ymin;q.ymax=ymax;q.zmin=zmin;q.zmax=zmax;
        q.features.putAll(features);q.assigned.putAll(assigned);q.fixtures.addAll(fixtures);q.spine.addAll(spine);q.gates.addAll(gates);
        return q;
    }
    public void paste(Plan other,int dx,int dy,int dz,int rot){
        other.features.forEach(this::note);
        Map<String,String> turned=new HashMap<>();
        other.forEach((x,y,z,b)->{
            int a=dx+rx(x,z,rot),c=dz+rz(x,z,rot);
            set(a,y+dy,c,turned.computeIfAbsent(b,id->turn(id,rot)));
            role(a,y+dy,c,other.role(x,y,z));
        });
        if(dy==0)for(var g:other.gates)gates.add(new Gate(dx+rx(g.x,g.z,rot),dz+rz(g.x,g.z,rot),(rot+g.dir)&3,g.half,g.asphalt,g.paint,g.main));
        for(var group:other.fixtures){
            var parts=new java.util.ArrayList<StreetLights.Part>();
            for(var a:group)parts.add(new StreetLights.Part(dx+rx(a.x(),a.z(),rot),dy+a.y(),dz+rz(a.x(),a.z(),rot),turn(a.id(),rot)));
            fixtures.add(parts);
        }
        int u=dx+(rot==1||rot==2?1:0), v=dz+(rot==2||rot==3?1:0);
        for(Run a:other.runs)runs.add(new Run(u+rx(a.x,a.z,rot),dy+a.y,v+rz(a.x,a.z,rot),
            rx(a.dx,a.dz,rot),rz(a.dx,a.dz,rot),a.rise));
    }
}
