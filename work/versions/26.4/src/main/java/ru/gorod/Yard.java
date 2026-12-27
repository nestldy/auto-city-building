package ru.gorod;

/** Lay out separate pieces of equipment in walkable bays. The first pieces are
 * retained as the site grows, then larger sites unlock additional activities. */
final class Yard extends Spaces {
    Yard(Plan p,Settings s){super(p,s);}
    static final String[] RUBBER={"light_blue_terracotta","yellow_terracotta","green_terracotta","orange_terracotta","cyan_terracotta"};
    static final String[] COLOR={"red_concrete","blue_concrete","yellow_concrete","lime_concrete","orange_concrete","cyan_concrete","pink_concrete"};
    static final String[] PLAY={"Игровая башня с горкой","Качели","Песочница под тентом","Карусель","Скалодром","Пиратский корабль",
        "Качалка-балансир","Канатная сетка","Игровой тоннель","Полоса препятствий","Батут","Подвесной мост","Музыкальные клавиши","Домик с верандой","Домик на дереве","Мини-баскетбол","Ракета","Пожарная машинка","Паровозик","Верёвочная пирамида"};
    static final String[] GYM={"Турники","Брусья","Шведская стенка","Ступени для прыжков","Рукоход","Наклонная скамья","Кольца","Скалодром"};
    static final String[] SKATE={"Хафпайп","Рейл и ступени","Двойной трамплин","Бокс для скольжения","Разгонная рампа","Пирамида"};
    static final String BAR="iron_bars[east=true,west=true]",POST="polished_blackstone_wall";
    String color(int i){return COLOR[Math.floorMod(s.seed+i,COLOR.length)];}
    static int cellSize(int type,int detail){
        int cell=type==37?12:type==38||type==23||type==14?8:9;
        return cell+(detail==0?3:detail==2?-1:0);
    }
    /** Automatic mode balances margins. In manual mode neighbouring pads have an exact gap. */
    record Axis(int count,int step,int length,int size,int gap){
        int center(int i){
            return gap==0?(2*i+1)*length/(2*count):(length-1-step*(count-1))/2+i*step;
        }
        int next(){
            int threshold=gap==0?(count+1)*step:count*step+size+2;
            return threshold|1;
        }
    }
    static Axis axis(Settings s,int type,int length,boolean along){
        int gap=along?s.gz():s.gx();
        int size=type==14||type==23||type==38?5:7;
        int cell=gap==0?cellSize(type,s.detail):size+gap;
        int count=gap==0?Math.max(1,length/cell):Math.max(1,1+Math.floorDiv(length-size-2,cell));
        return new Axis(count,cell,length,size,gap);
    }
    void activity(int loX,int loZ,int hiX,int hiZ,int type){
        int width=hiX-loX+1,depth=hiZ-loZ+1;
        Axis horizontal=axis(s,type,width,false),vertical=axis(s,type,depth,true);
        int nx=horizontal.count(),nz=vertical.count();
        int start=Math.floorMod(s.seed,5);
        for(int i=0;i<nz*nx;i++){
            int col=i%nx,row=i/nx;
            int x=loX+horizontal.center(col),z=loZ+vertical.center(row);
            int kind=i;
            if(type==15||type==19||type==36||type==37){
                String floor=type==36?(i%2==0?"smooth_stone":"polished_andesite"):RUBBER[(i+start)%5];
                for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
                    if(Math.abs(u*v)==9)continue;
                    at(x+u,0,z+v,s.detail>0&&Math.abs(u*v)==6?paint:floor);
                }
            }
            switch(type){
                case 15->{
                    if(i>=PLAY.length&&i%5==0&&s.trees){
                        box(x-2,0,z-2,x+2,0,z+2,MOSS);
                        Garden.tree(p,x,z,species(x,z),5);
                        if(s.benches)Garden.bench(p,x,z-3,2);
                        if(s.beds)for(int a:new int[]{-2,2})at(x+a,1,z,FLOWER);
                        p.note("Зоны отдыха");
                    }else{
                        int k=i%PLAY.length;
                        if(i>=PLAY.length)k=Math.floorMod(s.seed+i*7+i/5,PLAY.length);
                        if(i>=PLAY.length||k==5||k==11){
                            Plan piece=new Plan();
                            new Yard(piece,s).play(0,0,k,i);
                            p.paste(piece,x,0,z,(i+row+(s.seed&3))&3);
                        }else play(x,z,k,i);
                    }
                }
                case 19->fitness(x,z,kind%GYM.length);
                case 36->skate(x,z,kind%SKATE.length);
                case 14,23,38->stall(x,z,i,type,nx);
                case 37->{
                    switch(i%7){
                        case 0->carousel(x,z,true,i);
                        case 1->play(x,z,5,i);
                        case 2->stall(x,z,i,14,nx);
                        case 3->play(x,z,10,i);
                        case 4->play(x,z,11,i);
                        case 5->play(x,z,0,i);
                        case 6->play(x,z,13,i);
                    }
                }
            }
        }
        if(type==14||type==38||type==23)return;
        if(s.detail>0&&type==15){
            for(int i=1;i<nx;i++)for(int j=1;j<nz;j++){
                int x=loX+(horizontal.center(i-1)+horizontal.center(i))/2,z=loZ+(vertical.center(j-1)+vertical.center(j))/2;
                if(!clear(x,z,1))continue;
                if((i+j)%3==0&&s.trees&&clear(x,z,2))Garden.tree(p,x,z,species(x,z),4);
                else if(s.fixtures&&(i+j)%2==0){
                    box(x,1,z,x,3,z,"polished_blackstone_wall");
                    at(x,4,z,"ochre_froglight");at(x,5,z,"polished_blackstone_slab");p.note("Фонари");
                }else if(s.beds){at(x,1,z,edge);at(x,2,z,FLOWER);p.note("Цветочницы");}
            }
        }
        if(s.fixtures&&s.detail>0&&width>=17&&depth>=17){
            for(int x:new int[]{loX,hiX})for(int z:new int[]{loZ,hiZ}){
                box(x,1,z,x,3,z,dark);at(x,4,z,"ochre_froglight");at(x,5,z,"polished_blackstone_slab");p.note("Фонари");
            }
        }
        if(s.detail>0&&width>=17&&depth>=17){
            for(int i=1;i<width-1;i++)if(Math.abs(i-width/2)>2)for(int z:new int[]{loZ,hiZ})
                at(loX+i,1,z,i%5==1?white:"spruce_fence[east=true,west=true]");
            for(int i=1;i<depth-1;i++)if(Math.abs(i-depth/2)>2)for(int x:new int[]{loX,hiX})
                at(x,1,loZ+i,i%5==1?white:"spruce_fence[north=true,south=true]");
        }
        if(s.benches&&depth>=17)for(int i=1;i<nx;i++){
            int x=loX+(horizontal.center(i-1)+horizontal.center(i))/2;
            if(Math.abs(x-loX-width/2)<3)continue;
            for(int z:new int[]{loZ+1,hiZ-1})if(p.get(x,1,z).equals("air")&&p.get(x+1,1,z).equals("air")&&p.get(x-1,1,z).equals("air"))
                Garden.bench(p,x,z,z==loZ+1?0:2);
        }
    }
    void play(int x,int z,int k,int serial){
        String c=color(2*serial),b=color(2*serial+2);
        if(k!=3)p.note(PLAY[k]);
        switch(k){
            case 0->{
                for(int u:new int[]{-1,1})for(int v:new int[]{-2,0})box(x+u,1,z+v,x+u,5,z+v,c);
                box(x-1,6,z-2,x+1,6,z,b);at(x,7,z-1,c);
                box(x-1,3,z-2,x+1,3,z,"oak_planks");
                box(x,1,z-2,x,3,z-2,b);box(x,1,z-3,x,3,z-3,"ladder[facing=north]");
                for(int j=1;j<=3;j++){
                    at(x,4-j,z+j,"smooth_quartz_stairs[facing=north]");
                    for(int side:new int[]{-1,1})at(x+side,4-j,z+j,b);
                }
                for(int side:new int[]{-1,1})at(x+side,4,z-1,"oak_fence[north=true,south=true]");
            }
            case 1->{
                for(int u:new int[]{-3,0,3}){
                    for(int v:new int[]{-1,1})box(x+u,1,z+v,x+u,3,z+v,c);
                    box(x+u,4,z-1,x+u,4,z+1,c);
                }
                box(x-3,5,z,x+3,5,z,b);
                for(int u:new int[]{-2,-1,1,2}){box(x+u,2,z,x+u,4,z,"iron_bars");at(x+u,1,z,u<0?"red_concrete":"yellow_concrete");}
            }
            case 2->{
                box(x-3,1,z-3,x+3,1,z+3,"spruce_slab");
                box(x-2,1,z-2,x+2,1,z+2,"smooth_sandstone");
                for(int u:new int[]{-2,2})for(int v:new int[]{-2,2})box(x+u,1,z+v,x+u,4,z+v,"oak_fence");
                for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
                    int h=6-Math.max(Math.abs(u),Math.abs(v))/2;
                    at(x+u,h,z+v,Math.abs(u)%2==0?c:"white_wool");
                }
                at(x-1,2,z,b);at(x+1,2,z+1,"sandstone_slab");
            }
            case 3->carousel(x,z,false,serial);
            case 4->wall(x,z,c);
            case 5->{
                for(int u=-3;u<=3;u++){
                    int r=Math.abs(u)>2?1:2;
                    box(x+u,1,z-r,x+u,1,z+r,"spruce_planks");
                    for(int side:new int[]{-r,r})at(x+u,2,z+side,Math.abs(u)%2==0?"dark_oak_planks":white);
                    if(Math.abs(u)==3)box(x+u,2,z-1,x+u,2,z+1,"spruce_planks");
                }
                box(x,2,z,x,8,z,"stripped_spruce_log");
                for(int y=4;y<=6;y++)box(x-2,y,z,x+2,y,z,y==5?c:"white_wool");
                box(x+1,8,z,x+2,8,z,"black_wool");at(x+1,7,z,"black_wool");at(x,2,z-2,"air");
            }
            case 6->{
                for(int v:new int[]{-1,1}){
                    box(x,1,z+v,x,2,z+v,dark);
                    for(int u=-3;u<=3;u++)at(x+u,2+Integer.signum(u*v),z+v,Math.abs(u)==3?b:c);
                    for(int u:new int[]{-2,2})at(x+u,3+Integer.signum(u*v),z+v,"oak_fence");
                }
            }
            case 7->{
                for(int u:new int[]{-3,3})for(int v:new int[]{-2,2}){
                    box(x+u,1,z+v,x+u,5,z+v,b);box(x+u,5,z-2,x+u,5,z+2,c);
                }
                for(int v:new int[]{-2,2}){
                    box(x-3,5,z+v,x+3,5,z+v,c);
                    for(int u=-2;u<=2;u++)for(int j=1;j<=4;j++)
                        at(x+u,j,z+v,j%2==0?BAR:"iron_bars");
                }
                box(x-2,5,z-1,x+2,5,z+1,"iron_trapdoor");
            }
            case 8->{
                for(int u=-3;u<=3;u++){
                    String a=(u&1)==0?c:b;
                    for(int v:new int[]{-2,2})box(x+u,1,z+v,x+u,3,z+v,a);
                    box(x+u,4,z-1,x+u,4,z+1,a);
                    at(x+u,3,z-1,a);at(x+u,3,z+1,a);
                }
            }
            case 9->{
                for(int j=0;j<7;j++){
                    int v=j%2==0?-1:1;
                    box(x-3+j,1,z+v,x-3+j,1+Math.min(j,6-j),z+v,color(j));
                    at(x-3+j,1,z-v*2,"oak_slab");
                }
            }
            case 10->{
                for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++)
                    at(x+u,0,z+v,Math.max(Math.abs(u),Math.abs(v))==3?c:"slime_block");
                for(int u:new int[]{-3,3})for(int v:new int[]{-3,3})box(x+u,1,z+v,x+u,4,z+v,b);
                for(int u=-3;u<=3;u++)at(x+u,4,z+3,c);
            }
            case 11->{
                for(int u=-3;u<=3;u++){
                    int height=1+Math.abs(u)/2;
                    box(x+u,height,z-1,x+u,height,z+1,"spruce_slab");
                    for(int v:new int[]{-1,1}){
                        if(Math.abs(u)==3)box(x+u,1,z+v,x+u,4,z+v,c);
                        else at(x+u,height+1,z+v,"oak_fence[east=true,west=true]");
                    }
                }
            }
            case 12->{
                for(int u=-3;u<=3;u++){
                    box(x+u,0,z-2,x+u,0,z+2,color(3+u));
                    if(u!=0&&u!=3)box(x+u,1,z+1,x+u,1,z+2,"polished_blackstone_slab");
                    at(x+u,1,z-2,"oak_pressure_plate");
                }
            }
            case 13->{
                for(int u=-2;u<=2;u++){
                    for(int v=-2;v<=2;v++)if(Math.abs(u)==2||Math.abs(v)==2){
                        box(x+u,1,z+v,x+u,3,z+v,c);
                        if((Math.abs(u)+Math.abs(v))%2==0)at(x+u,2,z+v,glass);
                    }
                }
                for(int u=-3;u<=3;u++)box(x+u,7-Math.abs(u),z-3,x+u,7-Math.abs(u),z+3,b);
                box(x,1,z-2,x,2,z-2,"air");at(x+1,1,z-3,"oak_stairs[facing=east]");
            }
            case 14->{
                box(x,1,z,x,8,z,"oak_log");
                box(x-2,3,z-2,x+2,3,z+2,"oak_planks");
                for(int u=-2;u<=2;u++)for(int v:new int[]{-2,2}){
                    at(x+u,4,z+v,"oak_fence[east=true,west=true]");
                    at(x+v,4,z+u,"oak_fence[north=true,south=true]");
                }
                box(x-1,4,z-1,x+1,6,z+1,"spruce_planks");box(x,4,z-2,x,5,z,"air");
                box(x,1,z-2,x,3,z-2,"oak_log");box(x,1,z-3,x,3,z-3,"ladder[facing=north]");
                for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
                    int radius=Math.abs(u)+Math.abs(v);
                    if(radius<=4)at(x+u,7,z+v,Garden.LEAF);
                    if(radius<=3)at(x+u,8,z+v,Garden.LEAF);
                    if(radius<=1)at(x+u,9,z+v,Garden.LEAF);
                }
            }
            case 15->{
                for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++)at(x+u,0,z+v,
                    Math.abs(u)==3||Math.abs(v)==3||v==0?white:Math.abs(u)<2&&Math.abs(v)>1?c:"orange_terracotta");
                for(int sign:new int[]{-1,1}){
                    box(x,1,z+sign*3,x,4,z+sign*3,dark);
                    box(x-1,4,z+sign*3,x+1,5,z+sign*3,white);at(x,4,z+sign*2,"red_concrete");
                }
            }
            case 16->{
                for(int u:new int[]{-2,2}){box(x+u,1,z,x+u,3,z,c);box(x,1,z+u,x,3,z+u,c);}
                box(x-1,2,z-1,x+1,7,z+1,white);
                box(x-1,4,z-1,x+1,5,z+1,glass);box(x-1,7,z-1,x+1,7,z+1,"red_concrete");
                box(x,8,z,x,9,z,"red_concrete");at(x,1,z,"shroomlight");
                box(x,1,z-2,x,5,z-2,"ladder[facing=north]");
            }
            case 17,18->{
                String car=k==17?"red_concrete":"blue_concrete";
                for(int u:new int[]{-2,2})for(int v:new int[]{-1,1})at(x+u,1,z+v,"black_concrete");
                box(x-3,2,z-1,x+3,2,z+1,car);box(x-3,3,z-1,x-1,4,z+1,glass);
                box(x-3,5,z-1,x-1,5,z+1,car);box(x,3,z-1,x+3,3,z+1,car);
                box(x-2,3,z-1,x-2,4,z+1,"air");at(x-2,3,z,"oak_stairs[facing=east]");
                for(int i:new int[]{-1,1})at(x-3,2,z+i,s.fixtures?"sea_lantern":white);
                if(k==17){
                    box(x,4,z-1,x+3,4,z+1,"iron_block");box(x-1,5,z,x+3,5,z,BAR);at(x-2,6,z,"light_blue_concrete");
                }else{
                    box(x+2,4,z,x+2,6,z,dark);at(x+2,7,z,"polished_blackstone_slab");
                    for(int i:new int[]{-1,1})box(x-3,0,z+i,x+3,0,z+i,"dark_oak_planks");
                }
            }
            case 19->{
                box(x,1,z,x,7,z,dark);at(x,8,z,c);
                for(int j=1;j<=6;j++){
                    int r=(7-j)/2;
                    for(int u:new int[]{-r,r}){
                        box(x-r,j,z+u,x+r,j,z+u,BAR);
                        box(x+u,j,z-r,x+u,j,z+r,"iron_bars[north=true,south=true]");
                    }
                }
            }
        }
    }
    void carousel(int x,int z,boolean big,int i){
        p.note(big?"Карусель с навесом":PLAY[3]);
        box(x,1,z,x,big?6:3,z,dark);
        for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
            int r=u*u+v*v;if(r>11)continue;
            if(r>0)at(x+u,1,z+v,r>6?color(i):"oak_slab");
            if(big)at(x+u,r<5?7:6,z+v,((u+v)&1)==0?white:color(i));
            if(r==5&&Math.abs(u)==2){
                box(x+u,2,z+v,x+u,big?5:3,z+v,"iron_bars");
                at(x+u,2,z+v,color(i+2));
            }
        }
        if(big)at(x,8,z,"gold_block");
    }
    void wall(int x,int z,String c){
        for(int u=-3;u<=3;u++){
            int h=5+((u+5)%3);
            box(x+u,1,z,x+u,h,z,"light_gray_concrete");
            for(int j=1;j<=h;j++)at(x+u,j,z-1,(u+j)%2==0?color(u+j):"stone_button[face=wall,facing=north]");
            at(x+u,h+1,z,c);
        }
    }
    void fitness(int x,int z,int k){
        p.note(GYM[k]);
        if(k==7){wall(x,z,"orange_concrete");return;}
        if(k==3||k==5){
            for(int j=-2;j<=2;j+=2)for(int v=-2;v<=2;v++)
                box(x+j,1,z+v,x+j,1+(k==3?j+2:v+2)/2,z+v,k==3?dark:color(3));
            return;
        }
        for(int i:new int[]{-2,2})for(int j:new int[]{-2,2}){
            int h=k==1?2:5;
            box(x+i,1,z+j,x+i,h,z+j,dark);at(x+i,h,z+j,accent);
        }
        for(int i:new int[]{-2,2}){
            if(k==1||k==4)box(x+i,k==1?2:5,z-2,x+i,k==1?2:5,z+2,accent);
            else for(int j=k==2?1:5;j<=5;j++)box(x-1,j,z+i,x+1,j,z+i,BAR);
            if(k==6)for(int a:new int[]{-1,1}){
                box(x+a,3,z+i,x+a,4,z+i,"iron_bars");at(x+a,2,z+i,"oak_trapdoor");
            }
        }
        if(k==4)for(int j=-1;j<2;j++)box(x-1,5,z+j,x+1,5,z+j,BAR);
    }
    void skate(int x,int z,int k){
        p.note(SKATE[k]);
        for(int i=-3;i<=3;i++)for(int j=-2;j<=2;j++){
            int h=switch(k){
                case 0->Math.max(0,Math.abs(i)*2-3);
                case 1->(i+3)/2;
                case 2->3-Math.abs(i);
                case 3->Math.abs(j)<=1&&Math.abs(i)<3?1:0;
                case 4->Math.max(0,1+i);
                default->3-Math.max(Math.abs(i),Math.abs(j));
            };
            if(h>0)box(x+i,1,z+j,x+i,h,z+j,Math.abs(j)==2?accent:"light_gray_concrete");
            if(k==1&&j==0||k==3&&j==-2)at(x+i,h+1,z+j,BAR);
            else if(h>0&&Math.abs(i)==3)at(x+i,h+1,z+j,"polished_blackstone_slab");
        }
    }
    void stall(int x,int z,int i,int type,int nx){
        int row=i/nx,column=i%nx;
        String c=color(column*3+row*2);
        if(type==23&&s.detail>0&&i>2&&(column+row*3)%7==2){
            if(s.trees){Garden.tree(p,x,z,species(x,z),5);return;}
            if(s.beds){box(x-2,0,z-1,x+2,0,z+1,MOSS);box(x-1,1,z,x+1,1,z,FLOWER);p.note("Цветники");return;}
        }
        if(type==23&&(i>0&&(column+row*3)%6!=0)||type==38&&i%3==1){
            Garden.table(p,x,z,c);p.note("Столики с зонтом");return;
        }
        if(i>2&&i%7==5&&s.detail>0&&s.gx()==0&&s.gz()==0){
            for(int u:new int[]{-3,3})box(x+u,1,z,x+u,5,z,"stripped_spruce_log");
            box(x-3,6,z,x+3,6,z,"spruce_planks");box(x-3,1,z-1,x+3,1,z+1,"oak_planks");
            for(int u=-2;u<=2;u+=2)at(x+u,5,z,s.fixtures?"ochre_froglight":c);
            at(x-2,2,z,"note_block");at(x+2,2,z,"note_block");p.note("Сцена");return;
        }
        int j=i%5;
        Garden.kiosk(p,x,z,c,"white_wool",true);
        String[] goods={"melon","pumpkin","bookshelf","hay_block","red_mushroom_block"};
        for(int u=-2;u<=2;u++){
            at(x+u,2,z,goods[Math.floorMod(j+u/2,5)]);
            if(s.detail>0)at(x+u,2,z+1,(u&1)==0?"spruce_slab":"oak_slab");
        }
        if(i%3==2&&s.detail>0)box(x-1,5,z,x+1,5,z,c);
        p.note(new String[]{"Фруктовый ряд","Овощная лавка","Книжный киоск","Фермерская лавка","Закусочная"}[j]);
    }
    void chess(){
        int step=Math.clamp((Math.min(w,d)-4)/8,2,5);
        int l=m-step*4,t=n-step*4;
        for(int x=0;x<8;x++)for(int z=0;z<8;z++){
            int a=l+x*step,b=t+z*step;
            box(a,0,b,a+step-1,0,b+step-1,((x+z)&1)==0?dark:white);
            int k=Math.min(z,7-z);if(k>1)continue;
            String material=z<=1?white:dark;
            int u=a+step/2,v=b+step/2,h=k==1?1:new int[]{3,3,4,5,6,4,3,3}[x];
            box(u,1,v,u,h,v,material);
            if(step>=3&&k==0){
                if(x==0||x==7)box(u-1,h,v,u+1,h,v,material);
                if(x==1||x==6)at(u,h,v+(z==0?1:-1),material);
                if(x==4)box(u-1,h-1,v,u+1,h-1,v,material);
            }
            if(k==1)at(u,2,v,z==1?"smooth_quartz_slab":"polished_blackstone_slab");
        }
        p.note("Шахматы в полный рост");
        if(l>=6)for(int x:new int[]{3,w-4})for(int z=4;z<d-3;z+=s.gx()>0?3+s.gx():8){
            Garden.table(p,x,z,null);at(x,2,z,"crafting_table");p.note("Игровой стол");
        }
        if(t>=7)for(int z:new int[]{3,d-4})for(int x=m-6;x<=m+6;x+=s.gx()>0?3+s.gx():6){
            if(s.benches)Garden.bench(p,x,z,z<n?0:2);
            if(s.trees&&x==m)Garden.tree(p,x+3,z,4,4);
        }
    }
    void maze(){
        int cols=(w-3)/4,rows=(d-3)/4;
        int left=m-cols*2,top=n-rows*2;
        for(int i=left;i<=left+cols*4;i++)for(int j=top;j<=top+rows*4;j++){
            if((i-left)%4==0||(j-top)%4==0)box(i,1,j,i,s.detail==0?1:2,j,BUSH);
        }
        boolean[] seen=new boolean[cols*rows];int[] stack=new int[seen.length];
        int k=0;seen[0]=true;
        while(k>=0){
            int u=stack[k]%cols,v=stack[k]/cols,x=left+u*4+2,z=top+v*4+2;
            int[] opts=new int[4];int count=0;
            for(int a=0;a<4;a++){
                int dx=Plan.rx(1,0,a),dz=Plan.rz(1,0,a);
                if(u+dx>=0&&u+dx<cols&&v+dz>=0&&v+dz<rows&&!seen[u+dx+(v+dz)*cols])opts[count++]=a;
            }
            if(count==0){k--;continue;}
            int f=opts[rng.nextInt(count)],dx=Plan.rx(1,0,f),dz=Plan.rz(1,0,f);
            box(x+dx*2-dz,1,z+dz*2-dx,x+dx*2+dz,2,z+dz*2+dx,"air");
            if(s.fixtures&&k%6==0)at(x,0,z,"sea_lantern");
            int idx=u+dx+(v+dz)*cols;seen[idx]=true;stack[++k]=idx;
        }
        box(left+1,1,top,left+3,2,top,"air");
        box(left+4*cols-3,1,top+4*rows,left+4*cols-1,2,top+4*rows,"air");
        for(int i=0;i<cols;i+=3)for(int j=0;j<rows;j+=3){
            int x=left+i*4,z=top+j*4;
            if(s.beds)at(x,s.detail==0?2:3,z,FLOWER);
        }
        p.note("Секции лабиринта",cols*rows);
    }
}