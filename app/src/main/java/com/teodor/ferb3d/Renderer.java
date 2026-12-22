package com.teodor.ferb3d;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** OpenGL ES 2.0 рендер. Статичното ниво = 1 VBO, 1 draw call. Без алокации на кадър. */
public class Renderer implements GLSurfaceView.Renderer {
    private final Game game; private final Prefs prefs;
    private int prog,pointProg;
    private int aPos,aNrm,aCol,uMVP,uModel,uColor,uUseColor,uAlpha,uFogC,uLightDir;
    private int pPos,pCol,uPMVP,uPSize;
    private int staticVbo,staticCount,loadedLevelVersion=-1;
    private final int[] primVbo=new int[4]; private final int[] primCount=new int[4];
    private final float[] proj=new float[16],view=new float[16],vp=new float[16],
        model=new float[16],tmp=new float[16],tmp2=new float[16];
    private FloatBuffer pointBuf;
    private int width,height;
    private long lastFrame=0;
    public float camX,camY,camZ;
    private float sYaw=Float.NaN,sPitch,sDist,sTx,sTy,sTz;
    private long lastCamNs=0;

    private static final String VS=
        "attribute vec3 aPos;attribute vec3 aNrm;attribute vec3 aCol;"+
        "uniform mat4 uMVP;uniform mat4 uModel;uniform vec3 uColor;uniform float uUseColor;"+
        "varying vec3 vCol;varying vec3 vNrm;varying float vDepth;"+
        "void main(){vec4 wp=uModel*vec4(aPos,1.0);vec4 clip=uMVP*vec4(aPos,1.0);"+
        "gl_Position=clip;vDepth=clip.w;"+
        "vNrm=normalize(mat3(uModel[0].xyz,uModel[1].xyz,uModel[2].xyz)*aNrm);"+
        "vCol=mix(aCol,uColor,uUseColor);}";
    private static final String FS=
        "precision mediump float;varying vec3 vCol;varying vec3 vNrm;varying float vDepth;"+
        "uniform vec3 uLightDir;uniform vec3 uFogC;uniform float uAlpha;"+
        "void main(){vec3 n=normalize(vNrm);float d=max(dot(n,normalize(uLightDir)),0.0);"+
        "float hemi=0.5+0.5*n.y;vec3 c=vCol*(0.46+0.36*hemi+0.62*d);"+
        "c+=vCol*vec3(0.06,0.02,0.12)*(1.0-hemi);"+
        "float lum=dot(c,vec3(0.299,0.587,0.114));c=mix(vec3(lum),c,1.22);"+
        "float f=1.0-exp(-vDepth*0.008);c=mix(c,uFogC,clamp(f,0.0,0.8));"+
        "gl_FragColor=vec4(c,uAlpha);}";
    private static final String PVS=
        "attribute vec3 aPos;attribute vec4 aCol;uniform mat4 uMVP;uniform float uSize;"+
        "varying vec4 vCol;void main(){gl_Position=uMVP*vec4(aPos,1.0);"+
        "gl_PointSize=uSize/max(1.0,gl_Position.w);vCol=aCol;}";
    private static final String PFS=
        "precision mediump float;varying vec4 vCol;"+
        "void main(){vec2 d=gl_PointCoord-vec2(0.5);if(dot(d,d)>0.25)discard;gl_FragColor=vCol;}";

    public Renderer(Game g,Prefs p){ game=g;prefs=p; }

    private int shader(int type,String src){
        int s=GLES20.glCreateShader(type);
        GLES20.glShaderSource(s,src); GLES20.glCompileShader(s);
        return s;
    }
    private int program(String vs,String fs){
        int p=GLES20.glCreateProgram();
        GLES20.glAttachShader(p,shader(GLES20.GL_VERTEX_SHADER,vs));
        GLES20.glAttachShader(p,shader(GLES20.GL_FRAGMENT_SHADER,fs));
        GLES20.glLinkProgram(p); return p;
    }
    private int makeVbo(float[] data,int count){
        FloatBuffer fb=ByteBuffer.allocateDirect(count*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(data,0,count); fb.position(0);
        int[] id=new int[1]; GLES20.glGenBuffers(1,id,0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,id[0]);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER,count*4,fb,GLES20.GL_STATIC_DRAW);
        return id[0];
    }
    public void onSurfaceCreated(GL10 gl,EGLConfig cfg){
        GLES20.glClearColor(0.13f,0.08f,0.24f,1);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_CULL_FACE); // примитивите са двустранни
        prog=program(VS,FS);
        aPos=GLES20.glGetAttribLocation(prog,"aPos");
        aNrm=GLES20.glGetAttribLocation(prog,"aNrm");
        aCol=GLES20.glGetAttribLocation(prog,"aCol");
        uMVP=GLES20.glGetUniformLocation(prog,"uMVP");
        uModel=GLES20.glGetUniformLocation(prog,"uModel");
        uColor=GLES20.glGetUniformLocation(prog,"uColor");
        uUseColor=GLES20.glGetUniformLocation(prog,"uUseColor");
        uAlpha=GLES20.glGetUniformLocation(prog,"uAlpha");
        uFogC=GLES20.glGetUniformLocation(prog,"uFogC");
        uLightDir=GLES20.glGetUniformLocation(prog,"uLightDir");
        pointProg=program(PVS,PFS);
        pPos=GLES20.glGetAttribLocation(pointProg,"aPos");
        pCol=GLES20.glGetAttribLocation(pointProg,"aCol");
        uPMVP=GLES20.glGetUniformLocation(pointProg,"uMVP");
        uPSize=GLES20.glGetUniformLocation(pointProg,"uSize");
        pointBuf=ByteBuffer.allocateDirect(game.particles.length*7*4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
        // статично ниво
        staticCount=game.level.geo.n/9;
        staticVbo=makeVbo(game.level.geo.v,game.level.geo.n);
        loadedLevelVersion=game.levelVersion;
        // примитиви: 0 кутия,1 цилиндър,2 сфера,3 конус (единични, центрирани)
        Level.Geo g0=new Level.Geo(); g0.box(0,0,0,1,1,1,Level.WHITE);
        Level.Geo g1=new Level.Geo(); g1.cyl(0,0,0,0.5f,1,Level.WHITE,false,12);
        Level.Geo g2=new Level.Geo(); g2.sphere(0,0,0,0.5f,Level.WHITE,12);
        Level.Geo g3=new Level.Geo(); g3.cone(0,0,0,0.5f,1,Level.WHITE,12);
        Level.Geo[] gs={g0,g1,g2,g3};
        for(int i=0;i<4;i++){ primCount[i]=gs[i].n/9; primVbo[i]=makeVbo(gs[i].v,gs[i].n); }
    }
    public void onSurfaceChanged(GL10 gl,int w,int h){
        width=w;height=h; GLES20.glViewport(0,0,w,h);
    }

    private int lastVbo=-1;
    private void bindMesh(int vbo){
        if(vbo==lastVbo) return; lastVbo=vbo;
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,vbo);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aNrm);
        GLES20.glEnableVertexAttribArray(aCol);
        GLES20.glVertexAttribPointer(aPos,3,GLES20.GL_FLOAT,false,36,0);
        GLES20.glVertexAttribPointer(aNrm,3,GLES20.GL_FLOAT,false,36,12);
        GLES20.glVertexAttribPointer(aCol,3,GLES20.GL_FLOAT,false,36,24);
    }
    /** част: примитив с позиция, завъртания (градуси) и мащаб */
    private void part(int prim,float x,float y,float z,float ry,float rx,float rz,
                      float sx,float sy,float sz,float[] col,float alpha){
        Matrix.setIdentityM(model,0);
        Matrix.translateM(model,0,x,y,z);
        if(ry!=0)Matrix.rotateM(model,0,ry,0,1,0);
        if(rx!=0)Matrix.rotateM(model,0,rx,1,0,0);
        if(rz!=0)Matrix.rotateM(model,0,rz,0,0,1);
        Matrix.scaleM(model,0,sx,sy,sz);
        Matrix.multiplyMM(tmp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(uMVP,1,false,tmp,0);
        GLES20.glUniformMatrix4fv(uModel,1,false,model,0);
        GLES20.glUniform3f(uColor,col[0],col[1],col[2]);
        GLES20.glUniform1f(uUseColor,1);
        GLES20.glUniform1f(uAlpha,alpha);
        bindMesh(primVbo[prim]);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,primCount[prim]);
    }
    private void part(int prim,float x,float y,float z,float ry,float sx,float sy,float sz,float[] col){
        part(prim,x,y,z,ry,0,0,sx,sy,sz,col,1);
    }
    private void part(int prim,float x,float y,float z,float ry,float rx,float rz,
                      float sx,float sy,float sz,float[] col){
        part(prim,x,y,z,ry,rx,rz,sx,sy,sz,col,1);
    }
    /** част в локални координати на герой (база x,y,z + yaw) */
    private float bx,by,bz,byaw,bscale;
    private void local(int prim,float lx,float ly,float lz,float ry,float rx,float rz,
                       float sx,float sy,float sz,float[] col){
        float s=(float)Math.sin(byaw),c=(float)Math.cos(byaw);
        float wx=bx+(lx*c+lz*s)*bscale, wz=bz+(-lx*s+lz*c)*bscale;
        part(prim,wx,by+ly*bscale,wz,(float)Math.toDegrees(byaw)+ry,rx,rz,
             sx*bscale,sy*bscale,sz*bscale,col,1);
    }

    public void onDrawFrame(GL10 gl){
        // FPS лимит
        int cap=prefs.fpsCap();
        long now=System.nanoTime();
        if(cap<60&&lastFrame>0){
            long target=1000000000L/cap,elapsed=now-lastFrame;
            if(elapsed<target){
                try{Thread.sleep((target-elapsed)/1000000);}catch(Exception ignored){}
                now=System.nanoTime();
            }
        }
        lastFrame=now;
        Game g=game;
        if(g.levelVersion!=loadedLevelVersion){
            if(staticVbo!=0){ int[] del={staticVbo}; GLES20.glDeleteBuffers(1,del,0); }
            staticCount=g.level.geo.n/9;
            staticVbo=makeVbo(g.level.geo.v,g.level.geo.n);
            loadedLevelVersion=g.levelVersion; lastVbo=-1;
            sYaw=Float.NaN;
        }
        float aspect=height>0?(float)width/height:1.6f;
        Matrix.perspectiveM(proj,0,62,aspect,0.25f,110);
        // --- гладка камера: изгладени ъгли/цел, колизия ПОСЛЕ ---
        float cdt=lastCamNs==0?0.016f:Math.min(0.05f,(now-lastCamNs)/1e9f);
        lastCamNs=now;
        if(Float.isNaN(sYaw)){ sYaw=g.camYaw;sPitch=g.camPitch;sDist=g.camDist;
            sTx=g.px;sTy=g.py+1.9f;sTz=g.pz; }
        float ka=1-(float)Math.exp(-18*cdt);          // ъгли: бърза, но без трептене
        float kt=1-(float)Math.exp(-14*cdt);          // цел: следва плавно
        if(prefs.camMode()==1){
            // ОРИГИНАЛНА камера: авто следва зад героя, фиксирана височина,
            // лек поглед надолу; при завиване героят се вижда в профил.
            float targetYaw=g.yaw;
            sYaw+=Game.wrapAngle(targetYaw-sYaw)*(1-(float)Math.exp(-3.2f*cdt));
            g.camYaw=sYaw;
            sPitch+=(0.62f-sPitch)*ka;
        }else{
            sYaw+=Game.wrapAngle(g.camYaw-sYaw)*ka;
            sPitch+=(g.camPitch-sPitch)*ka;
        }
        sDist+=(g.camDist-sDist)*ka;
        sTx+=(g.px-sTx)*kt; sTy+=(g.py+1.9f-sTy)*kt; sTz+=(g.pz-sTz)*kt;
        // ако играчът се телепортира/възроди далеч, камерата скача с него
        if(Game.dist(sTx,sTz,g.px,g.pz)>9){ sTx=g.px;sTy=g.py+1.9f;sTz=g.pz; }
        float fx=(float)Math.sin(sYaw),fz=(float)Math.cos(sYaw);
        float tx=sTx,ty=sTy,tz=sTz;
        float dist=sDist;
        float cx=tx-fx*dist*(float)Math.cos(sPitch);
        float cz=tz-fz*dist*(float)Math.cos(sPitch);
        float cy=ty+dist*(float)Math.sin(sPitch);
        cy=Math.max(0.55f,Math.min(6.15f,cy));
        // колизия: лъч от главата на играча до желаната камера срещу всички
        // AABB колидери (+ затворени врати), разширени с радиус на камерата.
        // Камерата спира ПРЕДИ стената -> лилавите стени не закриват играча.
        float tHit=segmentHit(tx,ty,tz,cx,cy,cz,0.38f);
        if(tHit<1f){
            float segLen=(float)Math.sqrt((cx-tx)*(cx-tx)+(cy-ty)*(cy-ty)+(cz-tz)*(cz-tz));
            float t=Math.max(Math.min(0.95f,1.15f/Math.max(0.5f,segLen)),tHit-0.04f);
            cx=tx+(cx-tx)*t; cy=ty+(cy-ty)*t; cz=tz+(cz-tz)*t;
        }
        // последна проверка: ако все пак е вътре в стена, приближи до играча
        int guard=0;
        while(pointInWall(cx,cy,cz)&&guard++<24){
            cx=tx+(cx-tx)*0.82f; cy=ty+(cy-ty)*0.82f; cz=tz+(cz-tz)*0.82f;
        }
        cy=Math.max(0.45f,cy);
        if(g.shakeT>0&&prefs.screenShake()){ // малко разтърсване при експлозия
            float amp=0.16f*Math.min(1,g.shakeT*2.4f);
            cx+=(float)Math.sin(now*0.00000009)*amp;
            cy+=(float)Math.cos(now*0.00000011)*amp*0.7f;
        }
        camX=cx;camY=cy;camZ=cz;
        Matrix.setLookAtM(view,0,cx,cy,cz,tx,ty,tz,0,1,0);
        Matrix.multiplyMM(vp,0,proj,0,view,0);

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(prog);
        GLES20.glUniform3f(uLightDir,0.45f,0.85f,0.35f);
        GLES20.glUniform3f(uFogC,0.16f,0.10f,0.30f);
        // статично ниво
        Matrix.setIdentityM(model,0);
        GLES20.glUniformMatrix4fv(uMVP,1,false,vp,0);
        GLES20.glUniformMatrix4fv(uModel,1,false,model,0);
        GLES20.glUniform1f(uUseColor,0);
        GLES20.glUniform1f(uAlpha,1);
        bindMesh(staticVbo);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,staticCount);

        drawDynamicProps(g); drawPickups(g);
        for(Game.Enemy e:g.enemies) if(e.alive&&Game.dist(g.px,g.pz,e.x,e.z)<48) drawRobot(g,e);
        if(g.level.hero==0) drawFerb(g); else drawPerryPlayer(g);
        if(prefs.holiday()) drawSnow(g);
        // снаряди
        for(Game.Proj p:g.projs) if(p.alive)
            part(2,p.x,p.y,p.z,0,0.34f,0.34f,0.34f,Level.ORANGE);
        drawParticles(g);
    }
    private boolean pointInWall(float x,float y,float z){
        for(float[] c:game.level.colliders)
            if(x>c[0]-0.2f&&x<c[3]+0.2f&&y>c[1]-0.1f&&y<c[4]+0.1f&&z>c[2]-0.2f&&z<c[5]+0.2f) return true;
        return false;
    }
    /** Най-ранното t в [0,1], при което отсечката a->b влиза в някой колидер
     *  (разширен с r). 1 = свободно. Slab метод, без алокации. */
    private float segmentHit(float ax,float ay,float az,float bx,float by,float bz,float r){
        float dx=bx-ax,dy=by-ay,dz=bz-az,best=1f;
        for(float[] c:game.level.colliders){
            // тавани/високи греди над 5.6 не блокират камерата (иначе трепти)
            if(c[1]>5.6f) continue;
            float t=slab(ax,ay,az,dx,dy,dz,c[0]-r,c[1]-r*0.5f,c[2]-r,c[3]+r,c[4]+r,c[5]+r);
            if(t<best)best=t;
        }
        return best;
    }
    private static float slab(float ax,float ay,float az,float dx,float dy,float dz,
                              float mnx,float mny,float mnz,float mxx,float mxy,float mxz){
        float tmin=0f,tmax=1f;
        if(Math.abs(dx)<1e-6f){ if(ax<mnx||ax>mxx) return 1f; }
        else{ float inv=1f/dx,t1=(mnx-ax)*inv,t2=(mxx-ax)*inv;
            if(t1>t2){float tmp=t1;t1=t2;t2=tmp;}
            tmin=Math.max(tmin,t1); tmax=Math.min(tmax,t2); if(tmin>tmax) return 1f; }
        if(Math.abs(dy)<1e-6f){ if(ay<mny||ay>mxy) return 1f; }
        else{ float inv=1f/dy,t1=(mny-ay)*inv,t2=(mxy-ay)*inv;
            if(t1>t2){float tmp=t1;t1=t2;t2=tmp;}
            tmin=Math.max(tmin,t1); tmax=Math.min(tmax,t2); if(tmin>tmax) return 1f; }
        if(Math.abs(dz)<1e-6f){ if(az<mnz||az>mxz) return 1f; }
        else{ float inv=1f/dz,t1=(mnz-az)*inv,t2=(mxz-az)*inv;
            if(t1>t2){float tmp=t1;t1=t2;t2=tmp;}
            tmin=Math.max(tmin,t1); tmax=Math.min(tmax,t2); if(tmin>tmax) return 1f; }
        return tmin;
    }

    private void drawDynamicProps(Game g){
        // конвейерни ленти: движещи се ивици
        for(float[] cv:g.level.conveyors){
            if(Game.dist(g.px,g.pz,cv[0],cv[1])>46) continue;
            float off=(g.time*cv[6]*cv[5])%1.2f;
            for(float z=cv[1]-cv[3]+0.6f;z<cv[1]+cv[3];z+=1.2f){
                float zz=z+off;
                if(zz>cv[1]+cv[3]) zz-=cv[3]*2;
                part(0,cv[0],0.35f,zz,0,cv[2]*2-0.4f,0.06f,0.34f,Level.YELLOW);
            }
        }
        // вятърни шахти: въртящ се вентилатор + стълб въздух
        for(float[] v:g.level.vents){
            for(int i=0;i<4;i++){
                double a=g.time*14+i*Math.PI/2;
                part(0,v[0]+(float)Math.cos(a)*0.55f,0.9f,v[1]+(float)Math.sin(a)*0.55f,
                     (float)Math.toDegrees(a),0.85f,0.06f,0.3f,Level.GREY);
            }
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            part(1,v[0],2.6f,v[1],0,0,0,2.6f,3.6f,2.6f,Level.ICE,0.16f);
            GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
        }
        // замразяващи лъчи
        for(float[] r:g.level.freezeRays){
            if(Game.dist(g.px,g.pz,r[0],r[1])>46) continue;
            boolean active=g.rayActive(r);
            float cyc=(g.time+r[3])%4.2f;
            if(active){
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
                GLES20.glDepthMask(false);
                float len=g.level.width-2;
                part(1,r[0]+r[2]*len/2,1.9f,r[1],0,0,90,0.55f,len,0.55f,Level.ICE,0.55f);
                part(1,r[0]+r[2]*len/2,1.9f,r[1],0,0,90,0.22f,len,0.22f,Level.WHITE,0.8f);
                GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
            }else if(cyc>3.7f){ // предупреждение
                part(2,r[0],3.6f,r[1],0,0.8f,0.8f,0.8f,Level.RED);
            }
        }
        // портали: розово-тюркоазен вихър, зелени телепорт площадки
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        for(float[] p:g.level.portals){
            part(1,p[0],2.0f,p[1],0,90,0,3.1f,0.14f,3.1f,Level.CYAN,0.42f+0.16f*(float)Math.sin(g.time*4));
            part(1,p[0],2.0f,p[1]-0.1f,0,90,0,2.2f,0.12f,2.2f,Level.PINK,0.45f+0.18f*(float)Math.cos(g.time*5));
            part(1,p[0],2.0f,p[1]-0.18f,0,90,0,1.25f,0.1f,1.25f,Level.TEAL,0.6f);
            part(1,p[0],0.09f,p[1],0,0,0,3.0f,0.16f,3.0f,Level.PLANT,0.75f); // зелена площадка
        }
        // контролни портали: зелени площадки, активният пулсира
        for(float[] c:g.level.checkpoints){
            boolean active=g.checkpointX==c[0]&&g.checkpointZ==c[1];
            float pulse=active?0.65f+0.3f*(float)Math.sin(g.time*6):0.4f;
            part(1,c[0],0.09f,c[1],0,0,0,2.7f,0.16f,2.7f,Level.PLANT,pulse);
            if(active&&g.checkpointFxT>0)
                part(1,c[0],0.5f+(1.4f-g.checkpointFxT)*1.6f,c[1],0,0,0,2.9f,0.12f,2.9f,Level.CYAN,0.5f*g.checkpointFxT);
        }
        // червен кръгъл изходен портал
        if(!(g.level.isFinal&&g.level.hero==0)){
            part(1,g.level.exitX,2.0f,g.level.exitZ,0,90,0,3.3f,0.16f,3.3f,Level.RED,0.55f+0.2f*(float)Math.sin(g.time*4));
            part(1,g.level.exitX,2.0f,g.level.exitZ-0.12f,0,90,0,2.3f,0.12f,2.3f,Level.PINK,0.5f);
            part(1,g.level.exitX,0.09f,g.level.exitZ,0,0,0,3.0f,0.16f,3.0f,Level.PLANT,0.7f);
        }
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
        for(float[] p:g.level.portals){
            for(int i=0;i<14;i++){ // спирален вихър
                double a=2*Math.PI*i/14+g.time*3.4f;
                float rr=0.35f+1.15f*((i*37%14)/14f);
                part(0,p[0]+(float)Math.cos(a)*rr,2.0f+(float)Math.sin(a)*rr,p[1]-0.22f,
                     (float)Math.toDegrees(a),0.26f,0.26f,0.2f,i%2==0?Level.PINK:Level.CYAN);
            }
        }
        // кубове за бутане
        for(Game.Cube c:g.cubes){
            part(0,c.x,c.y+0.6f,c.z,0,1.2f,1.2f,1.2f,Level.GREY);
            part(0,c.x,c.y+0.6f,c.z,0,1.26f,0.3f,1.26f,Level.PURPLE);
            part(2,c.x,c.y+0.6f,c.z+0.63f,0,0.5f,0.5f,0.14f,Level.CYAN);
        }
        // врата на куба
        if(!g.cubeDoorOpen()){
            for(float[] sw:g.level.switchPos) if(sw[2]==3){
                float dz=sw[1]+3.4f;
                part(0,0,2.15f,dz,0,3.2f,4.3f,0.5f,Level.PURPLE_D);
                part(0,0,3.4f,dz,0,3.26f,0.5f,0.52f,Level.YELLOW);
                part(2,0,4.0f,dz,0,0.35f,0.35f,0.35f,Level.RED);
            }
        }
        // счупваеми кутии с лицето на Дуфеншмирц
        for(Game.Crate c:g.crates) if(!c.broken&&Game.dist(g.px,g.pz,c.x,c.z)<46){
            part(0,c.x,0.6f,c.z,0,1.2f,1.2f,1.2f,Level.BROWN);
            part(0,c.x,0.6f,c.z,0,1.24f,0.22f,1.24f,Level.YELLOW);
            boolean perryFace=((int)(Math.abs(c.x*7+c.z*13))%3==0);
            if(perryFace){ // кутия с лицето на Пери
                part(2,c.x,0.72f,c.z+0.62f,0,0.62f,0.58f,0.1f,Level.TEAL);
                part(0,c.x,0.5f,c.z+0.66f,0,0.5f,0.18f,0.08f,Level.ORANGE);
                part(0,c.x,1.06f,c.z+0.62f,0,0.72f,0.12f,0.1f,Level.BROWN);
                part(0,c.x,1.2f,c.z+0.62f,0,0.46f,0.2f,0.1f,Level.BROWN);
            }else{
                part(2,c.x,0.78f,c.z+0.62f,0,0.55f,0.62f,0.1f,Level.SKIN);
                part(3,c.x,0.42f,c.z+0.64f,0,180,0,0.34f,0.5f,0.1f,Level.SKIN);
            }
            part(2,c.x-0.14f,0.88f,c.z+0.68f,0,0.1f,0.12f,0.06f,Level.BLACK);
            part(2,c.x+0.14f,0.88f,c.z+0.68f,0,0.1f,0.12f,0.06f,Level.BLACK);
        }
        // ключове за моста / производствени линии
        for(float[] sw:g.level.switchPos){
            if(sw[2]>=3) continue;
            int id=(int)sw[2];
            boolean on=g.switchDone(id);
            if(g.level.hero==0){
                part(1,sw[0],1.35f,sw[1],0,0,on?40:-40,0.14f,1.0f,0.14f,Level.GREY);
                part(2,sw[0]+(on?0.32f:-0.32f),1.78f,sw[1],0,0.36f,0.36f,0.36f,on?Level.PLANT:Level.RED);
            }else{
                part(0,sw[0],1.5f,sw[1],0,2.4f,3.0f,1.6f,Level.GREY_D);
                part(0,sw[0],2.1f,sw[1],0,1.9f,1.3f,1.7f,on?Level.GREY:on?Level.GREY:Level.CYAN);
                part(2,sw[0],3.35f,sw[1],0,0.5f,0.5f,0.5f,on?Level.RED:Level.PLANT);
                if(!on) drawGear(sw[0],1.1f,sw[1]+0.95f,0.6f,g.gearAngle*2,Level.ORANGE);
            }
        }
        // мост към клетката
        if(g.bridgeOn){
            float z1=g.level.exitZ-9.0f,z2=g.level.exitZ+1.2f;
            float built=z1+(z2-z1)*Math.max(0.08f,g.bridgeT); // мостът се строи сегмент по сегмент
            part(0,0,0.62f,(z1+built)/2,0,3.4f,0.36f,built-z1,Level.GREY);
            part(0,0,0.83f,(z1+built)/2,0,3.4f,0.06f,built-z1,Level.GREEN_F);
            if(g.bridgeT<1) part(2,0,1.0f,built,0,0.7f,0.7f,0.7f,Level.CYAN);
            for(float z=z1;z<built;z+=1.4f){
                part(0,-1.6f,1.25f,z,0,0.16f,0.9f,0.16f,Level.YELLOW);
                part(0,1.6f,1.25f,z,0,0.16f,0.9f,0.16f,Level.YELLOW);
            }
        }
        // финали
        if(g.level.isFinal&&g.level.hero==0) drawPhineas(0,0.8f,g.level.exitZ);
        if(g.level.isFinal&&g.level.hero==1) drawDoof(0,0,g.level.exitZ,g.doofFrozen,g.time);
        // въртящи се зъбни колела по стените за атмосфера
        drawGear(-g.level.width/2+0.7f,4.6f,g.pz+10,1.15f,g.gearAngle,Level.GREY);
        drawGear(g.level.width/2-0.7f,4.6f,g.pz+16,1.15f,-g.gearAngle,Level.ORANGE);
    }
    private void drawGear(float x,float y,float z,float r,float ang,float[] col){
        part(1,x,y,z,0,90,0,r*2,0.35f,r*2,col);
        for(int i=0;i<8;i++){
            double a=ang+2*Math.PI*i/8;
            part(0,x+(float)Math.cos(a)*r,y+(float)Math.sin(a)*r,z,
                 (float)Math.toDegrees(a),0.42f,0.42f,0.36f,col);
        }
        part(1,x,y,z,0,90,0,0.7f,0.45f,0.7f,Level.GREY_D);
    }

    private void drawPickups(Game g){
        for(Game.Pickup p:g.pickups){
            if(p.taken||Game.dist(g.px,g.pz,p.x,p.z)>44) continue;
            float bob=p.y+0.13f*(float)Math.sin(g.time*3+p.ox*2+p.oz);
            if(p.type>=10){ // светеща аура на power-up
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
                GLES20.glDepthMask(false);
                float[] glow=p.type==10?Level.RED:p.type==11?Level.YELLOW:p.type==12?Level.RED:Level.PINK;
                part(2,p.x,bob,p.z,0,0,0,1.5f,1.5f,1.5f,glow,0.20f+0.12f*(float)Math.sin(g.time*6+p.ox));
                GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
            }
            switch(p.type){
                case 0:
                    if(g.level.hero==0) drawGear(p.x,bob,p.z,0.34f,g.time*2.4f,Level.YELLOW);
                    else { // значка O.W.C.A.
                        part(1,p.x,bob,p.z,0,90,0,0.62f,0.12f,0.62f,Level.ORANGE);
                        part(1,p.x,bob,p.z-0.08f,0,90,0,0.4f,0.1f,0.4f,Level.YELLOW);
                        part(2,p.x,bob,p.z-0.15f,0,0.2f,0.2f,0.1f,Level.CYAN_D);
                    }
                    break;
                case 3:
                    part(2,p.x-0.17f,bob+0.14f,p.z,0,0.42f,0.42f,0.42f,Level.RED);
                    part(2,p.x+0.17f,bob+0.14f,p.z,0,0.42f,0.42f,0.42f,Level.RED);
                    part(3,p.x,bob-0.18f,p.z,0,180,0,0.62f,0.62f,0.5f,Level.RED);
                    break;
                case 10: // магнит
                    part(0,p.x-0.22f,bob,p.z,0,0.24f,0.75f,0.24f,Level.RED);
                    part(0,p.x+0.22f,bob,p.z,0,0.24f,0.75f,0.24f,Level.RED);
                    part(0,p.x,bob+0.36f,p.z,0,0.68f,0.26f,0.24f,Level.RED);
                    part(0,p.x-0.22f,bob-0.42f,p.z,0,0.26f,0.22f,0.26f,Level.WHITE);
                    part(0,p.x+0.22f,bob-0.42f,p.z,0,0.26f,0.22f,0.26f,Level.WHITE);
                    break;
                case 11: // светкавица
                    part(3,p.x,bob+0.3f,p.z,0,180,18,0.55f,0.85f,0.22f,Level.YELLOW);
                    part(3,p.x+0.1f,bob-0.32f,p.z,0,180,18,0.45f,0.75f,0.22f,Level.ORANGE);
                    break;
                case 12: // знак СТОП
                    part(1,p.x,bob,p.z,0,90,0,0.95f,0.14f,0.95f,Level.RED);
                    part(1,p.x,bob,p.z-0.09f,0,90,0,0.72f,0.08f,0.72f,Level.WHITE);
                    part(0,p.x,bob,p.z-0.15f,0,0.55f,0.2f,0.06f,Level.RED);
                    break;
                case 13: // скрито CD
                    part(1,p.x,bob,p.z,(float)Math.toDegrees(g.time*2),90,0,0.85f,0.08f,0.85f,Level.GREY);
                    part(1,p.x,bob,p.z-0.06f,0,90,0,0.3f,0.06f,0.3f,Level.PINK);
                    break;
            }
        }
    }
    private void blobShadow(float x,float y,float z,float r){
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        part(1,x,y+0.04f,z,0,0,0,r*2,0.05f,r*2,Level.BLACK,0.35f);
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
    }
    private void drawFerb(Game g){
        blobShadow(g.px,Math.min(g.py,0.02f),g.pz,0.55f);
        bx=g.px;by=g.py;bz=g.pz;byaw=g.yaw;bscale=0.72f;
        float t=g.animT;
        float legSwing=0,armSwing=0,bodyTilt=0,armOut=0,legBend=0;
        boolean moving=g.speedXZ>0.2f;
        if(g.dead){ bodyTilt=-82; }
        else if(g.levelComplete){ armOut=150; bodyTilt=0; by=g.py+Math.abs((float)Math.sin(t*6))*0.35f; }
        else if((!g.grounded&&g.jumps>=2)){ bodyTilt=38; armOut=72; legSwing=12; }
        else if(!g.grounded){ legBend=g.vy>0?38:-14; armOut=48; bodyTilt=8; }
        else if(moving){
            float f=g.speedXZ>5.6f?13:g.speedXZ>3.4f?10.5f:7.5f;
            legSwing=(float)Math.sin(t*f)*(g.speedXZ>5.6f?52:40);
            armSwing=-legSwing*0.8f; bodyTilt=g.speedXZ>5.6f?13:6;
        }
        float attackSwing=0;
        if(g.attackT>0) attackSwing=-150*(1-g.attackT/0.32f)+40;
        if(g.invincT>0) armOut=90;
        if(g.hurtT>0) bodyTilt-=16;
        float squash=g.landT>0?0.88f:1f;
        bscale*=squash;
        float[] skin=Level.SKIN,shirt=Level.CREAM,pants=Level.PURPLE,hair=Level.HAIR;
        if(g.invuln>0&&((int)(t*14)%2==0)) skin=Level.WHITE;
        // крака (лилав панталон) + обувки
        local(0,-0.17f,0.52f,0,0,legSwing+legBend,0,0.26f,0.95f,0.3f,pants);
        local(0,0.17f,0.52f,0,0,-legSwing-legBend*0.6f,0,0.26f,0.95f,0.3f,pants);
        float s1=(float)Math.sin(Math.toRadians(legSwing+legBend));
        float s2=(float)Math.sin(Math.toRadians(-legSwing-legBend*0.6f));
        local(0,-0.17f,0.09f,0.10f+s1*0.42f,0,0,0,0.28f,0.17f,0.48f,Level.BLACK);
        local(0,0.17f,0.09f,0.10f+s2*0.42f,0,0,0,0.28f,0.17f,0.48f,Level.BLACK);
        // тяло (светла риза)
        local(0,0,1.26f,0,0,bodyTilt,0,0.52f,0.62f,0.36f,shirt);
        // раница с крила при летене
        local(0,0,1.38f,-0.33f,0,bodyTilt,0,0.5f,0.62f,0.24f,Level.CYAN_D);
        if((!g.grounded&&g.jumps>=2)){
            float flap=(float)Math.sin(t*26)*34;
            local(0,-0.62f,1.62f,-0.36f,0,0,38+flap,0.95f,0.08f,0.42f,Level.CYAN);
            local(0,0.62f,1.62f,-0.36f,0,0,-38-flap,0.95f,0.08f,0.42f,Level.CYAN);
        }
        // ръце
        float rArmX=g.attackT>0?attackSwing:armSwing;
        local(0,-0.44f,1.36f,0,0,-armSwing,armOut,0.2f,0.82f,0.24f,shirt);
        local(0,0.44f,1.36f,0,0,rArmX,-armOut,0.2f,0.82f,0.24f,shirt);
        local(2,-0.44f-armOut*0.006f,0.95f,(float)Math.sin(Math.toRadians(-armSwing))*0.4f,0,0,0,0.26f,0.26f,0.26f,skin);
        // дясна ръка + бутало (plunger) като на снимката
        float handY=0.95f,handZ=(float)Math.sin(Math.toRadians(rArmX))*0.42f;
        if(g.attackT>0){ handY=1.35f; handZ=0.62f; }
        local(2,0.44f+armOut*0.006f,handY,handZ,0,0,0,0.26f,0.26f,0.26f,skin);
        local(1,0.47f+armOut*0.006f,handY+0.2f,handZ+0.18f,0,58,0,0.13f,0.95f,0.13f,prefs.holiday()?Level.WHITE:Level.BROWN);
        local(3,0.47f+armOut*0.006f,handY+0.5f,handZ+0.48f,0,125,0,0.68f,0.62f,0.68f,Level.RED);
        local(1,0.47f+armOut*0.006f,handY+0.62f,handZ+0.6f,0,58,0,0.5f,0.14f,0.5f,Level.ORANGE);
        // глава: дълга правоъгълна
        local(0,0,2.42f,0.02f,0,bodyTilt*0.5f,0,0.44f,1.42f,0.48f,skin);
        // нос
        local(0,0,2.18f,0.42f,0,18,0,0.17f,0.46f,0.38f,skin);
        // очи (големи)
        local(2,-0.13f,2.78f,0.26f,0,0,0,0.2f,0.3f,0.14f,Level.WHITE);
        local(2,0.13f,2.78f,0.26f,0,0,0,0.2f,0.3f,0.14f,Level.WHITE);
        local(2,-0.13f,2.78f,0.33f,0,0,0,0.08f,0.12f,0.06f,Level.BLACK);
        local(2,0.13f,2.78f,0.33f,0,0,0,0.08f,0.12f,0.06f,Level.BLACK);
        // зелена коса: характерна форма отгоре
        local(0,0,3.2f,-0.03f,0,-6,0,0.5f,0.26f,0.54f,hair);
        local(0,0,3.34f,-0.16f,0,-22,0,0.46f,0.32f,0.4f,hair);
        local(0,-0.1f,3.44f,-0.3f,0,-40,8,0.34f,0.36f,0.3f,hair);
        local(0,0.12f,3.4f,-0.3f,0,-46,-6,0.3f,0.32f,0.28f,hair);
        local(0,0,3.02f,-0.28f,0,0,0,0.48f,0.5f,0.16f,hair);
        if(prefs.holiday()){ // еленови рога
            local(1,-0.3f,3.55f,-0.05f,0,0,38,0.09f,0.62f,0.09f,Level.BROWN);
            local(1,0.3f,3.55f,-0.05f,0,0,-38,0.09f,0.62f,0.09f,Level.BROWN);
            local(1,-0.48f,3.72f,-0.05f,0,0,72,0.07f,0.4f,0.07f,Level.BROWN);
            local(1,0.48f,3.72f,-0.05f,0,0,-72,0.07f,0.4f,0.07f,Level.BROWN);
        }
        if(g.invincT>0) aura(g,Level.YELLOW);
        if(g.magnetT>0) magnetRing(g);
        if(g.frozenT>0){
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            part(0,g.px,g.py+1.25f,g.pz,0,0,0,1.05f,2.6f,1.05f,Level.ICE,0.4f);
            GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
        }
    }
    private boolean stopFlash(Game g){ return g.stopT>0; }
    private void drawRobot(Game g,Game.Enemy e){
        blobShadow(e.x,0.02f,e.z,0.6f*e.scale);
        bx=e.x;by=e.y;bz=e.z;byaw=e.yaw;bscale=e.scale;
        float t=e.animT;
        float bob=Math.abs((float)Math.sin(t*7))*0.09f;
        by+=bob;
        float[] body=e.flash>0?Level.WHITE:g.stopT>0?Level.ICE:(e.type==3?Level.PURPLE_D:e.type==0?Level.TEAL:e.type==1?Level.GREY:Level.CYAN_D);
        float[] accent=e.type==3?Level.RED:Level.CYAN_D;
        // основа-колело
        local(1,0,0.34f,0,0,0,90,0.85f,0.5f,0.85f,Level.GREY_D);
        local(0,0,1.08f,0,0,0,0,0.92f,1.05f,0.68f,body);
        local(0,0,1.15f,0.36f,0,0,0,0.66f,0.62f,0.08f,accent);
        local(2,0,1.15f,0.42f,0,0,0,0.3f,0.3f,0.14f,e.aggro?Level.RED:Level.YELLOW);
        // глава купол
        local(2,0,1.92f,0,0,0,0,0.78f,0.72f,0.78f,body);
        local(2,-0.17f,1.98f,0.34f,0,0,0,0.17f,0.2f,0.12f,Level.RED);
        local(2,0.17f,1.98f,0.34f,0,0,0,0.17f,0.2f,0.12f,Level.RED);
        local(1,0,2.42f,0,0,0,0,0.07f,0.5f,0.07f,Level.GREY_D);
        local(2,0,2.72f,0,0,0,0,0.18f,0.18f,0.18f,(int)(t*3)%2==0?Level.RED:Level.YELLOW);
        // ръце
        float swing=(float)Math.sin(t*7)*30;
        local(0,-0.62f,1.18f,0,0,swing,14,0.26f,0.95f,0.3f,body);
        local(0,0.62f,1.18f,0,0,-swing,-14,0.26f,0.95f,0.3f,body);
        local(3,-0.72f,0.66f,(float)Math.sin(Math.toRadians(swing))*0.4f,0,180,0,0.42f,0.5f,0.42f,Level.GREY_D);
        local(3,0.72f,0.66f,(float)Math.sin(Math.toRadians(-swing))*0.4f,0,180,0,0.42f,0.5f,0.42f,Level.GREY_D);
        if(e.type==3){ // Хокей-инатор: каска + стик
            local(2,0,2.18f,0,0,0,0,0.85f,0.55f,0.85f,Level.RED);
            local(1,0.85f,0.8f,0.4f,0,32,-18,0.11f,1.9f,0.11f,Level.BROWN);
            local(0,1.05f,0.12f,0.85f,0,0,0,0.14f,0.14f,0.8f,Level.BROWN);
            local(3,-0.3f,2.5f,0,0,0,24,0.3f,0.6f,0.3f,Level.YELLOW);
            local(3,0.3f,2.5f,0,0,0,-24,0.3f,0.6f,0.3f,Level.YELLOW);
        }
        if(e.type==0){ // почистващ робот: моп
            local(1,-0.8f,0.7f,0.45f,0,24,14,0.09f,1.5f,0.09f,Level.BROWN);
            local(3,-0.95f,0.18f,0.72f,0,180,0,0.55f,0.45f,0.55f,Level.WHITE);
        }
        if(stopFlash(g)){
            local(2,0,2.95f,0,0,0,0,0.34f,0.34f,0.2f,Level.RED);
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            part(0,e.x,e.y+1.35f*e.scale,e.z,0,0,0,1.5f*e.scale,2.9f*e.scale,1.5f*e.scale,Level.ICE,0.30f);
            GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
        }
        // лента здраве
        float frac=Math.max(0,e.hp/e.maxHp);
        float hy=e.y+3.05f*e.scale;
        part(0,e.x,hy,e.z,(float)Math.toDegrees(g.camYaw),1.25f*e.scale,0.16f,0.06f,Level.BLACK);
        float off=(1-frac)*0.6f*e.scale;
        float s=(float)Math.cos(g.camYaw),c=(float)Math.sin(g.camYaw);
        part(0,e.x-off*s,hy,e.z+off*c,(float)Math.toDegrees(g.camYaw),
             1.2f*e.scale*frac,0.11f,0.07f,frac>0.35f?Level.PLANT:Level.RED);
    }

    private void drawPerryPlayer(Game g){
        blobShadow(g.px,Math.min(g.py,0.02f),g.pz,0.5f);
        bx=g.px;by=g.py;bz=g.pz;byaw=g.yaw;bscale=0.85f;
        float t=g.animT;
        float legSwing=0,armSwing=0,tilt=0;
        if(g.dead) tilt=-80;
        else if(g.gliding) tilt=52;
        else if(!g.grounded) tilt=14;
        else if(g.speedXZ>0.2f){
            float f=g.speedXZ>5.6f?13:10;
            legSwing=(float)Math.sin(t*f)*46; armSwing=-legSwing*0.8f; tilt=10;
        }
        float attackSwing=g.attackT>0?-150*(1-g.attackT/0.32f)+40:armSwing;
        float[] teal=g.invuln>0&&((int)(t*14)%2==0)?Level.WHITE:Level.TEAL;
        if(g.frozenT>0) teal=Level.ICE;
        // крака + ципести стъпала
        local(0,-0.16f,0.3f,0,0,legSwing,0,0.24f,0.55f,0.28f,teal);
        local(0,0.16f,0.3f,0,0,-legSwing,0,0.24f,0.55f,0.28f,teal);
        local(0,-0.16f,0.07f,0.16f,0,0,0,0.3f,0.13f,0.52f,Level.ORANGE);
        local(0,0.16f,0.07f,0.16f,0,0,0,0.3f,0.13f,0.52f,Level.ORANGE);
        // тяло (тюленово, изправено като Агент П)
        local(2,0,0.82f,0,0,tilt,0,0.72f,0.95f,0.62f,teal);
        local(2,0,0.78f,0.24f,0,tilt,0,0.5f,0.7f,0.3f,Level.CREAM);
        // опашка
        local(0,0,0.42f,-0.62f,0,32,0,0.52f,0.15f,0.7f,Level.BROWN);
        // ръце (близък бой без бутало)
        local(0,-0.46f,0.95f,0,0,-armSwing,g.gliding?65:12,0.2f,0.7f,0.24f,teal);
        local(0,0.46f,0.95f,0,0,attackSwing,g.gliding?-65:-12,0.2f,0.7f,0.24f,teal);
        // планер: сгънат като раница-джетпак на гърба, разпънат при плъзгане
        local(0,0,1.02f,-0.42f,0,tilt,0,0.52f,0.72f,0.26f,Level.GREY_D);
        local(1,-0.18f,1.05f,-0.58f,0,0,0,0.2f,0.62f,0.2f,Level.ORANGE);
        local(1,0.18f,1.05f,-0.58f,0,0,0,0.2f,0.62f,0.2f,Level.ORANGE);
        if(!g.gliding){
            local(0,-0.42f,1.28f,-0.45f,0,0,32,0.55f,0.07f,0.4f,Level.ORANGE);
            local(0,0.42f,1.28f,-0.45f,0,0,-32,0.55f,0.07f,0.4f,Level.ORANGE);
        }
        if(g.gliding){
            local(0,0,1.62f,-0.15f,0,18,0,2.5f,0.07f,0.85f,Level.ORANGE);
            local(0,0,1.68f,-0.15f,0,18,0,2.5f,0.05f,0.3f,Level.YELLOW);
        }
        // глава + клюн
        local(2,0,1.52f,0.06f,0,tilt*0.5f,0,0.62f,0.58f,0.66f,teal);
        local(0,0,1.4f,0.52f,0,0,0,0.5f,0.16f,0.48f,Level.ORANGE);
        local(2,-0.17f,1.64f,0.34f,0,0,0,0.15f,0.18f,0.1f,Level.BLACK);
        local(2,0.17f,1.64f,0.34f,0,0,0,0.15f,0.18f,0.1f,Level.BLACK);
        if(prefs.holiday()){
            local(0,0,1.86f,0.02f,0,0,0,0.66f,0.16f,0.66f,Level.RED);
            local(1,0,2.08f,0.02f,0,0,10,0.5f,0.42f,0.5f,Level.RED);
            local(2,0.22f,2.3f,0.02f,0,0,0,0.24f,0.24f,0.24f,Level.WHITE);
        }else{
            local(0,0,1.84f,0.02f,0,0,0,0.78f,0.13f,0.78f,Level.BROWN); // федора
            local(1,0,2.02f,0.02f,0,0,0,0.52f,0.34f,0.52f,Level.BROWN);
            local(1,0,1.9f,0.02f,0,0,0,0.55f,0.12f,0.55f,Level.BLACK);
        }
        if(g.invincT>0) aura(g,Level.YELLOW);
        if(g.magnetT>0) magnetRing(g);
        if(g.frozenT>0){
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            part(0,g.px,g.py+0.95f,g.pz,0,0,0,1.0f,1.95f,1.0f,Level.ICE,0.4f);
            GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
        }
    }
    private void magnetRing(Game g){
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        float rr=2.6f+0.5f*(float)Math.sin(g.time*5);
        part(1,g.px,g.py+0.25f,g.pz,0,0,0,rr*2,0.1f,rr*2,Level.RED,0.28f);
        for(int i=0;i<10;i++){
            double a=g.time*4+2*Math.PI*i/10;
            part(0,g.px+(float)Math.cos(a)*rr,g.py+0.7f+0.3f*(float)Math.sin(g.time*6+i),
                 g.pz+(float)Math.sin(a)*rr,(float)Math.toDegrees(a),0,0,0.22f,0.22f,0.22f,Level.YELLOW,0.85f);
        }
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
    }
    private void aura(Game g,float[] col){
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        part(2,g.px,g.py+1.1f,g.pz,0,0,0,2.1f,2.5f,2.1f,col,0.22f+0.1f*(float)Math.sin(g.time*10));
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
    }
    private void drawDoof(float x,float y,float z,boolean frozen,float t){
        bx=x;by=y;bz=z;byaw=(float)Math.PI;bscale=0.95f;
        float wob=frozen?0:(float)Math.sin(t*2.4f)*4;
        local(0,-0.18f,0.55f,0,0,wob,0,0.26f,1.1f,0.3f,Level.GREY_D);
        local(0,0.18f,0.55f,0,0,-wob,0,0.26f,1.1f,0.3f,Level.GREY_D);
        local(0,0,1.5f,0,0,wob*0.5f,0,0.66f,0.95f,0.42f,Level.WHITE); // лабораторна престилка
        local(0,0,1.55f,0.23f,0,0,0,0.3f,0.8f,0.06f,Level.BLACK);
        local(0,-0.5f,1.6f,0,0,frozen?0:-38,32,0.2f,0.95f,0.24f,Level.WHITE);
        local(0,0.5f,1.6f,0,0,frozen?0:38,-32,0.2f,0.95f,0.24f,Level.WHITE);
        // дълга глава + голям нос + рошава коса
        local(0,0,2.45f,0,0,0,0,0.46f,0.95f,0.5f,Level.SKIN);
        local(3,0,2.28f,0.5f,0,90,0,0.24f,0.62f,0.24f,Level.SKIN);
        local(2,-0.13f,2.62f,0.27f,0,0,0,0.16f,0.2f,0.1f,Level.WHITE);
        local(2,0.13f,2.62f,0.27f,0,0,0,0.16f,0.2f,0.1f,Level.WHITE);
        local(2,-0.13f,2.62f,0.34f,0,0,0,0.07f,0.1f,0.05f,Level.BLACK);
        local(2,0.13f,2.62f,0.34f,0,0,0,0.07f,0.1f,0.05f,Level.BLACK);
        for(int i=0;i<5;i++)
            local(3,-0.22f+i*0.11f,3.05f,-0.05f,0,0,-24+i*12,0.15f,0.42f,0.15f,Level.BROWN);
        if(frozen){
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            part(0,x,y+1.7f,z,0,0,0,1.7f,3.6f,1.7f,Level.ICE,0.42f);
            GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND);
        }
    }
    private final float[] snowSeed=new float[180];
    private boolean snowInit=false;
    private void drawSnow(Game g){
        if(!snowInit){ java.util.Random r=new java.util.Random(7);
            for(int i=0;i<snowSeed.length;i++) snowSeed[i]=r.nextFloat(); snowInit=true; }
        for(int i=0;i<90;i++){
            float sx=g.px+(snowSeed[i*2]-0.5f)*26;
            float sz=g.pz+(snowSeed[i*2+1]-0.5f)*26;
            float sy=6.4f-((g.time*0.85f+snowSeed[i]*6.4f)%6.4f);
            part(2,sx,sy,sz,0,0.11f,0.11f,0.11f,Level.WHITE);
        }
    }
    private void drawPlatypus(float x,float y,float z,float yaw){
        bx=x;by=y;bz=z;byaw=yaw;bscale=0.62f;
        local(2,0,0.42f,0,0,0,0,0.62f,0.55f,1.0f,Level.CYAN_D);       // тяло (тюленово)
        local(2,0,0.62f,0.52f,0,0,0,0.5f,0.45f,0.5f,Level.CYAN_D);    // глава
        local(0,0,0.5f,0.88f,0,0,0,0.42f,0.14f,0.4f,Level.ORANGE);    // клюн
        local(0,0,0.95f,0.45f,0,0,0,0.55f,0.14f,0.55f,Level.BROWN);   // шапка
        local(1,0,1.14f,0.45f,0,0,0,0.42f,0.3f,0.42f,Level.BROWN);
        local(0,0,0.32f,-0.72f,0,24,0,0.5f,0.14f,0.62f,Level.BROWN);  // опашка
        local(2,-0.14f,0.72f,0.72f,0,0,0,0.1f,0.12f,0.08f,Level.BLACK);
        local(2,0.14f,0.72f,0.72f,0,0,0,0.1f,0.12f,0.08f,Level.BLACK);
    }
    private void drawPhineas(float x,float y,float z){
        bx=x;by=y;bz=z;byaw=(float)Math.PI;bscale=0.72f;
        local(0,-0.16f,0.5f,0,0,0,0,0.25f,0.95f,0.28f,Level.CYAN_D);
        local(0,0.16f,0.5f,0,0,0,0,0.25f,0.95f,0.28f,Level.CYAN_D);
        local(0,0,1.3f,0,0,0,0,0.6f,0.75f,0.38f,Level.ORANGE);
        local(0,-0.44f,1.55f,0,0,0,140,0.2f,0.8f,0.22f,Level.SKIN);
        local(0,0.44f,1.55f,0,0,0,-140,0.2f,0.8f,0.22f,Level.SKIN);
        // триъгълна глава
        local(3,0,2.25f,0,0,180,0,0.62f,1.15f,0.5f,Level.SKIN);
        local(0,0,2.78f,-0.05f,0,0,0,0.5f,0.22f,0.5f,Level.RED);
        local(2,-0.13f,2.45f,0.27f,0,0,0,0.18f,0.26f,0.12f,Level.WHITE);
        local(2,0.13f,2.45f,0.27f,0,0,0,0.18f,0.26f,0.12f,Level.WHITE);
    }
    private void drawParticles(Game g){
        pointBuf.clear(); int count=0;
        for(Game.Particle p:g.particles){
            if(p.life<=0) continue;
            float a=Math.min(1,p.life/p.maxLife);
            pointBuf.put(p.x);pointBuf.put(p.y);pointBuf.put(p.z);
            pointBuf.put(p.r);pointBuf.put(p.g);pointBuf.put(p.b);pointBuf.put(a);
            count++;
        }
        if(count==0) return;
        pointBuf.position(0); lastVbo=-1;
        GLES20.glUseProgram(pointProg);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        GLES20.glUniformMatrix4fv(uPMVP,1,false,vp,0);
        GLES20.glUniform1f(uPSize,height*0.055f);
        GLES20.glEnableVertexAttribArray(pPos);
        GLES20.glEnableVertexAttribArray(pCol);
        GLES20.glVertexAttribPointer(pPos,3,GLES20.GL_FLOAT,false,28,pointBuf);
        pointBuf.position(3);
        GLES20.glVertexAttribPointer(pCol,4,GLES20.GL_FLOAT,false,28,pointBuf);
        GLES20.glDrawArrays(GLES20.GL_POINTS,0,count);
        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glDisableVertexAttribArray(pPos);
        GLES20.glDisableVertexAttribArray(pCol);
    }
}
