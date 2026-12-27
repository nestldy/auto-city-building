package probe;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.api.ClientModInitializer;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import java.lang.reflect.*;

public final class Smoke implements ClientModInitializer {
 public void onInitializeClient(){
  try{
   var loader=FabricLoader.getInstance();
   var version=loader.getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
   boolean old=version.startsWith("1.");
   String gorod=loader.getModContainer("gorod").get().getMetadata().getVersion().getFriendlyString();
   System.out.println("Gorod smoke: MC "+version+" mod "+gorod);
   if(!gorod.equals("1.11.1+"+version))throw new AssertionError(gorod);
   var targets=old?List.of("class_309","class_312","class_2852","class_3218","class_863","class_310"):
     List.of("client.KeyboardHandler","client.MouseHandler","world.level.chunk.storage.SerializableChunkData","server.level.ServerLevel","client.Minecraft");
   for(String n:targets){
     Class.forName("net.minecraft."+n,false,getClass().getClassLoader()).getDeclaredMethods();
     System.out.println("Loaded target "+n);
   }
   for(String n:List.of("Gorod","GorodClient","EditorScreen","ForestScreen","WheelScreen","Ghost","PlantRenderer","DeepFlat","Preview","Regions","StreetHub","StreetCorner")){
     Class.forName("ru.gorod."+n,false,getClass().getClassLoader()).getDeclaredMethods();
   }
   var parse=Class.forName("ru.gorod.Gorod").getDeclaredMethod("parse",String.class);
   parse.setAccessible(true);
   for(String block:List.of("gray_concrete","white_concrete","yellow_concrete","moss_block","smooth_stone","birch_leaves[persistent=true]","sea_lantern","oak_log","glass")){
     var b=parse.invoke(null,block);
     if(b==null||!b.toString().contains(block.split("\\[")[0]))throw new AssertionError(block+": "+b);
   }
   var states=Files.readAllLines(Path.of("states.txt"));
   int bad=0;
   for(String s:states){
    try{if(parse.invoke(null,s)==null)throw new IllegalArgumentException(s);}
    catch(Throwable t){bad++; System.err.println("UNKNOWN "+s);}
   }
   if(bad>0)throw new AssertionError("Invalid states "+bad);
   System.out.println("Block states OK "+states.size());
   var key=Class.forName("ru.gorod.GorodClient").getDeclaredField("open");
   key.setAccessible(true);
   if(key.get(null)==null)throw new AssertionError("Key mapping missing");
   System.out.println("Gorod client init OK");
   Files.writeString(Path.of("verified.txt"),version+" "+gorod);
   System.out.println("PASSED "+version);
   System.exit(0);
  }catch(Throwable failed){
   failed.printStackTrace();
   System.exit(2);
  }
 }
}
