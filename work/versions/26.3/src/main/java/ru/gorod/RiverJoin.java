package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Continue an existing straight channel from either bank, leaving its previous bed intact. */
record RiverJoin(BlockPos site,int before,int after) {
    private record Tip(int offset,int gap){}
    private static boolean water(Level world,BlockPos pos){
        return world.hasChunkAt(pos)&&world.getBlockState(pos).is(Blocks.WATER);
    }
    private static Tip find(Level world,BlockPos start,int turn,int r){
        for(int d=0;d<=6;d++){
            var row=AutoWalk.at(start,turn,0,d);
            if(!water(world,row)||water(world,AutoWalk.at(row,turn,0,-1)))continue;
            int left=0,right=0;
            while(left<=r+4&&water(world,AutoWalk.at(row,turn,-left-1,0)))left++;
            while(right<=r+4&&water(world,AutoWalk.at(row,turn,right+1,0)))right++;
            if(left+right!=2*r||Math.abs(r-left)>4)continue;
            // Require three equal sections and solid banks, ruling out puddles and open water.
            boolean clear=true;
            for(int j=0;j<=2&&clear;j++){
                for(int u=-left;u<=right;u++)if(!water(world,AutoWalk.at(row,turn,u,j))){clear=false;break;}
                for(int u:new int[]{-left-1,right+1}){
                    var a=AutoWalk.at(row,turn,u,j);
                    if(!world.hasChunkAt(a)||!world.getBlockState(a).isRedstoneConductor(world,a))clear=false;
                }
            }
            if(clear)return new Tip(r-left,Math.max(0,d-1));
        }
        return null;
    }
    static RiverJoin fit(Level world,BlockPos origin,int turn,Settings s){
        var a=find(world,origin,turn+2,s.waterWidth/2);
        var b=find(world,AutoWalk.at(origin,turn,0,s.length-1),turn,s.waterWidth/2);
        int dx=a!=null&&(b==null||a.gap<=b.gap)?-a.offset:b!=null?b.offset:0;
        return new RiverJoin(AutoWalk.at(origin,turn,dx,0),a!=null&&-a.offset==dx?a.gap:0,b!=null&&b.offset==dx?b.gap:0);
    }
    boolean extend(){return before+after>0;}
    void fill(Plan p,Settings s){
        if(!extend())return;
        var river=new Rivers(p,s);
        int h=Streets.width(s)/2;
        for(int j=-before;j<s.length+after;j++){
            if(j>=0&&j<s.length)continue;
            for(int x=-h;x<=h;x++)river.cell(x,j,x,j);
        }
    }
}