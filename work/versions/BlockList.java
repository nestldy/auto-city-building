package ru.gorod;
import java.util.*;
import java.nio.file.*;
public class BlockList {
 static final Set<String> names=new TreeSet<>();
 static int count;
 static void collect(Plan p){p.forEach((x,y,z,b)->names.add(b));count++;}
 public static void main(String[] args) throws Exception {
   for(int mode:new int[]{0,3,4})for(int id=0;id<Catalog.items(mode).length;id++){
     int start=mode==0?60:mode==3?42:44;
     for(int v=0;v<(id>=start?4:1);v++){
       Settings s=Catalog.fresh(mode,3257);Designs.select(s,id,v);collect(Projects.generate(s));
     }
   }
   for(int a=0;a<Transport.GROUPS.length;a++){
     Settings s=Catalog.fresh(1,3257);Transport.preset(s,a,0);collect(Projects.generate(s));
   }
   for(int i=0;i<Forest.COUNT;i++)collect(Forest.model(i).make(13,10));
   Files.write(Path.of("states.txt"),names);
   System.out.println(count+" projects, "+names.size()+" unique block states");
 }
}