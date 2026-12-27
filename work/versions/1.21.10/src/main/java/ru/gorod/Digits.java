package ru.gorod;

/** Compact 3 by 5 lettering. */
final class Digits {
    private static final String[] glyph={"75557","26227","71747","71717","55711","74717","74757","71111","75757","75717"};
    static boolean pixel(int n,int u,int v){return ((glyph[n].charAt(v)-'0')&(4>>u))!=0;}
    static void floor(Plan p,int x,int y,int z,int number){
        String label=Integer.toString(number);
        int start=x-2*label.length()+1;
        p.fill(x-3,y,z,x+3,y,z+4,"polished_deepslate");
        for(int k=0;k<label.length();k++)for(int i=0;i<3;i++)for(int j=0;j<5;j++)
            if(pixel(label.charAt(k)-'0',i,j))p.set(2*x-start-k*4-i,y,z+4-j,"smooth_quartz");
    }
}
