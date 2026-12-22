package com.teodor.ferb3d;
import java.util.ArrayList;
import java.util.Random;

/** Генератор на нива v2.0: обучение + 9 нива Фърб + 9 нива Агент Пери.
 *  Статичната геометрия се строи ВЕДНЪЖ при зареждане на нивото (VBO). */
public class Level {
    public static final float[] PURPLE={0.50f,0.13f,0.72f}, PURPLE_D={0.34f,0.07f,0.52f},
        PURPLE_L={0.64f,0.30f,0.88f}, GREEN_F={0.08f,0.46f,0.15f}, GREEN_D={0.05f,0.34f,0.11f},
        CYAN={0.15f,0.85f,0.95f}, CYAN_D={0.05f,0.45f,0.60f}, GREY={0.55f,0.58f,0.62f},
        GREY_D={0.32f,0.34f,0.38f}, YELLOW={0.98f,0.80f,0.10f}, ORANGE={0.95f,0.48f,0.10f},
        RED={0.85f,0.15f,0.15f}, WHITE={0.95f,0.95f,0.92f}, BLACK={0.08f,0.08f,0.10f},
        SKIN={0.98f,0.80f,0.62f}, HAIR={0.15f,0.75f,0.25f}, CREAM={0.98f,0.88f,0.72f},
        PLANT={0.45f,0.85f,0.20f}, BROWN={0.45f,0.28f,0.14f}, TEAL={0.10f,0.62f,0.58f},
        PINK={0.95f,0.45f,0.70f}, ICE={0.65f,0.90f,1.0f};

    public static class Geo {
        public float[] v=new float[1<<16]; public int n=0;
        private void push(float x,float y,float z,float nx,float ny,float nz,float[] c){
            if(n+9>v.length){ float[] nv=new float[v.length*2]; System.arraycopy(v,0,nv,0,n); v=nv; }
            v[n++]=x;v[n++]=y;v[n++]=z;v[n++]=nx;v[n++]=ny;v[n++]=nz;v[n++]=c[0];v[n++]=c[1];v[n++]=c[2];
        }
        private void tri(float[] a,float[] b,float[] c,float[] nrm,float[] col){
            push(a[0],a[1],a[2],nrm[0],nrm[1],nrm[2],col);
            push(b[0],b[1],b[2],nrm[0],nrm[1],nrm[2],col);
            push(c[0],c[1],c[2],nrm[0],nrm[1],nrm[2],col);
        }
        public void box(float x,float y,float z,float sx,float sy,float sz,float[] col,float yaw){
            float hx=sx/2,hy=sy/2,hz=sz/2,cs=(float)Math.cos(yaw),sn=(float)Math.sin(yaw);
            float[][] p=new float[8][3]; int i=0;
            for(int a=-1;a<=1;a+=2)for(int b=-1;b<=1;b+=2)for(int c=-1;c<=1;c+=2){
                float lx=a*hx,lz=c*hz;
                p[i][0]=x+lx*cs+lz*sn; p[i][1]=y+b*hy; p[i][2]=z-lx*sn+lz*cs; i++;
            }
            int[][] f={{0,1,3,2},{4,6,7,5},{0,4,5,1},{2,3,7,6},{0,2,6,4},{1,5,7,3}};
            float[][] nr={{-1,0,0},{1,0,0},{0,-1,0},{0,1,0},{0,0,-1},{0,0,1}};
            float[] shade={0.80f,0.94f,0.52f,1.10f,0.72f,1.0f};
            for(int k=0;k<6;k++){
                float[] nrm={nr[k][0]*cs+nr[k][2]*sn,nr[k][1],-nr[k][0]*sn+nr[k][2]*cs};
                float sh=shade[k];
                float[] c2={Math.min(1,col[0]*sh),Math.min(1,col[1]*sh),Math.min(1,col[2]*sh)};
                tri(p[f[k][0]],p[f[k][1]],p[f[k][2]],nrm,c2);
                tri(p[f[k][0]],p[f[k][2]],p[f[k][3]],nrm,c2);
            }
        }
        public void box(float x,float y,float z,float sx,float sy,float sz,float[] col){ box(x,y,z,sx,sy,sz,col,0); }
        /** Само горна страна (плочка) — евтина детайлност за подове/таван. */
        public void quadTop(float x,float y,float z,float sx,float sz,float[] col){
            float[] n={0,1,0};
            tri(new float[]{x-sx/2,y,z-sz/2},new float[]{x-sx/2,y,z+sz/2},new float[]{x+sx/2,y,z+sz/2},n,col);
            tri(new float[]{x-sx/2,y,z-sz/2},new float[]{x+sx/2,y,z+sz/2},new float[]{x+sx/2,y,z-sz/2},n,col);
        }
        public void quadBottom(float x,float y,float z,float sx,float sz,float[] col){
            float[] n={0,-1,0};
            tri(new float[]{x-sx/2,y,z-sz/2},new float[]{x+sx/2,y,z+sz/2},new float[]{x-sx/2,y,z+sz/2},n,col);
            tri(new float[]{x-sx/2,y,z-sz/2},new float[]{x+sx/2,y,z-sz/2},new float[]{x+sx/2,y,z+sz/2},n,col);
        }
        public void cyl(float x,float y,float z,float r,float h,float[] col,boolean axisZ,int seg){
            for(int i=0;i<seg;i++){
                double a0=2*Math.PI*i/seg,a1=2*Math.PI*(i+1)/seg;
                float c0=(float)Math.cos(a0),s0=(float)Math.sin(a0),c1=(float)Math.cos(a1),s1=(float)Math.sin(a1);
                float[][] q=new float[4][3]; float[] n0,n1;
                if(!axisZ){
                    q[0]=new float[]{x+r*c0,y-h/2,z+r*s0}; q[1]=new float[]{x+r*c1,y-h/2,z+r*s1};
                    q[2]=new float[]{x+r*c1,y+h/2,z+r*s1}; q[3]=new float[]{x+r*c0,y+h/2,z+r*s0};
                    n0=new float[]{c0,0,s0}; n1=new float[]{c1,0,s1};
                }else{
                    q[0]=new float[]{x+r*c0,y+r*s0,z-h/2}; q[1]=new float[]{x+r*c1,y+r*s1,z-h/2};
                    q[2]=new float[]{x+r*c1,y+r*s1,z+h/2}; q[3]=new float[]{x+r*c0,y+r*s0,z+h/2};
                    n0=new float[]{c0,s0,0}; n1=new float[]{c1,s1,0};
                }
                push(q[0][0],q[0][1],q[0][2],n0[0],n0[1],n0[2],col);
                push(q[1][0],q[1][1],q[1][2],n1[0],n1[1],n1[2],col);
                push(q[2][0],q[2][1],q[2][2],n1[0],n1[1],n1[2],col);
                push(q[0][0],q[0][1],q[0][2],n0[0],n0[1],n0[2],col);
                push(q[2][0],q[2][1],q[2][2],n1[0],n1[1],n1[2],col);
                push(q[3][0],q[3][1],q[3][2],n0[0],n0[1],n0[2],col);
                float[] ct=axisZ?new float[]{x,y,z+h/2}:new float[]{x,y+h/2,z};
                float[] cb=axisZ?new float[]{x,y,z-h/2}:new float[]{x,y-h/2,z};
                float[] nt=axisZ?new float[]{0,0,1}:new float[]{0,1,0};
                float[] nb=axisZ?new float[]{0,0,-1}:new float[]{0,-1,0};
                tri(ct,q[3],q[2],nt,col); tri(cb,q[1],q[0],nb,col);
            }
        }
        public void cone(float x,float y,float z,float r,float h,float[] col,int seg){
            float[] apex={x,y+h/2,z};
            for(int i=0;i<seg;i++){
                double a0=2*Math.PI*i/seg,a1=2*Math.PI*(i+1)/seg;
                float[] p0={x+r*(float)Math.cos(a0),y-h/2,z+r*(float)Math.sin(a0)};
                float[] p1={x+r*(float)Math.cos(a1),y-h/2,z+r*(float)Math.sin(a1)};
                float[] nrm={(float)Math.cos((a0+a1)/2),0.5f,(float)Math.sin((a0+a1)/2)};
                tri(p0,p1,apex,nrm,col);
            }
        }
        public void sphere(float x,float y,float z,float r,float[] col,int seg){
            for(int i=0;i<seg;i++)for(int j=0;j<seg/2;j++){
                double t0=Math.PI*j/(seg/2),t1=Math.PI*(j+1)/(seg/2);
                double p0=2*Math.PI*i/seg,p1=2*Math.PI*(i+1)/seg;
                float[][] q=new float[4][3];
                double[][] ang={{t0,p0},{t0,p1},{t1,p1},{t1,p0}};
                for(int k=0;k<4;k++){
                    double th=ang[k][0],ph=ang[k][1];
                    q[k][0]=x+r*(float)(Math.sin(th)*Math.cos(ph));
                    q[k][1]=y+r*(float)Math.cos(th);
                    q[k][2]=z+r*(float)(Math.sin(th)*Math.sin(ph));
                }
                float[] nrm={(q[0][0]-x)/r,(q[0][1]-y)/r,(q[0][2]-z)/r};
                tri(q[0],q[1],q[2],nrm,col); tri(q[0],q[2],q[3],nrm,col);
            }
        }
    }

    // ---- данни за ниво ----
    public final Geo geo=new Geo();
    public final ArrayList<float[]> colliders=new ArrayList<>();      // minx,miny,minz,maxx,maxy,maxz
    public final ArrayList<float[]> conveyors=new ArrayList<>();     // x,z,hx,hz,dirX,dirZ,speed,topY
    public final ArrayList<float[]> vents=new ArrayList<>();         // x,z,r
    public final ArrayList<float[]> freezeRays=new ArrayList<>();    // x,z,dirX,phase (лъч по X)
    public final ArrayList<float[]> portals=new ArrayList<>();       // x,z,tx,tz
    public final ArrayList<float[]> checkpoints=new ArrayList<>();   // x,z
    public final ArrayList<float[]> gearPos=new ArrayList<>();       // x,y,z
    public final ArrayList<float[]> cratePos=new ArrayList<>();      // x,z
    public final ArrayList<float[]> enemyPos=new ArrayList<>();      // x,z,type(0 чистач,1 охрана,2 стрелец,3 хокей),wx,wz
    public final ArrayList<float[]> powerPos=new ArrayList<>();      // x,z,type(0 магнит,1 светкавица,2 стоп,3 сърце)
    public final ArrayList<float[]> cubePos=new ArrayList<>();      // x,z
    public final ArrayList<float[]> switchPos=new ArrayList<>();     // x,z,id (0..2 мост / 3 врата куб)
    public final ArrayList<Object[]> monitors=new ArrayList<>();     // x,z,who,text
    public float startX=0,startZ=3,exitX=0,exitZ=10,cdX,cdY,cdZ;
    public float width=16,length=60,parTime=120;
    public int index,hero; // hero 0=Фърб 1=Пери
    public String name="",song="";
    public String storyTitle="",storyText="";
    public boolean isFinal=false;

    public static final int LEVEL_COUNT=19;
    public static int heroOf(int idx){ return idx==0?0:((idx-1)%2==0?0:1); }
    public static int numOf(int idx){ return idx==0?0:(idx+1)/2; }
    public static final String[] SONGS={"Gitchee Gitchee Goo","S.I.M.P. (Squirrels In My Pants)",
        "Busted","Backyard Beach","Ain't Got Rhythm","E.V.I.L. B.O.Y.S.","My Nemesis",
        "Perry the Platypus","F-Games","History of Rock","Ballad of Badbeard","Chains on Me",
        "My Chariot","Ready for the Bettys","He's a Bully","Shooting Star Milkshake Bar",
        "Impress My Professor","My Goody Two-Shoes Brother","S'Winter"};
    private static final String[] FERB_NAMES={"Входът на Evil Inc.","Лентите на гибелта",
        "Складът с кубове","Замръзналият коридор","Порталите","Машинната зала",
        "Кулите на Дуфеншмирц","Хокей-инаторът","Клетката на Финиъс"};
    private static final String[] PERRY_NAMES={"Агент П влиза","Преследването",
        "Производствените линии","Ледените лъчи","Порталният лабиринт","Охраната",
        "Високите платформи","Хокей-инаторът","Замразеният Дуфеншмирц"};

    public void collide(float x,float y,float z,float sx,float sy,float sz){
        colliders.add(new float[]{x-sx/2,y-sy/2,z-sz/2,x+sx/2,y+sy/2,z+sz/2});
    }
    private void solid(float x,float y,float z,float sx,float sy,float sz,float[] c){
        geo.box(x,y,z,sx,sy,sz,c); collide(x,y,z,sx,sy,sz);
    }
    private void floorSlab(float x1,float x2,float z1,float z2,float top,float[] c,float[] c2){
        // основа + детайлни плочки 1x1м с фуги и лека вариация на нюанса,
        // като шахматните подове от снимката (зелен/лилав)
        geo.box((x1+x2)/2,top-0.17f,(z1+z2)/2,x2-x1,0.34f,z2-z1,GREY_D);
        for(float x=x1;x<x2-0.01f;x+=1)for(float z=z1;z<z2-0.01f;z+=1){
            int ix=(int)Math.round(x-x1),iz=(int)Math.round(z-z1);
            boolean alt=((ix+iz)%2==0);
            float[] base=alt?c:c2;
            float sh=0.94f+((ix*7+iz*13)%5)*0.03f;
            float[] col={Math.min(1,base[0]*sh),Math.min(1,base[1]*sh),Math.min(1,base[2]*sh)};
            geo.quadTop(x+0.5f,top+0.012f,z+0.5f,0.94f,0.94f,col);
        }
        colliders.add(new float[]{x1,top-0.3f,z1,x2,top,z2});
    }
    private void platform(float x,float y,float z,float sx,float sz){
        geo.box(x,y-0.18f,z,sx,0.36f,sz,GREY);
        geo.box(x,y+0.02f,z,sx,0.06f,sz,CYAN_D);
        for(float i=-sx/2;i<sx/2;i+=0.8f)
            geo.box(x+i+0.4f,y+0.06f,z-sz/2+0.22f,0.8f,0.05f,0.4f,((int)((i+sx/2)/0.8f)%2==0)?YELLOW:BLACK);
        collide(x,y-0.18f,z,sx,0.36f,sz);
    }
    private void machine(float x,float z){
        geo.box(x,1.4f,z,2.2f,2.8f,1.4f,GREY_D);
        geo.box(x,2.85f,z,2.3f,0.18f,1.5f,GREY);
        geo.box(x,2.05f,z,1.85f,1.25f,1.5f,BLACK);
        geo.box(x,2.05f,z+0.04f,1.6f,1.0f,1.52f,CYAN);
        for(int i=0;i<4;i++)
            geo.box(x-0.6f+i*0.4f,1.85f+((i*37)%4)*0.13f,z+0.82f,0.26f,0.34f+((i*29)%3)*0.18f,0.05f,WHITE);
        geo.box(x,0.72f,z,1.95f,0.55f,1.52f,PURPLE);
        for(int i=0;i<4;i++) geo.sphere(x-0.66f+i*0.44f,0.72f,z+0.8f,0.12f,i%3==0?RED:i%3==1?YELLOW:PLANT,7);
        for(int i=0;i<3;i++) geo.box(x,0.28f+i*0.16f,z+0.72f,1.7f,0.07f,0.06f,GREY); // решетка
        geo.cyl(x+0.85f,3.35f,z,0.16f,0.9f,GREY,false,8);
        geo.cyl(x-0.85f,3.25f,z,0.12f,0.7f,ORANGE,false,8);
        collide(x,1.4f,z,2.4f,2.8f,1.7f);
    }
    private void plant(float x,float z){
        // голямо растение в лилава саксия като на снимката
        geo.cyl(x,0.55f,z,0.78f,1.1f,PURPLE_D,false,12);
        geo.cyl(x,1.12f,z,0.86f,0.18f,PURPLE,false,12);
        geo.cone(x,2.15f,z,1.25f,2.1f,PLANT,9);
        geo.cone(x+0.55f,1.7f,z+0.3f,0.8f,1.5f,GREEN_F,8);
        geo.cone(x-0.55f,1.75f,z-0.25f,0.72f,1.6f,PLANT,8);
        geo.cone(x,1.55f,z+0.55f,0.62f,1.25f,GREEN_F,8);
        geo.sphere(x,2.9f,z,0.42f,PLANT,9);
        collide(x,0.65f,z,1.45f,1.3f,1.45f);
    }
    private void poster(float x,float y,float z,boolean alongX,float[] c){
        // снимки от епизоди / Агент П по стените, както в оригинала
        boolean perry=((int)(Math.abs(x*3+z*7))%2==0);
        if(alongX){ geo.box(x,y,z,2.0f,2.6f,0.1f,WHITE); geo.box(x,y,z+0.07f,1.7f,2.3f,0.05f,c);
            if(perry){ geo.sphere(x,y+0.25f,z+0.12f,0.5f,TEAL,9);
                geo.box(x,y+0.78f,z+0.12f,0.85f,0.14f,0.08f,BROWN);
                geo.box(x,y+0.98f,z+0.12f,0.55f,0.34f,0.08f,BROWN);
                geo.box(x,y-0.12f,z+0.16f,0.55f,0.2f,0.06f,ORANGE);
                geo.box(x,y-0.75f,z+0.12f,0.95f,0.55f,0.06f,TEAL);
            }else{ geo.sphere(x,y+0.45f,z+0.12f,0.42f,SKIN,8);
                geo.box(x,y-0.65f,z+0.12f,0.9f,0.8f,0.06f,PURPLE_D); }
        }else{ geo.box(x,y,z,0.1f,2.6f,2.0f,WHITE); geo.box(x+0.07f,y,z,0.05f,2.3f,1.7f,c);
            if(perry){ geo.sphere(x+0.12f,y+0.25f,z,0.5f,TEAL,9);
                geo.box(x+0.12f,y+0.78f,z,0.08f,0.14f,0.85f,BROWN);
                geo.box(x+0.12f,y+0.98f,z,0.08f,0.34f,0.55f,BROWN);
                geo.box(x+0.16f,y-0.12f,z,0.06f,0.2f,0.55f,ORANGE);
                geo.box(x+0.12f,y-0.75f,z,0.06f,0.55f,0.95f,TEAL);
            }else{ geo.sphere(x+0.12f,y+0.45f,z,0.42f,SKIN,8);
                geo.box(x+0.12f,y-0.65f,z,0.06f,0.8f,0.9f,PURPLE_D); } }
    }
    private void panel(float x,float z,float dir){
        geo.box(x+dir*0.42f,2.6f,z,0.14f,3.6f,3.4f,PURPLE_L);
        geo.box(x+dir*0.55f,3.35f,z,0.08f,1.15f,2.3f,CYAN_D);
        geo.box(x+dir*0.62f,3.35f,z,0.05f,0.92f,2.05f,CYAN);
        for(int i=0;i<5;i++)
            geo.box(x+dir*0.66f,3.05f+((i*41)%5)*0.11f,z-0.8f+i*0.4f,0.04f,0.3f+((i*47)%4)*0.16f,0.24f,WHITE);
        for(int i=0;i<4;i++)
            geo.sphere(x+dir*0.58f,1.85f,z-1.05f+i*0.7f,0.13f,i%3==0?PLANT:i%3==1?RED:YELLOW,6);
    }
    private void gearLine(float x1,float z1,float x2,float z2,int n,float y){
        for(int i=0;i<n;i++){
            float t=n==1?0.5f:(float)i/(n-1);
            gearPos.add(new float[]{x1+(x2-x1)*t,y,z1+(z2-z1)*t});
        }
    }
    private void gearArc(float cx,float cz,float r,int n,float y){
        for(int i=0;i<n;i++){
            double a=Math.PI*i/Math.max(1,n-1);
            gearPos.add(new float[]{cx+(float)Math.cos(a)*r,y+(float)Math.sin(a)*1.6f,cz});
        }
    }
    private void monitor(float x,float z,String who,String text){
        monitors.add(new Object[]{x,z,who,text});
        geo.box(x,2.0f,z,0.35f,4.0f,0.35f,GREY_D);
        geo.box(x,3.6f,z,2.0f,1.5f,0.25f,BLACK);
        geo.box(x,3.6f,z+0.15f,1.75f,1.28f,0.06f,CYAN);
        geo.sphere(x,3.85f,z+0.22f,0.34f,SKIN,8);
        geo.box(x,3.15f,z+0.22f,0.8f,0.55f,0.06f,PINK);
        collide(x,2.0f,z,0.6f,4.0f,0.6f);
    }
    private void portalRing(float x,float z,float[] col){
        // голям кръгъл портал с червено-жълти диаманти като на снимката
        for(int i=0;i<20;i++){
            double a=2*Math.PI*i/20;
            float px=x+(float)Math.cos(a)*1.85f, py=2.05f+(float)Math.sin(a)*1.85f;
            geo.box(px,py,z,0.66f,0.66f,0.55f,i%2==0?PURPLE_D:GREY_D,(float)a);
            geo.box(px,py,z-0.32f,0.44f,0.44f,0.14f,i%2==0?RED:YELLOW,(float)(a+Math.PI/4));
            geo.box(x+(float)Math.cos(a)*1.52f,2.05f+(float)Math.sin(a)*1.52f,z-0.08f,
                    0.28f,0.28f,0.28f,col,(float)a);
        }
        geo.box(x,0.2f,z,4.6f,0.4f,1.5f,GREY_D);
        geo.box(x,0.46f,z,4.6f,0.14f,1.5f,YELLOW);
        geo.cyl(x-2.15f,0.85f,z,0.32f,1.7f,PURPLE,false,10);
        geo.cyl(x+2.15f,0.85f,z,0.32f,1.7f,PURPLE,false,10);
    }
    private void checkpointPortal(float x,float z){
        checkpoints.add(new float[]{x,z});
        geo.cyl(x,0.09f,z,1.25f,0.18f,CYAN_D,false,14);
        geo.cyl(x,0.16f,z,0.95f,0.08f,CYAN,false,14);
        for(int i=0;i<8;i++){
            double a=2*Math.PI*i/8;
            geo.box(x+(float)Math.cos(a)*1.35f,0.35f,z+(float)Math.sin(a)*1.35f,0.3f,0.7f,0.3f,PURPLE_L,(float)a);
        }
    }

    public Level(int idx){ build(idx); }

    private void build(int idx){
        index=idx; hero=heroOf(idx);
        int num=numOf(idx);
        isFinal=(num==9);
        name=idx==0?"Обучение":(hero==0?"Фърб "+num+": "+FERB_NAMES[num-1]
                                      :"Агент П "+num+": "+PERRY_NAMES[num-1]);
        song=SONGS[idx%SONGS.length];
        // сюжетни карти като в оригинала (кратки, пропускат се с докосване)
        if(idx==0){
            storyTitle="📋 Списъкът със задачи";
            storyText="Мама остави огромен списък със задачи. Финиъс и Фърб\n"
                +"построиха телепорти, за да се движат бързо из къщата.\n\n"
                +"Д-р Дуфеншмирц търсеше рядка птица за албума си със\n"
                +"стикери, видя телепорта и го копира с Дубликат-инатора —\n"
                +"точно когато Финиъс минаваше през него!\n\n"
                +"Финиъс изчезна в сградата на Дуфеншмирц.\n"
                +"Фърб грабна буталото и тръгна след брат си...";
        }else if(num==1&&hero==0){
            storyTitle="🟢 Фърб в Evil Inc.";
            storyText="Фърб се телепортира в сградата на Дуфеншмирц.\n"
                +"Някъде вътре е Финиъс. Събирай зъбни колела,\n"
                +"мини през Транспорт-инаторите и го намери!";
        }else if(num==1&&hero==1){
            storyTitle="🎩 Агент П в клетката";
            storyText="Дуфеншмирц заключи Агент П в клетка и се похвали\n"
                +"с копираните телепорти: „Транспорт-инатори на гибелта!“\n"
                +"Планът му се казва „Зло 2.0“.\n\n"
                +"Пери протегна ръка през телепорта, тя излезе от друг\n"
                +"и грабна ключа. Свободен е — преследвай Дуфеншмирц!";
        }else if(num==2){
            storyTitle="🏭 Лентите на гибелта";
            storyText="Дуфеншмирц избяга през телепорт и ядосан включи\n"
                +"конвейерните ленти на гибелта из цялата сграда.\n"
                +"Сега придвижването е още по-трудно...";
        }else if(num==3){
            storyTitle="⚙ 10 000 Транспорт-инатора";
            storyText="Дуфеншмирц се хвали по интеркома: скоро ще има\n"
                +"10 000 Транспорт-инатора и ще произвежда зли\n"
                +"изобретения без спиране. Трябва да бъде спрян!";
        }else if(num==4){
            storyTitle="❄ Тревога!";
            storyText="Финиъс търсеше карта, но натисна бутон на терминал —\n"
                +"включи Замръз-инаторите и алармата за натрапници!\n"
                +"Охранителните роботи го хванаха и го затвориха\n"
                +"в клетка със силово поле. Побързай!";
        }else if(num==9&&hero==0){
            storyTitle="🌉 Мостът към Финиъс";
            storyText="Финиъс е в клетката отпред, отвъд пропастта.\n"
                +"Включи 3-те ключа — мостът ще се построи,\n"
                +"клетката ще се изключи и ще избягате заедно!";
        }else if(num==9&&hero==1){
            storyTitle="🧊 Замразеният Дуфеншмирц";
            storyText="Изключи двете производствени линии. После обърни\n"
                +"Замръз-инатора срещу Дуфеншмирц — той дори има\n"
                +"час при зъболекар след половин час, но остава „само\n"
                +"заради теб“. Замрази го в безкрайния портал!";
        }else{
            storyTitle=name;
            storyText=hero==0
                ?"Фърб продължава да търси Финиъс из лабораторията.\nСъбирай колела, търси скритото CD и стигни до портала!"
                :"Агент П преследва Дуфеншмирц из сградата.\nСъбирай значки O.W.C.A. и спри „Зло 2.0“!";
        }
        Random rnd=new Random(1000+idx*77);
        int segs=idx==0?4:5+Math.min(4,num/2);          // 5..9 сегмента
        float W=idx==0?14:16+(num%3)*2;                  // ширина 16/18/20
        width=W; float segD=13f; length=segs*segD+10;
        parTime=45+segs*16;
        // теми като в трейлъра: синя лаборатория, светла зала, тъмно лилава,
        // леден коридор, лилаво-зелен лабиринт, сива лаборатория с тюркоазен под
        float[][][] themes={ // wall, floorA, floorB
            {PURPLE,GREEN_F,GREEN_D},{CYAN_D,PURPLE_D,PURPLE},{PURPLE,WHITE,GREEN_F},
            {PURPLE_D,PURPLE,PURPLE_L},{CYAN_D,ICE,CYAN},{GREEN_D,GREEN_F,GREY},
            {PURPLE,WHITE,PURPLE_L},{PURPLE_D,GREEN_D,PURPLE},{GREY_D,CYAN_D,TEAL},
            {PURPLE_D,PURPLE,GREEN_D}};
        float[][] th=themes[Math.min(9,num)];
        float[] wallC=th[0], floorA=th[1], floorB=th[2];
        float H=7f;
        // външни стени
        solid(0,H/2,-0.4f,W+1.4f,H,0.8f,wallC);
        solid(-W/2-0.4f,H/2,length/2,0.8f,H,length,wallC);
        solid(W/2+0.4f,H/2,length/2,0.8f,H,length,wallC);
        solid(0,H/2,length+0.4f,W+1.4f,H,0.8f,wallC);
        // ТУХЛЕНИ стени като на снимката: редове лилави тухли с фуги,
        // изместени на всеки ред (статична геометрия, строи се веднъж)
        for(int side=-1;side<=1;side+=2){
            float wx=side*(W/2-0.045f);
            for(int row=0;row<8;row++){
                float y=0.55f+row*0.82f;
                float off=(row%2)*1.0f;
                for(float z=-1+off;z<length;z+=2.0f){
                    float sh=0.88f+(((int)(z*3)+row*5)%5)*0.055f;
                    float[] bc={Math.min(1,wallC[0]*sh),Math.min(1,wallC[1]*sh),Math.min(1,wallC[2]*sh)};
                    geo.box(wx,y,z+1.0f,0.09f,0.74f,1.9f,bc);
                }
            }
        }
        // крайни стени също тухлени
        for(int row=0;row<8;row++){
            float y=0.55f+row*0.82f, off=(row%2)*1.0f;
            for(float x=-W/2-1+off;x<W/2+1;x+=2.0f){
                float sh=0.9f+(((int)(x*3)+row*7)%5)*0.05f;
                float[] bc={Math.min(1,wallC[0]*sh),Math.min(1,wallC[1]*sh),Math.min(1,wallC[2]*sh)};
                geo.box(x+1.0f,y,0.045f,1.9f,0.74f,0.09f,bc);
                geo.box(x+1.0f,y,length-0.045f,1.9f,0.74f,0.09f,bc);
            }
        }
        // ЦИАН СТЪКЛЕН ТАВАН с мрежа от греди и висящи кабели/лампи
        for(float x=-W/2;x<W/2-0.01f;x+=2)for(float z=0;z<length-0.01f;z+=3){
            int ix=(int)Math.round((x+W/2)/2),iz=(int)Math.round(z/3);
            float[] cc=((ix+iz)%2==0)?CYAN_D:TEAL;
            geo.quadBottom(x+1,H+0.55f,z+1.5f,1.92f,2.92f,cc);
        }
        for(float z=0;z<=length;z+=3) geo.box(0,H+0.48f,z,W,0.18f,0.22f,GREY_D);
        for(float x=-W/2;x<=W/2;x+=2) geo.box(x,H+0.48f,length/2,0.22f,0.18f,length,GREY_D);
        for(float z=4.5f;z<length;z+=9){
            for(int ci=-1;ci<=1;ci++){
                float cx=ci*W/4f;
                geo.cyl(cx,H-0.25f,z,0.035f,1.6f,BLACK,false,5);       // кабел
                geo.cyl(cx+0.35f,H-0.5f,z+0.8f,0.03f,1.1f,BLACK,false,5);
                geo.sphere(cx,H-1.12f,z,0.3f,WHITE,10);                  // лампа
                geo.cone(cx,H-0.82f,z,0.52f,0.45f,GREY,10);
            }
        }
        // детайл по стените: перваз, светлинна лента, панели, постери, тръби, лампи
        for(float z=4;z<length;z+=6.5f){
            geo.box(-W/2+0.06f,0.32f,z,0.12f,0.64f,6.4f,PURPLE_D);
            geo.box(W/2-0.06f,0.32f,z,0.12f,0.64f,6.4f,PURPLE_D);
            geo.box(-W/2+0.08f,5.9f,z,0.1f,0.16f,6.4f,CYAN);
            geo.box(W/2-0.08f,5.9f,z,0.1f,0.16f,6.4f,CYAN);
        }
        for(float z=7;z<length-4;z+=13){
            panel(-W/2,z,1); panel(W/2,z+6,-1);
            poster(-W/2+0.12f,3.4f,z+6.5f,false,rnd.nextBoolean()?ORANGE:TEAL);
            poster(W/2-0.12f,3.4f,z,false,rnd.nextBoolean()?PINK:CYAN_D);
        }
        for(float z=3;z<length;z+=6){
            geo.box(0,H+0.3f,z,W,0.35f,1.1f,GREY_D);
            geo.cyl(0,H-0.35f,z+3,0.07f,0.7f,GREY_D,false,6);
            geo.cone(0,H-0.85f,z+3,0.62f,0.55f,GREY,10);
            geo.sphere(0,H-1.08f,z+3,0.34f,WHITE,10);
        }
        geo.cyl(-W/2+0.55f,H-0.9f,length/2,0.3f,length,GREY,true,8);
        geo.cyl(W/2-0.55f,H-0.9f,length/2,0.3f,length,GREY,true,8);
        geo.cyl(-W/2+0.55f,H-1.55f,length/2,0.17f,length,ORANGE,true,8);
        geo.cyl(W/2-0.55f,H-1.55f,length/2,0.17f,length,CYAN_D,true,8);
        // дебели лилави колони, овални светещи прозорци, червени площадки (като трейлъра)
        for(float z=6.5f;z<length-3;z+=13){
            geo.cyl(-W/2+1.15f,3.5f,z,0.85f,7,PURPLE,false,12);
            geo.cyl(W/2-1.15f,3.5f,z+6.5f,0.85f,7,PURPLE,false,12);
            geo.cyl(-W/2+1.15f,6.7f,z,1.0f,0.5f,PURPLE_D,false,12);
            geo.cyl(W/2-1.15f,6.7f,z+6.5f,1.0f,0.5f,PURPLE_D,false,12);
            float[] winC=num==4?WHITE:num==3?PINK:ICE;
            geo.sphere(-W/2+0.18f,4.3f,z+6.5f,1.5f,winC,12);
            geo.sphere(W/2-0.18f,4.3f,z,1.5f,winC,12);
            if(num==4){ // ледени висулки
                geo.cone(-W/2+0.8f,6.2f,z+3,0.32f,1.7f,ICE,7);
                geo.cone(W/2-0.8f,6.2f,z+9,0.32f,1.7f,ICE,7);
            }
            if(num==3){ // бодливи сребърни опасности по пода (декор край стените)
                for(int i=0;i<4;i++){
                    geo.cone(-W/2+1.6f+i*0.55f,0.45f,z+2.2f,0.26f,0.9f,GREY,6);
                    geo.cone(W/2-1.6f-i*0.55f,0.45f,z+9.2f,0.26f,0.9f,GREY,6);
                }
            }
        }
        // голям знак на крайната стена
        geo.box(0,5.2f,length-0.1f,7.5f,1.5f,0.25f,RED);
        geo.box(0,5.2f,length-0.28f,7.1f,1.18f,0.1f,YELLOW);

        // сегменти
        int[] types=new int[segs];
        types[0]=0; types[segs-1]=9;
        int[] pool=segmentPool(idx,num);
        for(int i=1;i<segs-1;i++) types[i]=pool[(i-1+idx)%pool.length];
        if(isFinal&&segs>3){ types[segs-2]=10; }
        boolean cdPlaced=false;
        for(int s=0;s<segs;s++){
            float z0=s*segD, zc=z0+segD/2;
            buildSegment(types[s],s,z0,zc,W,segD,floorA,floorB,rnd,num);
            if(types[s]!=1&&types[s]!=8&&types[s]!=5){ // странични пътеки с колела/значки
                gearLine(-W/2+1.9f,z0+1.6f,-W/2+1.9f,z0+segD-1.6f,6,0.85f);
                gearLine(W/2-1.9f,z0+1.6f,W/2-1.9f,z0+segD-1.6f,6,0.85f);
            }
            if(s>0&&s<segs-1&&s%2==0) checkpointPortal(0,z0+1.2f);
            // странични машини/растения за атмосфера
            if(types[s]!=3){ machine(-W/2+1.6f,z0+2.2f); }
            plant(W/2-1.5f,z0+segD-2.0f);
            if(!cdPlaced&&s==segs-2){
                platform(W/2-2.6f,3.4f,zc,3.2f,3.2f);
                platform(W/2-2.6f,1.8f,zc-4.2f,2.6f,2.6f);
                cdX=W/2-2.6f; cdY=4.15f; cdZ=zc; cdPlaced=true;
                gearLine(W/2-2.6f,zc-4.2f,W/2-2.6f,zc,4,2.9f);
            }
        }
        startX=0; startZ=3;
        if(idx==0){ // дворът от началото: дърво, ограда, къща силует
            geo.cyl(-W/2+2.2f,2.2f,2.2f,0.45f,4.4f,BROWN,false,9);
            geo.sphere(-W/2+2.2f,5.4f,2.2f,2.1f,PLANT,12);
            geo.sphere(-W/2+3.4f,4.7f,2.2f,1.5f,GREEN_F,11);
            for(float x=-W/2+1;x<W/2-1;x+=1.15f) geo.box(x,0.75f,0.55f,0.95f,1.5f,0.14f,CREAM);
            geo.box(W/2-2.6f,1.7f,2.0f,4.4f,3.4f,0.5f,ORANGE);
            geo.cone(W/2-2.6f,4.1f,2.0f,2.9f,1.6f,RED,4);
        }
        // стартова платформа-портал (зелена телепорт площадка)
        geo.cyl(0,0.1f,3,1.5f,0.2f,PLANT,false,14);
        geo.cyl(0,0.16f,3,1.05f,0.14f,CYAN_D,false,14);
        checkpointPortal(0,3);
        // монитор в началото
        if(hero==0) monitor(-W/2+2.2f,5.5f,"Изабела",
            idx==0?"Здравей, Фърб! Движи се с джойстика, скачай с бутона СКОК. Двойният скок е от ракетните ти ботуши!"
                  :"Фърб! Финиъс е някъде напред. Събирай зъбни колела и внимавай за роботите!");
        else monitor(-W/2+2.2f,5.5f,"Майор Монограм",
            "Агент П, Дуфеншмирц е активирал Транспорт-инаторите. Спри го! Задръж СКОК във въздуха, за да се плъзгаш с планера.");
        if(num>=4) monitor(W/2-2.2f,length-16,hero==0?"Джинджър":"Д-р Дуфеншмирц",
            hero==0?"Скритото CD е някъде високо! И трофеите: колела, CD и време!"
                  :"Агент П?! Как влезе тук? ... Няма значение, роботите ми ще те спрат!");
    }
    private int[] segmentPool(int idx,int num){
        if(idx==0) return new int[]{1,2,6};
        // 1 яма,2 лента,3 куб,4 лед,5 портал,6 платформи,7 арена,8 вятър
        switch(Math.min(9,num)){
            case 1: return new int[]{1,6,2,1};
            case 2: return new int[]{2,1,7,6};
            case 3: return new int[]{3,2,6,7};
            case 4: return new int[]{4,1,3,7};
            case 5: return new int[]{5,4,6,2};
            case 6: return new int[]{7,3,5,4};
            case 7: return new int[]{6,8,1,7};
            case 8: return new int[]{7,4,5,3};
            default:return new int[]{4,7,6,5};
        }
    }
    private void enemies(float zc,int num,Random rnd,int count){
        for(int i=0;i<count;i++){
            float x=(rnd.nextFloat()-0.5f)*(width-7);
            float z=zc+(rnd.nextFloat()-0.5f)*7;
            int type=num>=8&&i==0?3:(rnd.nextFloat()<0.45f?0:rnd.nextFloat()<0.7f?1:2);
            enemyPos.add(new float[]{x,z,type,x+(rnd.nextFloat()-0.5f)*8,z+(rnd.nextFloat()-0.5f)*6});
        }
    }
    private void buildSegment(int type,int s,float z0,float zc,float W,float segD,
                              float[] fA,float[] fB,Random rnd,int num){
        float hw=W/2;
        switch(type){
            case 0: { // старт
                floorSlab(-hw,hw,z0,z0+segD,0,fA,fB);
                gearLine(0,z0+5,0,z0+11,7,0.85f);
                cratePos.add(new float[]{-hw+3,z0+9});
                break; }
            case 1: { // яма с платформи
                floorSlab(-hw,hw,z0,z0+3,0,fA,fB);
                floorSlab(-hw,hw,z0+segD-3,z0+segD,0,fA,fB);
                geo.box(0,-2.6f,zc,W,0.4f,segD-6,PURPLE_D); // дъно на ямата
                float px=-hw+3.5f;
                for(int i=0;i<3;i++){
                    platform(px,0.7f+i*0.55f,z0+4.6f+i*2.1f,3.4f,2.6f);
                    px+= (W-7)/2f;
                }
                gearLine(-hw+3.5f,z0+4.6f,hw-3.5f,z0+8.8f,9,2.2f);
                gearArc(0,z0+segD-1.5f,3,7,0.9f);
                if(num>=3) enemies(z0+segD-1.6f,num,rnd,1);
                break; }
            case 2: { // конвейерни ленти
                floorSlab(-hw,hw,z0,z0+segD,0,fA,fB);
                for(int i=0;i<2;i++){
                    float bx=i==0?-hw/2:hw/2, bz=zc+(i==0?-2.6f:2.6f);
                    float dir=i==0?1:-1;
                    geo.box(bx,0.16f,bz,hw-1.5f,0.32f,3.4f,GREY_D);
                    colliders.add(new float[]{bx-(hw-1.5f)/2,0,bz-1.7f,bx+(hw-1.5f)/2,0.32f,bz+1.7f});
                    conveyors.add(new float[]{bx,bz,(hw-1.5f)/2,1.7f,0,dir,3.4f+num*0.25f,0.32f});
                    geo.cyl(bx-(hw-1.5f)/2,0.32f,bz,0.34f,3.4f,ORANGE,true,8);
                    geo.cyl(bx+(hw-1.5f)/2,0.32f,bz,0.34f,3.4f,ORANGE,true,8);
                    gearLine(bx-(hw/2-2),bz,bx+(hw/2-2),bz,7,1.15f);
                }
                enemies(zc,num,rnd,num>=5?2:1);
                powerPos.add(new float[]{0,z0+1.6f,rnd.nextInt(3)});
                break; }
            case 3: { // куб върху ключ -> врата
                floorSlab(-hw,hw,z0,z0+segD,0,fA,fB);
                cubePos.add(new float[]{-hw+3.4f,z0+3.6f});
                switchPos.add(new float[]{hw-3.2f,z0+segD-4.6f,3});
                geo.cyl(hw-3.2f,0.1f,z0+segD-4.6f,1.05f,0.2f,RED,false,12);
                geo.cyl(hw-3.2f,0.22f,z0+segD-4.6f,0.8f,0.1f,YELLOW,false,12);
                // стена с врата в края на сегмента (динамична врата в Game)
                solid(-hw/2-1.6f,3.5f,z0+segD-1.2f,hw-3.2f,7,0.7f,PURPLE_L);
                solid(hw/2+1.6f,3.5f,z0+segD-1.2f,hw-3.2f,7,0.7f,PURPLE_L);
                geo.box(0,5.9f,z0+segD-1.2f,3.6f,2.2f,0.7f,PURPLE_L);
                collide(0,5.9f,z0+segD-1.2f,3.6f,2.2f,0.7f);
                gearLine(-hw+3,z0+7,hw-3,z0+7,9,0.85f);
                cratePos.add(new float[]{hw-3,z0+3});
                cratePos.add(new float[]{-hw+3,z0+segD-3.4f});
                monitor(-hw+2.2f,z0+6.5f,hero==0?"Мили":"Майор Монограм",
                    "Бутай куба върху червения ключ, за да се отвори вратата!");
                break; }
            case 4: { // замразяващи лъчи
                floorSlab(-hw,hw,z0,z0+segD,0,ICE,CYAN_D);
                for(int i=0;i<3;i++){
                    float rz=z0+3.4f+i*3.6f;
                    float ex=(i%2==0?-hw+0.9f:hw-0.9f);
                    geo.box(ex,2.0f,rz,1.3f,4.0f,1.3f,GREY_D);
                    geo.sphere(ex,3.6f,rz,0.55f,ICE,10);
                    geo.cone(ex,4.45f,rz,0.5f,0.8f,CYAN,8);
                    collide(ex,2.0f,rz,1.4f,4.0f,1.4f);
                    freezeRays.add(new float[]{ex,rz,i%2==0?1:-1,i*1.37f});
                }
                gearLine(0,z0+2,0,z0+segD-2,11,0.85f);
                enemies(zc,num,rnd,1);
                powerPos.add(new float[]{hw-2.6f,z0+segD-2,3});
                break; }
            case 5: { // портали през стена
                floorSlab(-hw,hw,z0,z0+segD,0,fA,fB);
                solid(0,3.5f,zc,W,7,0.8f,PURPLE_L);
                portalRing(-hw+3.4f,zc-2.6f,CYAN);
                portalRing(hw-3.4f,zc+2.6f,ORANGE);
                portals.add(new float[]{-hw+3.4f,zc-2.6f,hw-3.4f,zc+4.4f});
                portals.add(new float[]{hw-3.4f,zc+2.6f,-hw+3.4f,zc-4.4f});
                gearLine(-hw+3,z0+2.4f,hw-3,z0+2.4f,9,0.85f);
                gearLine(-hw+3,z0+segD-2.4f,hw-3,z0+segD-2.4f,9,0.85f);
                cratePos.add(new float[]{0,z0+segD-3.6f});
                enemies(z0+segD-2,num,rnd,2);
                break; }
            case 6: { // платформи нагоре
                floorSlab(-hw,hw,z0,z0+segD,0,fA,fB);
                float px=-hw+3;
                for(int i=0;i<4;i++){
                    platform(px,1.1f+i*0.95f,z0+3.2f+i*2.5f,3.6f,2.8f);
                    px+=(W-6)/3f;
                }
                gearLine(-hw+3,z0+3.2f,hw-3,z0+10.7f,11,2.6f);
                powerPos.add(new float[]{hw-3,z0+10.7f,rnd.nextInt(3)});
                enemies(z0+2.2f,num,rnd,1);
                break; }
            case 7: { // арена с роботи; късно ниво на Фърб = хокейна пързалка
                if(hero==0&&num>=8){
                    floorSlab(-hw,hw,z0,z0+segD,0,ICE,WHITE);
                    geo.box(0,0.55f,z0+0.4f,W-1,1.1f,0.35f,RED);
                    geo.box(0,0.55f,z0+segD-0.4f,W-1,1.1f,0.35f,RED);
                    geo.box(-hw+0.4f,0.55f,zc,0.35f,1.1f,segD-1,RED);
                    geo.box(hw-0.4f,0.55f,zc,0.35f,1.1f,segD-1,RED);
                    geo.box(0,0.06f,zc,W-2,0.1f,0.45f,CYAN_D);
                    geo.cyl(0,0.07f,zc,2.2f,0.12f,CYAN_D,false,18);
                }else floorSlab(-hw,hw,z0,z0+segD,0,PURPLE,PURPLE_D);
                geo.cyl(0,0.07f,zc,3.4f,0.14f,YELLOW,false,18);
                geo.cyl(0,0.1f,zc,2.9f,0.1f,PURPLE_L,false,18);
                enemies(zc,num,rnd,2+Math.min(3,num/3));
                cratePos.add(new float[]{-hw+2.8f,z0+2.8f});
                cratePos.add(new float[]{hw-2.8f,z0+segD-2.8f});
                gearArc(0,zc,4.6f,9,0.9f);
                powerPos.add(new float[]{0,zc,rnd.nextInt(3)});
                break; }
            case 8: { // вятърни шахти (планер/скок)
                floorSlab(-hw,hw,z0,z0+3.4f,0,fA,fB);
                floorSlab(-hw,hw,z0+segD-3.4f,z0+segD,0,fA,fB);
                geo.box(0,-2.6f,zc,W,0.4f,segD-6.8f,PURPLE_D);
                for(int i=0;i<2;i++){
                    float vx=i==0?-hw/2:hw/2, vz=zc+(i==0?-1.6f:1.6f);
                    geo.cyl(vx,0.35f,vz,1.5f,0.7f,GREY_D,false,12);
                    geo.cyl(vx,0.78f,vz,1.15f,0.16f,CYAN,false,12);
                    vents.add(new float[]{vx,vz,1.7f});
                    platform(vx,3.6f,vz+(i==0?3.4f:-3.4f),3.4f,3.0f);
                }
                gearLine(-hw/2,zc-1.6f,hw/2,zc+1.6f,9,3.2f);
                monitor(-hw+2.2f,z0+2.2f,hero==0?"Изабела":"Майор Монограм",
                    hero==0?"Вятърът те вдига! Скачай в шахтата и полети с двойния скок!"
                          :"Агент П, вятърните шахти ще те вдигнат. Задръж СКОК и се плъзгай!");
                break; }
            case 10: { // пред-финал: ключове / производствени линии
                floorSlab(-hw,hw,z0,z0+segD,0,PURPLE,PURPLE_D);
                if(hero==0){
                    switchPos.add(new float[]{-hw+3,z0+3.4f,0});
                    switchPos.add(new float[]{hw-3,z0+6.5f,1});
                    switchPos.add(new float[]{0,z0+segD-3.2f,2});
                    for(float[] sw:switchPos) if(sw[2]<3){
                        geo.cyl(sw[0],0.55f,sw[1],0.75f,1.1f,GREY_D,false,10);
                        collide(sw[0],0.55f,sw[1],1.5f,1.1f,1.5f);
                    }
                    monitor(-hw+2.2f,z0+8,  "Изабела",
                        "Финиъс е в клетката отпред! Включи 3-те ключа, за да се построи мостът!");
                }else{
                    switchPos.add(new float[]{-hw+3.2f,z0+4.2f,0});
                    switchPos.add(new float[]{hw-3.2f,z0+8.8f,1});
                    monitor(-hw+2.2f,z0+8,"Майор Монограм",
                        "Агент П, изключи двете производствени линии на Транспорт-инаторите!");
                }
                enemies(zc,num,rnd,3);
                gearLine(-hw+3,zc,hw-3,zc,11,0.85f);
                powerPos.add(new float[]{0,z0+2,1});
                break; }
            default: { // 9 финал/изход
                if(isFinal&&hero==0){
                    // яма + клетка на Финиъс (мостът се появява динамично)
                    floorSlab(-hw,hw,z0,z0+3.6f,0,fA,fB);
                    geo.box(0,-2.6f,z0+7.2f,W,0.4f,7.2f,PURPLE_D);
                    floorSlab(-5,5,z0+segD-2.6f,z0+segD,0.8f,PURPLE,PURPLE_D);
                    exitX=0; exitZ=z0+segD-1.6f;
                    // клетка
                    for(int i=0;i<8;i++){
                        double a=2*Math.PI*i/8;
                        geo.cyl((float)Math.cos(a)*2.3f,3.6f,exitZ+(float)Math.sin(a)*1.6f,0.09f,4.0f,CYAN,false,6);
                    }
                    geo.cyl(0,5.7f,exitZ,2.5f,0.35f,GREY_D,false,14);
                    gearArc(0,z0+2,3.4f,7,0.9f);
                }else if(isFinal&&hero==1){
                    floorSlab(-hw,hw,z0,z0+segD,0,PURPLE,PURPLE_D);
                    exitX=0; exitZ=z0+segD-3.4f;
                    portalRing(-3.6f,exitZ,ICE);
                    portalRing(3.6f,exitZ,ICE);
                    geo.box(0,0.8f,z0+4.4f,2.6f,1.6f,1.2f,GREY_D);
                    collide(0,0.8f,z0+4.4f,2.6f,1.6f,1.2f);
                    geo.box(0,1.75f,z0+4.4f,2.2f,0.25f,0.95f,ICE);
                    enemies(zc,num,rnd,2);
                    gearLine(-hw+3,z0+7,hw-3,z0+7,11,0.85f);
                }else{
                    floorSlab(-hw,hw,z0,z0+segD,0,fA,fB);
                    exitX=0; exitZ=z0+segD-3.2f;
                    portalRing(0,exitZ,CYAN);
                    gearLine(0,z0+2.4f,0,exitZ-2.4f,8,0.85f);
                    enemies(z0+4,num,rnd,num>=6?2:1);
                    cratePos.add(new float[]{-hw+3,z0+segD-3});
                    cratePos.add(new float[]{hw-3,z0+segD-3});
                }
                break; }
        }
    }
}
