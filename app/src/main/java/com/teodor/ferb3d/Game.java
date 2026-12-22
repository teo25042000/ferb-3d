package com.teodor.ferb3d;
import java.util.ArrayList;
import java.util.Random;

/** Игрова логика v2.0: 19 нива, Фърб + Агент П, трофеи, power-ups.
 *  Без алокации в горещия цикъл (освен редки събития). */
public class Game {
    public Level level;
    public final Sound sound; public final Prefs prefs;
    private final Random rnd=new Random();
    public int levelIndex=0, levelVersion=0;

    // вход от HUD
    public float joyX,joyY;
    public boolean joyActive=false; // HUD го държи true само докато пръстът е на джойстика
    public boolean btnJump;
    public boolean pressJump,pressAttack,pressInteract;
    public float camYaw=0,camPitch=0.80f,camDist=9.0f; // висока камера като в оригинала

    // играч
    public float px=0,py=0,pz=3,yaw=0,vy=0,speedXZ=0;
    private float velX=0,velZ=0;
    private final float[] scratchPos=new float[3];
    private final float[] moveDir=new float[2];
    public boolean grounded=true,gliding=false;
    public int jumps=0;
    public float health=100;
    public float animT=0,attackT=0,hurtT=0,landT=0,interactT=0,victoryT=0,defeatT=0,frozenT=0;
    public int combo=0; public float comboT=0,invuln=0,stepT=0;
    public boolean dead=false;
    public float checkpointX=0,checkpointZ=3;

    // ниво / прогрес
    public int gears=0,gearsTotal=0;
    public float levelTime=0;
    public boolean cdFound=false,levelComplete=false,gameWon=false;
    public boolean storyPause=false; // сюжетна карта на екрана
    public int trophiesEarned=0; // битове: 1 колела,2 CD,4 време
    public String toast=""; public float toastT=0;
    // диалогова лента долу с портрет (като оригинала)
    public String dlgWho="",dlgText=""; public float dlgT=0;
    public float shakeT=0,gearPulse=0,gearFlyT=0,bridgeT=0,teleportFlash=0;
    public float checkpointFxT=0,confettiT=0;
    private int hintStage=0; private float hintT=0;
    public void dialogue(String who,String text){
        if(!prefs.subtitles()){ say(who+": "+text); return; }
        dlgWho=who; dlgText=text; dlgT=6.5f;
    }
    public float time=0;
    public float magnetT=0,invincT=0,stopT=0;
    public boolean bridgeOn=false,doofFrozen=false;
    public int switchesOn=0;
    public float portalCd=0;
    private int monitorIdx=-1;
    private float intercomT=40; private int intercomIdx=0;
    private static final String[] DOOF_LINES={
        "Д-р Дуфеншмирц (интерком): Агент П?! Пак ли ти?",
        "Д-р Дуфеншмирц (интерком): Транспорт-инаторите ми са гениални, нали?",
        "Д-р Дуфеншмирц (интерком): Внимавай с лентите на гибелта, ха-ха!",
        "Д-р Дуфеншмирц (интерком): Обувките ти са развързани... шега!",
        "Д-р Дуфеншмирц (интерком): Още малко и 10 000 Транспорт-инатора са готови!"};

    public static class Enemy{
        public float x,y,z,yaw,hp,maxHp,speed,atkCd,flash,animT,scale=1;
        public int type; public boolean alive=true,aggro=false;
        public float wx,wz; public boolean toB=true; public float homeX,homeZ;
        public Enemy(float x,float z,int type){
            this.x=x;this.z=z;this.type=type;homeX=x;homeZ=z;
            hp=maxHp=type==0?13:type==1?26:type==2?26:39;
            speed=type==0?2.0f:type==1?3.1f:type==2?2.0f:2.4f;
            scale=type==3?1.65f:1f;
        }
    }
    public static class Pickup{ public float x,y,z,ox,oz; public int type; public boolean taken;
        public Pickup(float x,float y,float z,int t){this.x=x;this.y=y;this.z=z;ox=x;oz=z;type=t;} }
    // type: 0 gear/badge, 3 heart, 10 magnet, 11 lightning, 12 stop, 13 CD
    public static class Crate{ public float x,z; public boolean broken; public Crate(float x,float z){this.x=x;this.z=z;} }
    public static class Cube{ public float x,y,z,vy; public Cube(float x,float z){this.x=x;this.z=z;} }
    public static class Proj{ public float x,y,z,vx,vy,vz; public boolean alive=true; }
    public static class Particle{ public float x,y,z,vx,vy,vz,life,maxLife,r,g,b,size; }

    public final ArrayList<Enemy> enemies=new ArrayList<>();
    public final ArrayList<Pickup> pickups=new ArrayList<>();
    public final ArrayList<Crate> crates=new ArrayList<>();
    public final ArrayList<Cube> cubes=new ArrayList<>();
    public final ArrayList<Proj> projs=new ArrayList<>();
    public final Particle[] particles=new Particle[420];
    private int pIdx=0;
    public String nearLabel=null;
    private int nearKind=-1,nearId=-1; // 0 монитор,1 ключ/линия,2 конзола замразяване
    public float gearAngle=0;

    public Game(Prefs prefs,Sound sound,int startLevel){
        this.prefs=prefs;this.sound=sound;
        camDist=prefs.camDist();
        for(int i=0;i<particles.length;i++) particles[i]=new Particle();
        loadLevel(Math.max(0,Math.min(Level.LEVEL_COUNT-1,startLevel)));
    }
    /** Нулира ВСИЧКИЯ вход. Вика се при пауза, смяна на ниво, възраждане,
     *  завършено ниво и когато пръстът се вдигне/откаже. Без това джойстикът
     *  може да остане "заседнал" и Фърб върви сам напред. */
    public void resetInput(){
        joyX=0; joyY=0; joyActive=false;
        btnJump=false; pressJump=false; pressAttack=false; pressInteract=false;
    }
    public void loadLevel(int idx){
        resetInput();
        dlgWho="";dlgText="";dlgT=0;shakeT=0;gearPulse=0;gearFlyT=0;bridgeT=0;
        teleportFlash=0;checkpointFxT=0;confettiT=0;hintStage=0;hintT=1.2f;
        levelIndex=idx;
        level=new Level(idx);
        levelVersion++;
        enemies.clear();pickups.clear();crates.clear();cubes.clear();projs.clear();
        for(float[] c:level.cratePos) crates.add(new Crate(c[0],c[1]));
        for(float[] c:level.cubePos) cubes.add(new Cube(c[0],c[1]));
        for(float[] e:level.enemyPos){
            Enemy en=new Enemy(e[0],e[1],(int)e[2]); en.wx=e[3];en.wz=e[4];
            // ако роботът се роди вътре в машина/кутия/стена, намери
            // най-близкото свободно място около него (спирала)
            if(blocked(en.x,0,en.z,0.5f*en.scale,1.8f*en.scale)){
                float ox=en.x,oz=en.z; boolean placed=false;
                for(float r=0.8f;r<6f&&!placed;r+=0.8f)
                    for(int k=0;k<12&&!placed;k++){
                        double a=2*Math.PI*k/12;
                        float nx=ox+(float)Math.cos(a)*r, nz=oz+(float)Math.sin(a)*r;
                        if(Math.abs(nx)<level.width/2-1&&nz>1&&nz<level.length-1
                           &&!blocked(nx,0,nz,0.5f*en.scale,1.8f*en.scale)){
                            en.x=nx; en.z=nz; placed=true;
                        }
                    }
                if(!placed){ en.x=0; en.z=oz; }
            }
            enemies.add(en);
        }
        for(float[] g:level.gearPos) pickups.add(new Pickup(g[0],g[1],g[2],0));
        gearsTotal=level.gearPos.size();
        for(float[] p:level.powerPos)
            pickups.add(new Pickup(p[0],0.95f,p[1],(int)p[2]==3?3:10+(int)p[2]));
        pickups.add(new Pickup(level.cdX,level.cdY,level.cdZ,13));
        px=level.startX;pz=level.startZ;py=0;vy=0;velX=velZ=0;yaw=0;camYaw=0;
        checkpointX=px;checkpointZ=pz;
        health=100;gears=0;levelTime=0;cdFound=false;levelComplete=false;gameWon=false;
        trophiesEarned=0;magnetT=invincT=stopT=0;bridgeOn=false;doofFrozen=false;
        switchesOn=0;switchState[0]=switchState[1]=switchState[2]=false;dead=false;frozenT=0;portalCd=0;monitorIdx=-1;
        say(level.name+" — "+(level.hero==0?"събирай зъбни колела ⚙":"събирай значки O.W.C.A. 🏅")
            +" и стигни до портала!");
        sound.musicFor(idx,level.hero,false);
    }
    public String objective(){
        if(levelComplete) return "Нивото е завършено!";
        if(level.isFinal&&level.hero==0)
            return bridgeOn?"Премини моста и спаси Финиъс!":"Включи 3-те ключа за моста ("+switchesOn+"/3)";
        if(level.isFinal&&level.hero==1)
            return switchesOn>=2?"Замрази Дуфеншмирц от конзолата!":"Изключи производствените линии ("+switchesOn+"/2)";
        return level.name+" · "+(level.hero==0?"⚙ ":"🏅 ")+gears+"/"+gearsTotal;
    }
    public String heroName(){ return level.hero==0?"Фърб":"Агент П"; }

    // ---------- колизии ----------
    public boolean blocked(float x,float y,float z,float r,float h){
        for(float[] c:level.colliders){
            if(x+r>c[0]&&x-r<c[3]&&z+r>c[2]&&z-r<c[5]&&y+h>c[1]&&y<c[4]-0.45f) return true;
        }
        // врата на куба (сегмент тип 3): затворена докато кубът не е на ключа
        if(!cubeDoorOpen()){
            for(float[] sw:level.switchPos) if(sw[2]==3){
                float dz=sw[1]+4.6f-1.2f; // z на вратата спрямо ключа
                if(Math.abs(z-dz)<0.8f&&Math.abs(x)<1.8f+r&&y<4.3f) return true;
            }
        }
        for(Crate c:crates){
            if(c.broken) continue;
            if(x+r>c.x-0.6f&&x-r<c.x+0.6f&&z+r>c.z-0.6f&&z-r<c.z+0.6f&&y<0.75f) return true;
        }
        return false;
    }
    public boolean cubeDoorOpen(){
        for(float[] sw:level.switchPos) if(sw[2]==3){
            for(Cube c:cubes) if(dist(c.x,c.z,sw[0],sw[1])<1.15f) return true;
            return false;
        }
        return true;
    }
    public float support(float x,float y,float z){
        float best=-10f;
        for(float[] c:level.colliders){
            if(x>c[0]-0.2f&&x<c[3]+0.2f&&z>c[2]-0.2f&&z<c[5]+0.2f){
                float top=c[4];
                if(top<=y+0.55f&&top>best&&top<5.6f) best=top;
            }
        }
        for(Crate c:crates) if(!c.broken&&Math.abs(x-c.x)<0.8f&&Math.abs(z-c.z)<0.8f
                &&1.2f<=y+0.55f&&1.2f>best) best=1.2f;
        for(Cube c:cubes) if(Math.abs(x-c.x)<0.85f&&Math.abs(z-c.z)<0.85f
                &&c.y+1.2f<=y+0.55f&&c.y+1.2f>best) best=c.y+1.2f;
        if(bridgeOn&&Math.abs(x)<1.7f&&z>level.exitZ-9.5f&&z<level.exitZ+1.5f&&0.8f<=y+0.55f&&0.8f>best)
            best=0.8f;
        return best;
    }
    private void moveXZ(float dx,float dz,float r,float h,float[] pos,boolean isPlayer){
        // бутане на кубове от играча
        if(isPlayer){
            for(Cube c:cubes){
                float nx=pos[0]+dx,nz=pos[2]+dz;
                if(Math.abs(nx-c.x)<0.95f&&Math.abs(nz-c.z)<0.95f&&pos[1]<c.y+1.0f){
                    float pushX=dx,pushZ=dz;
                    float[] cp={c.x,c.y,c.z};
                    if(!blocked(cp[0]+pushX,cp[1],cp[2],0.62f,1.2f)) cp[0]+=pushX;
                    if(!blocked(cp[0],cp[1],cp[2]+pushZ,0.62f,1.2f)) cp[2]+=pushZ;
                    c.x=cp[0];c.z=cp[2];
                }
            }
        }
        if(!blocked(pos[0]+dx,pos[1],pos[2],r,h)) pos[0]+=dx;
        if(!blocked(pos[0],pos[1],pos[2]+dz,r,h)) pos[2]+=dz;
        pos[0]=Math.max(-level.width/2+0.5f,Math.min(level.width/2-0.5f,pos[0]));
        pos[2]=Math.max(0.6f,Math.min(level.length-0.6f,pos[2]));
    }
    public void spawnParticles(float x,float y,float z,int count,float r,float g,float b,float spread,float up){
        int q=Math.min(prefs.graphics(),prefs.fxQuality());
        int max=q==0?count/3:q==1?count*2/3:count;
        for(int i=0;i<max;i++){
            Particle p=particles[pIdx]; pIdx=(pIdx+1)%particles.length;
            p.x=x;p.y=y;p.z=z;
            p.vx=(rnd.nextFloat()-0.5f)*spread; p.vz=(rnd.nextFloat()-0.5f)*spread;
            p.vy=rnd.nextFloat()*up;
            p.maxLife=p.life=0.5f+rnd.nextFloat()*0.7f;
            p.r=r;p.g=g;p.b=b;p.size=0.10f+rnd.nextFloat()*0.12f;
        }
    }
    private void say(String s){ toast=s; toastT=5f; }
    public static void joystickToWorld(float camYaw,float joyX,float joyY,float[] out){
        float sin=(float)Math.sin(camYaw),cos=(float)Math.cos(camYaw);
        out[0]=sin*(-joyY)-cos*joyX;
        out[1]=cos*(-joyY)+sin*joyX;
    }
    public void update(float dt){
        if(dt>0.05f)dt=0.05f;
        time+=dt; animT+=dt;
        if(toastT>0)toastT-=dt;
        if(dlgT>0)dlgT-=dt;
        if(shakeT>0)shakeT-=dt;
        if(gearPulse>0)gearPulse-=dt*2.4f;
        if(gearFlyT>0)gearFlyT-=dt*1.5f;
        if(bridgeOn&&bridgeT<1)bridgeT=Math.min(1,bridgeT+dt*0.45f);
        if(teleportFlash>0)teleportFlash-=dt*2.6f;
        if(checkpointFxT>0)checkpointFxT-=dt;
        if(confettiT>0){ confettiT-=dt;
            if(rnd.nextFloat()<dt*30) spawnParticles(px+(rnd.nextFloat()-0.5f)*4,py+3.2f,
                pz+(rnd.nextFloat()-0.5f)*4,4,rnd.nextFloat(),rnd.nextFloat(),rnd.nextFloat(),1.5f,0.5f); }
        sound.musicFor(levelIndex,level.hero,invincT>0);
        if(invuln>0)invuln-=dt;
        if(attackT>0)attackT-=dt; if(hurtT>0)hurtT-=dt; if(landT>0)landT-=dt;
        if(interactT>0)interactT-=dt; if(frozenT>0)frozenT-=dt; if(portalCd>0)portalCd-=dt;
        if(magnetT>0)magnetT-=dt; if(invincT>0)invincT-=dt; if(stopT>0)stopT-=dt;
        if(comboT>0){comboT-=dt; if(comboT<=0)combo=0;}
        gearAngle+=dt*1.6f;
        if(storyPause){ velX=0;velZ=0;speedXZ=0; updateFx(dt); return; }
        if(levelComplete){ victoryT+=dt; velX=0;velZ=0;speedXZ=0; updateFx(dt); return; }
        levelTime+=dt;
        // подсказки като оригинала (Изабела/Монограм по монитора)
        if(hintT>0)hintT-=dt;
        if(hintStage<4&&hintT<=0){
            hintT=9f;
            if(levelIndex==0){
                if(hintStage==0)dialogue("Изабела","Фърб, движи се с левия джойстик. Накъдето плъзнеш палеца — натам вървиш!");
                else if(hintStage==1)dialogue("Изабела","Натисни СКОК два пъти във въздуха — ракетните ботуши ще те изстрелят!");
                else if(hintStage==2)dialogue("Изабела","АТАКА с буталото чупи кутии и роботи. Събирай зъбните колела!");
                else dialogue("Изабела","Зелените и червените портали са Транспорт-инатори — влизаш в единия, излизаш от другия!");
            }else if(level.hero==1&&hintStage==0)
                dialogue("Майор Монограм","Агент П, задръж СКОК във въздуха, за да се плъзгаш с планера. Вятърните шахти те вдигат.");
            else if(level.hero==0&&hintStage==0)
                dialogue("Изабела","Внимавай за охранителните роботи — втурват се! Два удара с буталото ги спират.");
            hintStage++;
        }
        if(level.hero==1&&level.index>0){
            intercomT-=dt;
            if(intercomT<=0){ intercomT=45;
                String line=DOOF_LINES[intercomIdx++%DOOF_LINES.length];
                dialogue("Д-р Дуфеншмирц",line.substring(line.indexOf(':')+2)); }
        }
        if(dead){ defeatT+=dt; velX=0;velZ=0;speedXZ=0; if(defeatT>2.0f) respawn(); updateFx(dt); return; }
        // ЗАЩИТА: без активен пръст на джойстика няма движение. Така дори
        // изгубено ACTION_UP (диалог, пауза, завършено ниво) не може да
        // остави Фърб да върви сам.
        if(!joyActive){ joyX=0; joyY=0; }
        float dead=Math.max(0.02f,Math.min(0.4f,prefs.joyDeadzone()));
        if(Math.hypot(joyX,joyY)<dead){ joyX=0; joyY=0; }

        // --- движение ---
        float mag=(float)Math.min(1,Math.hypot(joyX,joyY));
        float speed=mag<dead?0:mag<0.55f?2.7f:mag<0.88f?5.1f:7.1f;
        if(frozenT>0) speed*=0.25f;
        speed*=prefs.joySens();
        float wantVx=0,wantVz=0;
        if(prefs.tankControls()){
            // танково управление: ляво/дясно върти героя, нагоре напред, надолу назад
            if(Math.abs(joyX)>dead) yaw-=joyX*dt*2.6f;
            float fwd=-joyY;
            if(Math.abs(fwd)>dead){
                float sp=(Math.abs(fwd)<0.55f?2.7f:Math.abs(fwd)<0.88f?5.1f:7.1f)
                        *prefs.joySens()*(fwd<0?0.55f:1f)*(frozenT>0?0.25f:1f);
                wantVx=(float)Math.sin(yaw)*sp*Math.signum(fwd);
                wantVz=(float)Math.cos(yaw)*sp*Math.signum(fwd);
                speed=Math.abs(sp);
            } else speed=0;
        }else{
            joystickToWorld(camYaw,joyX,joyY,moveDir);
            float mx=moveDir[0],mz=moveDir[1];
            float ml=(float)Math.hypot(mx,mz);
            if(ml>0.01f&&speed>0){ wantVx=mx/ml*speed; wantVz=mz/ml*speed; }
        }
        // конвейер
        if(grounded){
            for(float[] cv:level.conveyors){
                if(Math.abs(px-cv[0])<cv[2]&&Math.abs(pz-cv[1])<cv[3]&&Math.abs(py-cv[7])<0.6f){
                    wantVx+=cv[4]*cv[6]; wantVz+=cv[5]*cv[6];
                }
            }
        }
        float accel=grounded?14f:6.5f;
        float k=1-(float)Math.exp(-accel*dt);
        velX+=(wantVx-velX)*k; velZ+=(wantVz-velZ)*k;
        float vMag=(float)Math.hypot(velX,velZ);
        if(vMag>0.08f){
            if(speed>0){
                float targetYaw=(float)Math.atan2(velX,velZ);
                yaw+=wrapAngle(targetYaw-yaw)*Math.min(1,dt*14);
            }
            scratchPos[0]=px;scratchPos[1]=py;scratchPos[2]=pz;
            moveXZ(velX*dt,velZ*dt,0.42f,1.7f,scratchPos,true);
            px=scratchPos[0];pz=scratchPos[2];
            speedXZ=vMag;
            if(grounded&&speed>0){ stepT-=dt*vMag; if(stepT<=0){stepT=2.2f;sound.step();
                if(vMag>4.5f) spawnParticles(px,py+0.12f,pz,3,0.75f,0.72f,0.62f,1.4f,0.7f); } }
        } else { speedXZ=0; velX=0; velZ=0; }

        // --- скок / двоен скок (Фърб) / планер (Пери) / вятър ---
        if(pressJump){
            if(grounded){ vy=8.8f; grounded=false; jumps=1; sound.jump();
                spawnParticles(px,py+0.1f,pz,8,0.8f,0.8f,0.8f,2,1); }
            else if(level.hero==0&&jumps<2){ vy=8.2f; jumps=2; sound.rocket();
                spawnParticles(px,py+0.1f,pz,22,1,0.45f,0.05f,2.2f,-3);
                spawnParticles(px,py+0.05f,pz,12,0.55f,0.55f,0.58f,2.8f,-1); }
            pressJump=false;
        }
        gliding=level.hero==1&&btnJump&&!grounded&&vy<1.5f;
        boolean inVent=false;
        for(float[] v:level.vents){
            if(dist(px,pz,v[0],v[1])<v[2]&&py<4.6f){ inVent=true; break; }
        }
        if(inVent){
            vy+=(5.2f-vy)*Math.min(1,dt*4); grounded=false;
            if(rnd.nextFloat()<dt*20) spawnParticles(px,py,pz,2,0.7f,0.95f,1,1.5f,3);
        }else if(gliding){
            vy=Math.max(vy-3.2f*dt,-1.7f);
            velX+= (float)Math.sin(yaw)*dt*2.2f; velZ+=(float)Math.cos(yaw)*dt*2.2f;
        }else{
            vy-=22*dt; if(vy<-14)vy=-14;
        }
        float sup=support(px,py,pz);
        py+=vy*dt;
        if(py>5.6f){py=5.6f; if(vy>0)vy=0;}
        if(py<=sup){
            if(!grounded&&vy<-4.5f){ landT=0.3f; sound.land();
                spawnParticles(px,sup+0.1f,pz,10,0.7f,0.7f,0.6f,2.5f,1); }
            py=sup; vy=0; grounded=true; jumps=0;
        }else if(py>sup+0.05f) grounded=false;
        if(py<-3.2f){ // падна в яма -> портална контролна точка
            sound.teleport();
            resetInput();
            px=checkpointX;pz=checkpointZ;py=support(px,2,pz);if(py<-1)py=0;vy=0;velX=velZ=0;
            hurtPlayer(6,true);
            say("Опа! Връщане към контролния портал.");
        }
        // кубове гравитация
        for(Cube c:cubes){
            float cs=support(c.x,c.y+0.4f,c.z);
            // support включва самия куб; коригираме ако е той
            if(Math.abs(cs-(c.y+1.2f))<0.01f) cs=supportExcluding(c);
            if(c.y>cs){ c.vy-=20*dt; c.y+=c.vy*dt; if(c.y<cs){c.y=cs;c.vy=0;} }
            else { c.y=cs; c.vy=0; }
            if(c.y<-3){ c.x=level.cubePos.get(0)[0]; c.z=level.cubePos.get(0)[1]; c.y=0; }
        }
        // --- атака / взаимодействие ---
        if(pressAttack){ pressAttack=false; doAttack(); }
        updateNear();
        if(pressInteract){ pressInteract=false; doInteract(); }
        // портали
        if(portalCd<=0){
            for(float[] p:level.portals){
                if(dist(px,pz,p[0],p[1])<1.35f&&py<2.2f){
                    spawnParticles(px,py+1,pz,30,0.2f,0.9f,1,4,4);
                    px=p[2];pz=p[3];py=support(px,2,pz);if(py<-1)py=0;vy=0;
                    portalCd=1.6f; sound.teleport(); teleportFlash=1f;
                    spawnParticles(px,py+1,pz,30,1,0.6f,0.1f,4,4);
                    break;
                }
            }
        }
        // контролни точки
        for(float[] c:level.checkpoints){
            if(dist(px,pz,c[0],c[1])<1.7f&&(checkpointX!=c[0]||checkpointZ!=c[1])){
                checkpointX=c[0];checkpointZ=c[1]; checkpointFxT=1.4f;
                spawnParticles(px,py+0.4f,pz,30,0.3f,1f,0.45f,3.5f,4);
                spawnParticles(px,py+0.4f,pz,18,0.2f,0.9f,1,3,3);
                say("Контролна точка ✓");
            }
        }
        // замразяващи лъчи
        for(float[] r:level.freezeRays){
            if(rayActive(r)){
                float beamZ=r[1];
                boolean inPath=r[2]>0? px>r[0] : px<r[0];
                if(inPath&&Math.abs(pz-beamZ)<0.75f&&py<3.4f&&frozenT<=0){
                    frozenT=1.6f; sound.freeze(); hurtPlayer(7,false);
                    say("Замразен си! Изчакай лъчът да спре.");
                }
            }
        }
        updatePickups(dt);
        updateEnemies(dt);
        updateProjs(dt);
        updateFx(dt);
        // изход
        if(dist(px,pz,level.exitX,level.exitZ)<1.9f){
            if(level.isFinal&&level.hero==0&&!bridgeOn){ /* мостът още го няма */ }
            else if(level.isFinal&&level.hero==1&&!doofFrozen){
                if(toastT<=0) say("Първо замрази Дуфеншмирц от конзолата!");
            }
            else completeLevel();
        }
    }
    public boolean rayActive(float[] r){
        float cyc=(time+r[3])%4.2f;
        return cyc<2.4f;
    }
    private float supportExcluding(Cube self){
        float best=-10f;
        for(float[] c:level.colliders){
            if(self.x>c[0]-0.2f&&self.x<c[3]+0.2f&&self.z>c[2]-0.2f&&self.z<c[5]+0.2f){
                float top=c[4];
                if(top<=self.y+0.55f&&top>best&&top<5.6f) best=top;
            }
        }
        return best<-1?0:best;
    }
    private void updateNear(){
        nearKind=-1;nearId=-1;nearLabel=null;
        float best=3.0f;
        for(int i=0;i<level.monitors.size();i++){
            Object[] m=level.monitors.get(i);
            float d=dist(px,pz,(Float)m[0],(Float)m[1]);
            if(d<best){best=d;nearKind=0;nearId=i;nearLabel="Гледай монитора ("+m[2]+")";}
            if(d<2.6f&&monitorIdx!=i){ monitorIdx=i; dialogue((String)m[2],(String)m[3]); }
        }
        for(float[] sw:level.switchPos){
            if(sw[2]>=3) continue;
            int id=(int)sw[2];
            if(level.hero==1&&id>=2) continue;
            if(switchDone(id)) continue;
            float d=dist(px,pz,sw[0],sw[1]);
            if(d<best){best=d;nearKind=1;nearId=id;
                nearLabel=level.hero==0?"Включи ключа за моста":"Изключи производствената линия";}
        }
        for(int i=0;i<cubes.size();i++){
            Cube c=cubes.get(i);
            float d=dist(px,pz,c.x,c.z);
            if(d<2.6f&&d<best+0.4f){best=d;nearKind=3;nearId=i;
                nearLabel="Дръпни куба към теб";}
        }
        if(level.isFinal&&level.hero==1&&switchesOn>=2&&!doofFrozen){
            float d=dist(px,pz,0,level.length-13+4.4f);
            if(d<best+0.6f){nearKind=2;nearId=0;nearLabel="Замрази Дуфеншмирц!";}
        }
    }
    private final boolean[] switchState=new boolean[3];
    public boolean switchDone(int id){ return id<3&&switchState[id]; }
    private void doInteract(){
        if(nearKind<0) return;
        interactT=0.5f;
        if(nearKind==0){
            Object[] m=level.monitors.get(nearId);
            dialogue((String)m[2],(String)m[3]); sound.machine();
        }else if(nearKind==1){
            switchState[nearId]=true; switchesOn++; sound.machine();
            float[] sw=null;
            for(float[] s:level.switchPos) if((int)s[2]==nearId) sw=s;
            if(sw!=null) spawnParticles(sw[0],1.6f,sw[1],30,0.2f,0.9f,1,4,5);
            if(level.hero==0){
                say("Ключ "+switchesOn+"/3 включен!");
                if(switchesOn>=3){ bridgeOn=true; sound.victory();
                    say("Мостът към клетката на Финиъс е построен!"); }
            }else{
                say("Производствена линия "+switchesOn+"/2 спряна!");
                if(switchesOn>=2) say("Сега към конзолата — замрази Дуфеншмирц!");
            }
        }else if(nearKind==3){
            // куб, заклещен в ъгъл/до стена, може да се дръпне обратно
            Cube c=cubes.get(nearId);
            float dx=px-c.x,dz=pz-c.z,d=Math.max(0.4f,(float)Math.hypot(dx,dz));
            float nx=c.x+dx/d*1.25f,nz=c.z+dz/d*1.25f;
            if(!blocked(nx,c.y,c.z,0.62f,1.2f)) c.x=nx;
            if(!blocked(c.x,c.y,nz,0.62f,1.2f)) c.z=nz;
            sound.machine();
            spawnParticles(c.x,c.y+1.3f,c.z,12,0.2f,0.9f,1,3,3);
        }else if(nearKind==2){
            doofFrozen=true; sound.freeze();
            spawnParticles(0,2,level.exitZ,60,0.65f,0.9f,1,7,6);
            say("Дуфеншмирц е замразен в порталния цикъл! Бягай към изхода!");
        }
    }
    private void doAttack(){
        attackT=0.32f; combo=comboT>0?Math.min(3,combo+1):1; comboT=0.9f;
        float fx=(float)Math.sin(yaw),fz=(float)Math.cos(yaw);
        boolean hitAny=false;
        for(Enemy e:enemies){
            if(!e.alive) continue;
            float dx=e.x-px,dz=e.z-pz,d=(float)Math.hypot(dx,dz);
            if(d<2.3f*e.scale&&Math.abs(e.y-py)<2.4f&&(dx*fx+dz*fz)/(d+0.001f)>0.2f){
                damageEnemy(e,13,fx,fz); hitAny=true;
            }
        }
        for(Crate c:crates){
            if(c.broken) continue;
            if(dist(px,pz,c.x,c.z)<2.1f){
                c.broken=true; hitAny=true; sound.hit();
                spawnParticles(c.x,0.8f,c.z,22,0.6f,0.4f,0.2f,4,4);
                for(int i=0;i<3;i++)
                    pickups.add(new Pickup(c.x+(rnd.nextFloat()-0.5f)*1.6f,0.85f,
                                           c.z+(rnd.nextFloat()-0.5f)*1.6f,0));
            }
        }
        if(!hitAny) sound.hit();
    }
    private void damageEnemy(Enemy e,float dmg,float kx,float kz){
        e.hp-=dmg; e.flash=0.18f; e.aggro=true; sound.hit();
        spawnParticles(e.x,e.y+1.3f*e.scale,e.z,14,1,0.6f,0.1f,4,4);
        scratchPos[0]=e.x;scratchPos[1]=e.y;scratchPos[2]=e.z;
        moveXZ(kx*(e.type==3?0.2f:0.7f),kz*(e.type==3?0.2f:0.7f),0.5f*e.scale,1.8f,scratchPos,false);
        e.x=scratchPos[0];e.z=scratchPos[2];
        if(e.hp<=0&&e.alive){
            e.alive=false; sound.robotDie();
            if(prefs.screenShake()) shakeT=Math.max(shakeT,e.type==3?0.55f:0.32f);
            spawnParticles(e.x,e.y+1,e.z,48,1,0.5f,0.1f,7,6);
            spawnParticles(e.x,e.y+1,e.z,22,0.35f,0.35f,0.38f,5,5);
            for(int i=0;i<2;i++)
                pickups.add(new Pickup(e.x+(rnd.nextFloat()-0.5f)*2f,0.85f,
                                       e.z+(rnd.nextFloat()-0.5f)*2f,0));
            say(e.type==3?"Хокей-инаторът е унищожен!":"Робот унищожен!");
        }
    }
    private void hurtPlayer(float dmg,boolean ignoreInvuln){
        if(invincT>0||dead||levelComplete) return;
        if(invuln>0&&!ignoreInvuln) return;
        health-=dmg; invuln=0.85f; hurtT=0.4f; sound.hurt();
        if(!ignoreInvuln&&gears>0){ // удар разпилява до 5 колела/значки
            int scatter=Math.min(5,gears); gears-=scatter;
            for(int i=0;i<scatter;i++){
                double a=2*Math.PI*i/scatter+rnd.nextFloat();
                pickups.add(new Pickup(px+(float)Math.cos(a)*1.7f,py+0.9f,
                                       pz+(float)Math.sin(a)*1.7f,0));
            }
            say("Ох! Разпиля "+scatter+(level.hero==0?" зъбни колела!":" значки!"));
        }
        spawnParticles(px,py+1.2f,pz,12,1,0.2f,0.2f,3,3);
        if(health<=0){ health=0; dead=true; defeatT=0;
            say(heroName()+" е повален..."); }
    }
    private void respawn(){
        resetInput();
        dead=false; health=100;
        px=checkpointX;pz=checkpointZ;py=support(px,2,pz);if(py<-1)py=0;vy=0;velX=velZ=0;
        say("Отново в играта! "+objective());
    }
    private void updatePickups(float dt){
        for(Pickup p:pickups){
            if(p.taken) continue;
            float d=dist(px,pz,p.x,p.z);
            if(p.type==0&&magnetT>0&&d<6.5f&&Math.abs(py+0.9f-p.y)<3f){
                float pull=dt*9f;
                p.x+=(px-p.x)/Math.max(0.3f,d)*pull;
                p.z+=(pz-p.z)/Math.max(0.3f,d)*pull;
                p.y+=((py+0.9f)-p.y)*dt*6;
            }
            if(d<1.05f&&Math.abs(py+0.9f-p.y)<1.7f){
                p.taken=true;
                switch(p.type){
                    case 0: gears++; sound.pickup(); gearPulse=1f; gearFlyT=1f;
                        spawnParticles(p.x,p.y,p.z,12,1,0.85f,0.15f,3,3.5f); break;
                    case 3: health=Math.min(100,health+40); sound.pickup(); say("+Здраве ❤"); break;
                    case 10: magnetT=12; sound.powerup();
                        say("🧲 МАГНИТ! Колелата летят към теб!"); break;
                    case 11: invincT=10; sound.powerup();
                        say("⚡ НЕУЯЗВИМОСТ! Докосвай роботите, за да ги унищожиш!"); break;
                    case 12: stopT=8; sound.powerup();
                        say("🛑 СТОП! Роботите са спрени!"); break;
                    case 13: cdFound=true; sound.victory();
                        say("💿 Скрито CD! Отключена песен: „"+level.song+"“"); break;
                }
            }
        }
    }
    private void updateEnemies(float dt){
        for(Enemy e:enemies){
            if(!e.alive) continue;
            e.animT+=dt; if(e.flash>0)e.flash-=dt; if(e.atkCd>0)e.atkCd-=dt;
            float dx=px-e.x,dz=pz-e.z,d=(float)Math.hypot(dx,dz);
            // неуязвимост: докосване унищожава
            if(invincT>0&&d<1.5f*e.scale&&Math.abs(py-e.y)<2.2f){
                damageEnemy(e,999,dx/Math.max(0.4f,d),dz/Math.max(0.4f,d)); continue;
            }
            if(stopT>0) continue;
            if(d<13&&Math.abs(py-e.y)<4) e.aggro=true;
            float tx,tz,sp=e.speed;
            if(e.aggro&&!dead){
                if(e.type==2&&d<5.5f){ tx=e.x-dx/d*3; tz=e.z-dz/d*3; }
                else if(e.type==2&&d<9.5f){ tx=e.x; tz=e.z; }
                else { tx=px; tz=pz; if(e.type==1&&d<6) sp=4.4f; } // охраната се втурва
                e.yaw=(float)Math.atan2(dx,dz);
                if(e.type!=2&&d<1.9f*e.scale&&e.atkCd<=0&&Math.abs(py-e.y)<2){
                    e.atkCd=1.25f; hurtPlayer(e.type==3?16:9,false);
                }
                if(e.type==2&&d<12&&d>2.2f&&e.atkCd<=0){
                    e.atkCd=2.3f; sound.shoot();
                    Proj p=new Proj(); p.x=e.x;p.y=e.y+1.5f;p.z=e.z;
                    float t=d/11f;
                    p.vx=dx/t*0.92f; p.vz=dz/t*0.92f; p.vy=((py+1)-p.y)/t;
                    projs.add(p);
                }
            }else{
                float wx=e.toB?e.wx:e.homeX, wz=e.toB?e.wz:e.homeZ;
                if(dist(e.x,e.z,wx,wz)<0.7f) e.toB=!e.toB;
                tx=wx;tz=wz;sp=e.speed*0.45f;
                if(dist(e.x,e.z,tx,tz)>0.1f) e.yaw=(float)Math.atan2(tx-e.x,tz-e.z);
            }
            float mdx=tx-e.x,mdz=tz-e.z,md=(float)Math.hypot(mdx,mdz);
            if(md>0.25f){
                scratchPos[0]=e.x;scratchPos[1]=e.y;scratchPos[2]=e.z;
                moveXZ(mdx/md*sp*dt,mdz/md*sp*dt,0.5f*e.scale,1.8f*e.scale,scratchPos,false);
                e.x=scratchPos[0];e.z=scratchPos[2];
            }
            float es=support(e.x,e.y+0.4f,e.z);
            e.y=es<-1?0:es;
        }
    }
    private void updateProjs(float dt){
        for(Proj p:projs){
            if(!p.alive) continue;
            p.x+=p.vx*dt;p.y+=p.vy*dt;p.z+=p.vz*dt;
            if(p.y<0.1f||blocked(p.x,p.y-0.8f,p.z,0.15f,1.6f)){ p.alive=false;
                spawnParticles(p.x,Math.max(0.3f,p.y),p.z,8,1,0.4f,0.1f,3,3); continue; }
            if(dist(px,pz,p.x,p.z)<0.65f&&Math.abs(py+1-p.y)<1.1f){ p.alive=false; hurtPlayer(8,false); }
        }
    }
    private void updateFx(float dt){
        for(Particle p:particles){
            if(p.life<=0) continue;
            p.life-=dt; p.x+=p.vx*dt;p.y+=p.vy*dt;p.z+=p.vz*dt; p.vy-=6*dt;
            if(p.y<0.05f){p.y=0.05f;p.vy=0;}
        }
    }
    private void completeLevel(){
        resetInput(); velX=0;velZ=0;speedXZ=0;
        levelComplete=true; victoryT=0; confettiT=2.6f; sound.victory();
        trophiesEarned=0;
        if(gears>=gearsTotal) trophiesEarned|=1;
        if(cdFound) trophiesEarned|=2;
        if(levelTime<=level.parTime) trophiesEarned|=4;              // злато
        else if(levelTime<=level.parTime*1.5f) trophiesEarned|=8;  // сребро
        prefs.saveLevelResult(levelIndex,trophiesEarned,levelTime);
        if(levelIndex==Level.LEVEL_COUNT-1) gameWon=true;
        spawnParticles(px,py+1.5f,pz,70,1,0.85f,0.2f,8,7);
    }
    public static float dist(float x1,float z1,float x2,float z2){
        float dx=x2-x1,dz=z2-z1; return (float)Math.sqrt(dx*dx+dz*dz);
    }
    public static float wrapAngle(float a){
        while(a>Math.PI)a-=2*Math.PI; while(a<-Math.PI)a+=2*Math.PI; return a;
    }
    public void save(){ /* прогресът се пази при завършване на ниво */ }
}
