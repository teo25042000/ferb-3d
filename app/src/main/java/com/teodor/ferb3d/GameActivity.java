package com.teodor.ferb3d;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GameActivity extends Activity {
    private GLSurfaceView glView;
    private HudView hud;
    private Game game; private Sound sound; private Prefs prefs;
    private volatile boolean paused=false;
    private long lastNs=0;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs=new Prefs(this);
        sound=new Sound(prefs);
        int startLevel=getIntent().getIntExtra("level",prefs.unlocked());
        game=new Game(prefs,sound,startLevel);
        final Renderer renderer=new Renderer(game,prefs);
        glView=new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setEGLConfigChooser(8,8,8,0,16,0);
        glView.setRenderer(new GLSurfaceView.Renderer(){
            public void onSurfaceCreated(GL10 gl,EGLConfig c){ renderer.onSurfaceCreated(gl,c); }
            public void onSurfaceChanged(GL10 gl,int w,int h){ renderer.onSurfaceChanged(gl,w,h); }
            public void onDrawFrame(GL10 gl){
                long now=System.nanoTime();
                float dt=lastNs==0?0.016f:(now-lastNs)/1e9f;
                lastNs=now;
                if(!paused) game.update(Math.min(dt,0.05f));
                renderer.onDrawFrame(gl);
            }
        });
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        FrameLayout fl=new FrameLayout(this);
        fl.addView(glView);
        hud=new HudView(this,game,prefs,new HudView.Listener(){
            public void onPause(){ showPause(); }
            public void onNext(){
                hud.resetInput();
                // другата страна от двойката, иначе първото незавършено
                int cur=game.levelIndex, n=-1;
                if(cur>0){
                    int other=cur%2==1?cur+1:cur-1;
                    if(other<Level.LEVEL_COUNT&&!prefs.levelDone(other)) n=other;
                }
                if(n<0) n=prefs.firstUnfinished();
                game.loadLevel(n); }
            public void onReplay(){ hud.resetInput(); game.loadLevel(game.levelIndex); }
            public void onMenu(){ finish(); }
        });
        fl.addView(hud);
        setContentView(fl);
        immersive();
        sound.startAmbient();
    }
    private void immersive(){
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN
            |View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            |View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    private void showPause(){
        if(hud!=null)hud.resetInput();
        paused=true;
        new AlertDialog.Builder(this)
            .setTitle("⏸ Пауза")
            .setMessage(game.objective()+"\n"+(game.level.hero==0?"⚙ Колела: ":"🏅 Значки: ")+game.gears+"/"+game.gearsTotal)
            .setPositiveButton("▶ Продължи",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){ paused=false; immersive(); }})
            .setNeutralButton("⚙ Настройки",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){
                    Intent i=new Intent(GameActivity.this,MainActivity.class);
                    i.putExtra("settings",true); startActivity(i); paused=false; }})
            .setNegativeButton("🏠 Меню",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){ finish(); }})
            .setOnCancelListener(new DialogInterface.OnCancelListener(){
                public void onCancel(DialogInterface d){ paused=false; immersive(); }})
            .show();
    }
    @Override public void onBackPressed(){ showPause(); }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(!hasFocus&&hud!=null)hud.resetInput();
        if(hasFocus)immersive();
    }
    @Override protected void onPause(){
        super.onPause(); paused=true;
        if(hud!=null)hud.resetInput();
        
        if(glView!=null)glView.onPause();
        if(sound!=null)sound.stopAmbient();
    }
    @Override protected void onResume(){
        super.onResume(); paused=false; lastNs=0;
        if(hud!=null)hud.resetInput();
        if(glView!=null)glView.onResume();
        if(sound!=null)sound.startAmbient();
        immersive();
    }
}
