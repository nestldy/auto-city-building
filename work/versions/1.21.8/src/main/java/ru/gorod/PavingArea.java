package ru.gorod;

import java.util.LinkedHashSet;
import java.util.Set;

/** Integer block centres. Two points define an inclusive rectangle, three
 * or more are a closed polygon whose edges are part of the selection. */
final class PavingArea {
    static boolean inside(int x,int z,int[] a){
        if(a.length==4)return true;
        boolean in=false;
        for(int i=0,j=a.length-2;i<a.length;j=i,i+=2){
            int u=a[j],v=a[j+1],w=a[i],t=a[i+1];
            int side=(w-u)*(z-v)-(t-v)*(x-u);
            if(side==0&&x>=Math.min(u,w)&&x<=Math.max(u,w)&&z>=Math.min(v,t)&&z<=Math.max(v,t))return true;
            if((t>z)!=(v>z)&&(side>0)==(t>v))in=!in;
        }
        return in;
    }
    static Set<Seams.Cell> select(int[] a,java.util.function.BiPredicate<Integer,Integer> accept){
        if(a.length<4||a.length>24||a.length%2!=0||a[0]!=0||a[1]!=0)throw new IllegalArgumentException("Выдели от 2 до 12 точек.");
        int left=0,right=0,front=0,back=0;
        for(int i=0;i<a.length;i+=2){
            left=Math.min(left,a[i]);right=Math.max(right,a[i]);front=Math.min(front,a[i+1]);back=Math.max(back,a[i+1]);
        }
        if(right-left>=256||back-front>=256)throw new IllegalArgumentException("Выдели участок до 256 × 256 блоков.");
        var result=new LinkedHashSet<Seams.Cell>();
        for(int z=front;z<=back;z++)for(int x=left;x<=right;x++)
            if(inside(x,z,a)&&accept.test(x,z))result.add(new Seams.Cell(x,z));
        return result;
    }
}