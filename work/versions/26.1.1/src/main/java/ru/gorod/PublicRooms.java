package ru.gorod;

/** Two public wings with an unobstructed central hall. */
final class PublicRooms {
    static boolean build(Civic c,Settings s,int f,int l,int r,int b){
        int id=c.id;
        boolean medical=id==0||id==1;
        if(!medical&&id!=14&&id!=15&&id!=16&&(id<24||id>31))return false;
        int y=f*4,m=c.m,front=c.front(m,f);
        String carpet=switch(id){
            case 0,1->"cyan";case 16,26,28->"blue";case 24,25,29->"red";case 31->"pink";default->"green";
        };
        var p=c.p;
        for(int z=front+1;z<b-1;z++){
            if(z%5==1&&s.lights)p.set(m,y+3,z,"lantern[hanging=true]");
            if(z>front+1&&z<b-2){
                for(int sign:new int[]{-1,1})p.set(m+sign,y,z,carpet+"_concrete");
                p.set(m,y,z,"smooth_quartz");
            }
        }
        for(int side:new int[]{-1,1}){
            int lo=side<0?l+1:m+4,hi=side<0?m-4:r-1;
            if(hi-lo<2)continue;
            int mid=(lo+hi)/2,z0=front+1,end=b-1,width=hi-lo+1;
            if(end-z0<4)continue;
            int edge=side<0?lo:hi;
            String wood=c.classic()?"dark_oak":"spruce";
            String seat=wood+"_stairs[facing=north]",table=wood+"_slab[type=top]";
            String display="black_stained_glass_pane[east=true,west=true]";
            if(f==0&&id==15){
                for(int x=lo;x<=hi;x+=5){
                    p.fill(x,y+1,z0,x,y+2,end-1,"red_concrete");
                    for(int z=z0+1;z<end;z+=3)p.set(x,y+2,z,"iron_block");
                }
                p.fill(mid-1,y+1,end,mid+1,y+3,end,"yellow_concrete");
                p.note("Шкафы пожарной экипировки");continue;
            }
            boolean assembly=id==24||id==25||id==31||id==29&&f>0||id==14&&f==1;
            if(assembly){
                int seats=0;
                for(int z=z0+1;z<=end-4;z+=3)for(int x=lo;x<=hi;x+=2){
                    if(width>8&&Math.abs(x-mid)<2)continue;
                    p.set(x,y+1,z,seat);seats++;
                    if(id!=31)p.set(x,y+1,z+1,table);
                }
                p.fill(lo,y+1,end-1,hi,y+1,end,"dark_oak_planks");
                p.fill(mid-1,y+2,end-1,mid+1,y+2,end-1,id==31?"smooth_quartz":"dark_oak_slab");
                for(int x:new int[]{lo,hi}){
                    p.set(x,y+2,end,c.trim);p.set(x,y+3,end,id==31?Garden.FLOWER:c.light);
                }
                p.set(mid,y+3,end,id==31?Garden.FLOWER:"chiseled_quartz_block");
                p.note(id==25?"Места в зале суда":id==31?"Гостевые места":"Места в зале заседаний",seats);
                continue;
            }
            if(f==0&&id!=30||id==27||id==28){
                int desk=z0+Math.clamp((end-z0)/2,2,5);
                for(int x=lo;x<=hi-1;x++){
                    p.set(x,y+1,desk,(x-lo)%3==0?c.accent:c.trim);
                    if((x-lo)%3==1){
                        p.set(x,y+2,desk,display);p.set(x,y+1,desk+1,wood+"_stairs[facing=south]");
                        p.set(x,y+3,desk,c.light);p.note("Окна приёма");
                    }
                    if(x<hi-2&&x%4!=1)p.set(x,y+1,z0,seat);
                }
                p.set(hi,y+1,z0,"polished_andesite");p.set(hi,y+2,z0,Garden.FLOWER);
                if(end-desk>=3)for(int x=lo;x<=hi;x++){
                    p.set(x,y+1,end,id==28?"stripped_oak_log":"bookshelf");
                    p.set(x,y+2,end,medical?"white_concrete":x%4==0?c.accent:"bookshelf");
                }
                p.note("Зоны ожидания");continue;
            }
            for(int z=z0;z<=end;z+=6){
                int last=Math.min(z+5,end);
                if(last-z<2)break;
                if(z>z0)for(int x=lo;x<=hi;x++)
                    p.fill(x,y+1,z,x,y+3,z,x==mid?"light_gray_stained_glass":"white_terracotta");
                if(medical){
                    for(int x=lo;x<hi;x+=3){
                        p.set(x,y+1,z+1,"white_wool");p.set(x,y+1,z+2,"cyan_wool");
                        p.set(x+1,y+1,z+1,c.trim);p.set(x+1,y+2,z+1,c.light);p.note("Места в палатах");
                    }
                }else if(id==30){
                    for(int x=lo;x<=hi;x+=3)p.fill(x,y+1,z+1,x,y+3,last-1,"bookshelf");
                    p.note("Фонды архива");
                }else if(id==16&&side>0&&f==1&&last-z>=4){
                    p.fill(lo,y+1,z+1,hi,y+3,z+1,"iron_bars[east=true,west=true]");
                    p.fill(mid,y+1,z+1,mid,y+2,z+1,"air");
                    p.fill(edge,y+1,z+2,edge,y+1,z+3,"gray_wool");p.note("Камеры");
                }else if((s.roomSeed+f+side+z)%3==0&&width>=6&&last-z>=4){
                    p.fill(lo+1,y+1,z+2,hi-1,y+1,z+2,table);
                    for(int x=lo+1;x<hi;x+=2){
                        p.set(x,y+1,z+1,seat);p.set(x,y+1,z+3,wood+"_stairs[facing=south]");
                    }
                    p.note("Переговорные");
                }else{
                    for(int x=lo;x<=hi-1;x+=4){
                        p.set(x,y+1,z+1,seat);p.fill(x,y+1,z+2,x+1,y+1,z+2,table);
                        p.set(x,y+2,z+2,display);p.set(x+1,y+2,z+2,"potted_fern");
                        p.note("Кабинеты");
                    }
                    if(last-z>=4)p.fill(edge,y+1,last,edge,y+2,last,"bookshelf");
                }
            }
        }
        return true;
    }
}