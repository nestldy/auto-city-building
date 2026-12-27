import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import javax.lang.model.element.*;
import javax.lang.model.util.*;
import javax.lang.model.type.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

class Port extends TreePathScanner<Void,Void> {
 static Map<String,String> classes=new HashMap<>(),members=new HashMap<>();
 static Set<String> missing=new TreeSet<>();
 static Trees trees;
 static Types types;
 static Elements elements;
 String src;
 CompilationUnitTree unit;
 TreeMap<Integer,String[]> edits=new TreeMap<>(Comparator.reverseOrder());
 TreeSet<String> imports=new TreeSet<>();
 static Map<String,String> read(Path file)throws Exception {
    HashMap<String,String> out=new HashMap<>();
    String owner="";
    for(String line:Files.readAllLines(file)){
        String[] parts=line.split("\t");
        if(parts[0].equals("c"))out.put(owner=parts[1],parts[3].replace('/','.').replace('$','.'));
        else if(parts.length==6&&parts[0].isEmpty()&&("m".equals(parts[1])||"f".equals(parts[1])))
            out.put(owner+"\t"+parts[1]+"\t"+parts[3]+"\t"+parts[2],parts[5]);
    }
    return out;
 }
 static String descriptor(TypeMirror t){
    return switch(t.getKind()){
        case ARRAY -> "["+descriptor(((ArrayType)t).getComponentType());
        case DECLARED -> "L"+elements.getBinaryName((TypeElement)types.asElement(t)).toString().replace('.','/')+";";
        case VOID -> "V"; case BOOLEAN -> "Z";case SHORT -> "S";case BYTE -> "B";
        case INT -> "I";case CHAR -> "C";case DOUBLE -> "D";case FLOAT -> "F";case LONG -> "J";
        default -> "?";
    };
 }
 static String desc(Element e){
   if(e instanceof ExecutableElement method){
      var s=new StringBuilder("(");
      for(var p:method.getParameters())s.append(descriptor(types.erasure(p.asType())));
      return s.append(")").append(descriptor(types.erasure(method.getReturnType()))).toString().replace('$','/');
   }
   return descriptor(types.erasure(e.asType())).replace('$','/');
 }
 static void load()throws Exception{
    Path p=Path.of(System.getProperty("user.home"),".gradle","caches","fabric-loom","1.21.11");
    var yarn=read(p.resolve("net.fabricmc.yarn.1_21_11.1.21.11+build.6-v2/mappings.tiny"));
    var mo=read(p.resolve("loom.mappings.1_21_11.layered+hash.2198-v2/mappings.tiny"));
    for(var key:yarn.keySet()){
      if(!mo.containsKey(key))continue;
      if(!key.contains("\t"))classes.put(yarn.get(key),mo.get(key));
      else{
       var ps=key.split("\t");
       var d=java.util.regex.Pattern.compile("L([^;]+);").matcher(ps[3]).replaceAll(m->"L"+yarn.getOrDefault(m.group(1),m.group(1).replace('/','.')).replace('.','/').replace('$','/')+";");
       var mkey=yarn.get(ps[0])+" "+yarn.get(key);
       members.put(mkey+" "+d,mo.get(key));
       members.merge(mkey,mo.get(key),(a,b)->a.equals(b)?a:"");
      }
    }
 }
 int end(Tree x){return (int)trees.getSourcePositions().getEndPosition(unit,x);}
 int start(Tree x){return (int)trees.getSourcePositions().getStartPosition(unit,x);}
 void replace(int s,int e,String insert){
    if(s>=0&&e>=s&&!insert.equals(src.substring(s,e))) edits.put(s,new String[]{""+e,insert});
 }
 static String name(Element e){
   if(!(e.getEnclosingElement() instanceof TypeElement owner))return null;
   String cl=owner.getQualifiedName().toString();
   if(!classes.containsKey(cl))return null;
   String key=cl+" "+e.getSimpleName();
   String r=members.getOrDefault(key+" "+desc(e),members.get(key));
   if(r==null||r.isEmpty()){missing.add(key);return null;}
   return r;
 }
 void rewrite(Tree t,int length){
   int e=end(t);
   if(e<0||start(t)<0)return;
   Element el=trees.getElement(getCurrentPath());
   if(el==null)return;
   if(el instanceof TypeElement ty){
     String dst=classes.get(ty.getQualifiedName().toString());
     if(dst==null)return;
     String old=src.substring(start(t),e);
     if(old.startsWith("net.minecraft."))replace(start(t),e,dst);
     else{
       String tail=dst.substring(dst.lastIndexOf('.')+1);
       if(t instanceof IdentifierTree && !old.equals("this")&&!old.equals("super")){
           if(!ty.getNestingKind().isNested())imports.add(dst);
           replace(e-length,e,tail);
       }else if(t instanceof MemberSelectTree)replace(e-length,e,tail);
     }
   }else if(el.getKind().isField()||el.getKind()==ElementKind.METHOD){
     var nw=name(el);
     if(nw!=null)replace(e-length,e,nw);
   }
 }
 public Void visitIdentifier(IdentifierTree t,Void v){rewrite(t,t.getName().length());return null;}
 public Void visitMemberSelect(MemberSelectTree t,Void v){
   rewrite(t,t.getIdentifier().length());
   if(trees.getElement(getCurrentPath()) instanceof TypeElement && t.toString().startsWith("net.minecraft."))return null;
   return super.visitMemberSelect(t,v);
 }
 public Void visitMemberReference(MemberReferenceTree t,Void v){rewrite(t,t.getName().length());return super.visitMemberReference(t,v);}
 public Void visitImport(ImportTree t,Void v){
    if(t.getQualifiedIdentifier().toString().startsWith("net.minecraft."))replace(start(t),end(t),"");
    return null;
 }
 public Void visitMethod(MethodTree t,Void v){
   if(start(t)>=0&&end(t)>=0&&trees.getElement(getCurrentPath()) instanceof ExecutableElement method &&
       method.getEnclosingElement() instanceof TypeElement owner&&method.getKind()==ElementKind.METHOD){
      for(var parent:types.directSupertypes(owner.asType())){
        for(var item:elements.getAllMembers((TypeElement)types.asElement(parent))){
         if(item instanceof ExecutableElement base&&item.getSimpleName().contentEquals(method.getSimpleName())&&elements.overrides(method,base,owner)){
           String nw=name(item);
           if(nw!=null){
             var old=method.getSimpleName().toString();
             int pos=src.indexOf(old+"(",start(t));
             if(pos>0&&pos<end(t))replace(pos,pos+old.length(),nw);
           }
         }
        }
      }
   }
   return super.visitMethod(t,v);
 }
 void translate(CompilationUnitTree u)throws Exception{
    unit=u;src=u.getSourceFile().getCharContent(true).toString();scan(u,null);
    StringBuilder sb=new StringBuilder(src);
    edits.forEach((s,v)->sb.replace(s,Integer.parseInt(v[0]),v[1]));
    int pos=sb.indexOf(";")+1;
    for(String imp:imports.descendingSet())sb.insert(pos,"\nimport "+imp+";");
    Path out=Path.of("mapped").resolve(Path.of("1.21.11/src").toAbsolutePath().relativize(Path.of(u.getSourceFile().toUri())));
    Files.createDirectories(out.getParent());Files.writeString(out,sb);
 }
 public static void main(String[] args)throws Exception{
   load();
   System.out.println("Mappings: "+classes.size()+", "+members.size());
   var compiler=ToolProvider.getSystemJavaCompiler();
   var fm=compiler.getStandardFileManager(null,null,java.nio.charset.StandardCharsets.UTF_8);
   var files=Files.walk(Path.of("1.21.11/src")).filter(p->p.toString().endsWith(".java")).toList();
   var task=(JavacTask)compiler.getTask(null,fm,null,List.of("-proc:none","-cp",Files.readString(Path.of("1.21.11/cp.txt"))),null,fm.getJavaFileObjectsFromPaths(files));
   var units=task.parse();
   task.analyze();
   trees=Trees.instance(task);types=task.getTypes();elements=task.getElements();
   for(var u:units)new Port().translate(u);
   System.out.println("Unmapped: "+missing.size());missing.forEach(System.out::println);
 }
}
