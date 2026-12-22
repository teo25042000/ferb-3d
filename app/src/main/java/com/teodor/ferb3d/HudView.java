package com.teodor.ferb3d;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.HashMap;
import java.util.Locale;

/** HUD като оригинала: горе ляво колела, горе център таймер+цел,
 *  горе дясно кръгли иконки. Мултитъч контроли едновременно. */
public class HudView extends View {
    public interface Listener{ void onPause(); void onNext(); void onReplay(); void onMenu(); }
    private final Game game; private final Prefs prefs; private final Listener listener;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect=new RectF();
    private final HashMap<Integer,String> pointers=new HashMap<>();
    private float joyCx,joyCy,joyDx,joyDy; private boolean joyActive=false;
    private int joyPointer=-1;
    private float camLastX,camLastY; private int camPointer=-1;
    private float pinchDist=0;
    private final float[][] pinchXY=new float[2][2];
    private boolean showTutorial;
    private boolean showStory=true; private int storyLevelVersion=-1;
    private final String[][] btnDef={
        {"attack","👊","АТАКА"},{"jump","⬆","СКОК"},
        {"interact","✋","ДЕЙСТВИЕ"},{"pause","⏸",""}};
    private final float[][] btnPos=new float[btnDef.length][3];
    private final boolean[] btnHeld=new boolean[btnDef.length];
    private final float[][] endBtn=new float[3][4];

    public HudView(Context c,Game g,Prefs prefs,Listener l){
        super(c); game=g; this.prefs=prefs; listener=l;
        showTutorial=!prefs.tutorialSeen();
        setFocusable(true);
    }
    private float dp(float v){ return v*getResources().getDisplayMetrics().density; }
    /** Пълно нулиране на входа: джойстик, бутони, камера. Вика се при
     *  пауза/диалог, смяна на ниво, скриване на изгледа и ACTION_CANCEL.
     *  Това е поправката за "Фърб върви напред и не мога да го спра":
     *  вдигането на пръста може да отиде в диалог/екран за край и
     *  джойстикът оставаше заседнал в старата посока. */
    public void resetInput(){
        pointers.clear();
        joyActive=false; joyPointer=-1; joyDx=0; joyDy=0;
        camPointer=-1; pinchDist=0;
        for(int i=0;i<btnHeld.length;i++) btnHeld[i]=false;
        game.resetInput();
    }
    private void releasePointer(int id){
        String role=pointers.remove(id);
        if(id==joyPointer||"joy".equals(role)){
            joyActive=false; joyPointer=-1; joyDx=0; joyDy=0;
            game.joyX=0; game.joyY=0; game.joyActive=false;
        }else if(role!=null&&!role.equals("cam")){
            for(int i=0;i<btnDef.length;i++) if(btnDef[i][0].equals(role)) btnHeld[i]=false;
            onButton(role,false);
        }
        if(id==camPointer) camPointer=-1;
    }
    @Override protected void onDetachedFromWindow(){ resetInput(); super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int v){
        super.onWindowVisibilityChanged(v);
        if(v!=VISIBLE) resetInput();
    }
    private void setBtn(int i,float x,float y,float r){ btnPos[i][0]=x;btnPos[i][1]=y;btnPos[i][2]=r; }
    private void layoutButtons(){
        float w=getWidth(),h=getHeight(),s=prefs.btnSize();
        setBtn(0,w-dp(80)*s,h-dp(96)*s,dp(46)*s);
        setBtn(1,w-dp(176)*s,h-dp(66)*s,dp(40)*s);
        setBtn(2,w-dp(176)*s,h-dp(170)*s,dp(38)*s);
        setBtn(3,w-dp(40),dp(42),dp(27));
    }
    private String fmtTime(float t){
        int m=(int)t/60,sec=(int)t%60;
        return String.format(Locale.US,"%d:%02d",m,sec);
    }
    @Override protected void onDraw(Canvas cv){
        layoutButtons();
        float w=getWidth(),h=getHeight();
        p.setStyle(Paint.Style.FILL); p.setFakeBoldText(true);
        p.setShadowLayer(4,2,2,Color.BLACK);
        p.setColor(Color.rgb(255,205,40));
        p.setTextSize(dp(26)*(1+0.35f*Math.max(0,game.gearPulse))); p.setTextAlign(Paint.Align.LEFT);
        String counter=(game.level.hero==0?"⚙ ":"🏅 ")+game.gears+"/"+game.gearsTotal;
        cv.drawText(counter,dp(16),dp(40),p);
        if(game.gearFlyT>0){ // колелото лети към брояча горе ляво
            float ft=1-game.gearFlyT;
            float fx=w*0.5f+(dp(30)-w*0.5f)*ft;
            float fy=h*0.62f+(dp(34)-h*0.62f)*ft-(float)Math.sin(ft*Math.PI)*dp(70);
            p.setTextSize(dp(30)*(1-ft*0.4f));
            cv.drawText(game.level.hero==0?"⚙":"🏅",fx,fy,p);
        }
        int hearts=(int)Math.ceil(game.health/34f);
        p.setTextSize(dp(17));
        StringBuilder hb=new StringBuilder();
        for(int i=0;i<3;i++) hb.append(i<hearts?"❤":"🖤");
        cv.drawText(hb.toString(),dp(18),dp(66),p);
        if(game.cdFound){ p.setColor(Color.WHITE); cv.drawText("💿 CD",dp(96),dp(66),p); }
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Color.WHITE); p.setTextSize(dp(34));
        cv.drawText(fmtTime(game.levelTime),w/2,dp(42),p);
        p.setColor(game.levelTime<=game.level.parTime?Color.rgb(255,230,110):Color.rgb(255,120,110));
        p.setTextSize(dp(16));
        cv.drawText("цел "+fmtTime(game.level.parTime),w/2,dp(64),p);
        p.setShadowLayer(0,0,0,0);
        String obj=game.objective();
        p.setTextSize(dp(15));
        float tw=p.measureText(obj);
        p.setColor(Color.argb(140,30,10,60));
        cv.drawRoundRect(rect(w/2-tw/2-dp(12),dp(70),w/2+tw/2+dp(12),dp(98)),dp(11),dp(11),p);
        p.setColor(Color.rgb(255,240,170));
        cv.drawText(obj,w/2,dp(89),p);
        float py=dp(92);
        p.setTextAlign(Paint.Align.LEFT); p.setTextSize(dp(16));
        if(game.magnetT>0){ p.setColor(Color.rgb(255,140,140));
            cv.drawText("🧲 "+(int)Math.ceil(game.magnetT),dp(16),py+=dp(24),p); }
        if(game.invincT>0){ p.setColor(Color.rgb(255,230,110));
            cv.drawText("⚡ "+(int)Math.ceil(game.invincT),dp(16),py+=dp(24),p); }
        if(game.stopT>0){ p.setColor(Color.rgb(255,110,110));
            cv.drawText("🛑 "+(int)Math.ceil(game.stopT),dp(16),py+=dp(24),p); }
        // горе дясно: кръгли иконки като оригинала (герой, звук, power-up)
        String[] icons={game.level.hero==0?"🟢":"🎩",
            prefs.volMaster()<=0.01f?"🔇":"🔊",
            game.invincT>0?"⚡":game.magnetT>0?"🧲":game.stopT>0?"🛑":"✦"};
        for(int ii=0;ii<3;ii++){
            float icx=w-dp(104)-ii*dp(62);
            p.setColor(Color.argb(200,96,36,160));
            cv.drawCircle(icx,dp(42),dp(27),p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.5f)); p.setColor(Color.WHITE);
            cv.drawCircle(icx,dp(42),dp(27),p); p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(dp(23));
            cv.drawText(icons[ii],icx,dp(51),p);
        }
        p.setTextAlign(Paint.Align.LEFT);
        if(game.toastT>0&&game.toast.length()>0){
            p.setTextSize(dp(16.5f));
            float ttw=Math.min(w-dp(36),p.measureText(game.toast));
            p.setColor(Color.argb(175,20,40,20));
            cv.drawRoundRect(rect(w/2-ttw/2-dp(13),dp(104),w/2+ttw/2+dp(13),dp(140)),dp(11),dp(11),p);
            p.setColor(Color.WHITE);
            cv.drawText(game.toast,w/2,dp(128),p);
        }
        if(game.nearLabel!=null&&!game.levelComplete){
            p.setTextSize(dp(18)); p.setShadowLayer(4,2,2,Color.BLACK);
            p.setColor(Color.rgb(140,255,170));
            cv.drawText("✋ "+game.nearLabel,w/2,h-dp(118),p);
            p.setShadowLayer(0,0,0,0);
        }
        p.setTextAlign(Paint.Align.LEFT);
        float jr=dp(62);
        float jx=joyActive?joyCx:dp(105), jy=joyActive?joyCy:h-dp(105);
        p.setColor(Color.argb((int)(110*prefs.btnAlpha()+40),20,60,30));
        cv.drawCircle(jx,jy,jr,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3));
        p.setColor(Color.argb(200,140,255,170));
        cv.drawCircle(jx,jy,jr,p); p.setStyle(Paint.Style.FILL);
        float kx=jx+(joyActive?joyDx*jr*0.62f:0), ky=jy+(joyActive?joyDy*jr*0.62f:0);
        p.setColor(Color.argb(220,90,200,110));
        cv.drawCircle(kx,ky,dp(27),p);
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(dp(20));
        cv.drawText("🕹",kx,ky+dp(7),p); p.setTextAlign(Paint.Align.LEFT);
        for(int i=0;i<btnDef.length;i++){
            String name=btnDef[i][0];
            float cx=btnPos[i][0],cy=btnPos[i][1],r=btnPos[i][2];
            boolean active=btnHeld[i]||(name.equals("interact")&&game.nearLabel!=null);
            int base=name.equals("attack")?Color.rgb(200,60,50):
                     name.equals("interact")?Color.rgb(50,190,90):Color.rgb(110,50,180);
            p.setColor(Color.argb((int)((active?235:170)*prefs.btnAlpha()+30),
                Color.red(base),Color.green(base),Color.blue(base)));
            cv.drawCircle(cx,cy,r,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.5f));
            p.setColor(active?Color.WHITE:Color.argb(190,255,255,255));
            cv.drawCircle(cx,cy,r,p); p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(Color.WHITE); p.setTextSize(r*0.72f);
            cv.drawText(btnDef[i][1],cx,cy+r*0.26f,p);
            if(btnDef[i][2].length()>0){
                p.setTextSize(dp(10.5f));
                p.setShadowLayer(3,1,1,Color.BLACK);
                cv.drawText(btnDef[i][2],cx,cy+r+dp(13),p);
                p.setShadowLayer(0,0,0,0);
            }
            p.setTextAlign(Paint.Align.LEFT);
        }
        if(game.hurtT>0){
            p.setColor(Color.argb((int)(90*game.hurtT/0.4f),255,0,0));
            cv.drawRect(0,0,w,h,p);
        }
        if(game.frozenT>0){
            p.setColor(Color.argb(70,150,220,255));
            cv.drawRect(0,0,w,h,p);
        }
        if(game.teleportFlash>0){
            p.setColor(Color.argb((int)(150*Math.min(1,game.teleportFlash)),170,240,255));
            cv.drawRect(0,0,w,h,p);
        }
        if(game.dlgT>0&&prefs.subtitles()&&!game.levelComplete) dialogueBar(cv);
        if(game.levelVersion!=storyLevelVersion){
            storyLevelVersion=game.levelVersion; showStory=true;
            game.storyPause=true; resetInput();
        }
        if(game.levelComplete) completeScreen(cv);
        else if(game.dead) banner(cv,"💥 "+game.heroName()+" е повален","Връщане към контролния портал...");
        if(showTutorial) tutorial(cv);
        else if(showStory&&!game.levelComplete) storyCard(cv);
        postInvalidateDelayed(33);
    }
    private RectF rect(float l,float t,float r,float b){ tmpRect.set(l,t,r,b); return tmpRect; }
    /** Долна диалогова лента с 2D портрет на говорещия (като оригинала). */
    private void dialogueBar(Canvas cv){
        float w=getWidth(),h=getHeight();
        float bh=dp(86),by=h-bh-dp(10);
        p.setColor(Color.argb(205,16,8,44));
        cv.drawRoundRect(rect(dp(12),by,w-dp(12),by+bh),dp(14),dp(14),p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.5f));
        p.setColor(Color.rgb(255,205,40));
        cv.drawRoundRect(rect(dp(12),by,w-dp(12),by+bh),dp(14),dp(14),p);
        p.setStyle(Paint.Style.FILL);
        portrait(cv,dp(52),by+bh/2,dp(34),game.dlgWho);
        p.setTextAlign(Paint.Align.LEFT); p.setFakeBoldText(true);
        p.setColor(Color.rgb(255,230,110)); p.setTextSize(dp(16));
        cv.drawText(game.dlgWho,dp(100),by+dp(26),p);
        p.setFakeBoldText(false); p.setColor(Color.WHITE); p.setTextSize(dp(15.5f));
        // пренасяне на текста на 2 реда
        String txt=game.dlgText; float maxW=w-dp(130);
        if(p.measureText(txt)<=maxW) cv.drawText(txt,dp(100),by+dp(54),p);
        else{
            int cut=txt.length()/2;
            while(cut>0&&txt.charAt(cut)!=' ')cut--;
            cv.drawText(txt.substring(0,cut),dp(100),by+dp(50),p);
            cv.drawText(txt.substring(cut+1),dp(100),by+dp(72),p);
        }
    }
    /** Стилизиран 2D портрет: Изабела, Финиъс, Монограм, Дуфеншмирц, Мили, Джинджър. */
    private void portrait(Canvas cv,float cx,float cy,float r,String who){
        p.setColor(Color.rgb(240,248,255)); cv.drawCircle(cx,cy,r,p);
        boolean doof=who.contains("Дуфеншмирц"),mono=who.contains("Монограм");
        boolean isa=who.contains("Изабела"),phin=who.contains("Финиъс");
        int skin=Color.rgb(255,222,190);
        if(doof){ // дълго лице, кафява коса, бяла престилка
            p.setColor(Color.rgb(255,255,255));
            cv.drawRect(cx-r*0.62f,cy+r*0.35f,cx+r*0.62f,cy+r*0.95f,p);
            p.setColor(skin);
            cv.drawRoundRect(rect(cx-r*0.34f,cy-r*0.78f,cx+r*0.34f,cy+r*0.55f),r*0.3f,r*0.3f,p);
            p.setColor(Color.rgb(110,70,40));
            for(int i=-2;i<=2;i++) cv.drawRect(cx+i*r*0.16f-r*0.05f,cy-r*0.98f,cx+i*r*0.16f+r*0.05f,cy-r*0.7f,p);
            cv.drawRect(cx-r*0.06f,cy-r*0.25f,cx+r*0.30f,cy-r*0.05f,p); // нос
        }else if(mono){ // мустаци + фуражка
            p.setColor(skin); cv.drawCircle(cx,cy+r*0.05f,r*0.58f,p);
            p.setColor(Color.rgb(40,90,60));
            cv.drawRect(cx-r*0.62f,cy-r*0.72f,cx+r*0.62f,cy-r*0.38f,p);
            cv.drawRect(cx-r*0.72f,cy-r*0.42f,cx+r*0.72f,cy-r*0.30f,p);
            p.setColor(Color.rgb(90,90,90));
            cv.drawRoundRect(rect(cx-r*0.42f,cy+r*0.18f,cx+r*0.42f,cy+r*0.42f),r*0.2f,r*0.2f,p);
        }else if(phin){ // триъгълна глава, червена коса
            android.graphics.Path path=new android.graphics.Path();
            path.moveTo(cx-r*0.55f,cy-r*0.75f); path.lineTo(cx+r*0.65f,cy+r*0.15f);
            path.lineTo(cx-r*0.55f,cy+r*0.75f); path.close();
            p.setColor(skin); cv.drawPath(path,p);
            p.setColor(Color.rgb(230,70,40));
            for(int i=0;i<3;i++) cv.drawRect(cx-r*0.58f,cy-r*0.85f+i*r*0.22f,cx-r*0.30f,cy-r*0.68f+i*r*0.22f,p);
            p.setColor(Color.rgb(255,140,0));
            cv.drawRect(cx-r*0.55f,cy+r*0.55f,cx+r*0.2f,cy+r*0.95f,p);
        }else{ // Изабела/Мили/Джинджър: тъмна коса + панделка
            p.setColor(Color.rgb(45,30,60));
            cv.drawCircle(cx,cy-r*0.08f,r*0.72f,p);
            cv.drawRect(cx-r*0.72f,cy-r*0.1f,cx+r*0.72f,cy+r*0.85f,p);
            p.setColor(skin); cv.drawCircle(cx,cy,r*0.52f,p);
            p.setColor(isa?Color.rgb(255,80,150):Color.rgb(255,205,40));
            cv.drawCircle(cx-r*0.28f,cy-r*0.72f,r*0.20f,p);
            cv.drawCircle(cx+r*0.28f,cy-r*0.72f,r*0.20f,p);
            cv.drawCircle(cx,cy-r*0.72f,r*0.13f,p);
        }
        p.setColor(Color.BLACK);
        cv.drawCircle(cx-r*0.20f,cy-r*0.12f,r*0.07f,p);
        cv.drawCircle(cx+r*0.20f,cy-r*0.12f,r*0.07f,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.5f));
        p.setColor(Color.rgb(96,36,160)); cv.drawCircle(cx,cy,r,p);
        p.setStyle(Paint.Style.FILL);
    }
    private void banner(Canvas cv,String title,String sub){
        float w=getWidth(),h=getHeight();
        p.setColor(Color.argb(150,25,8,50)); cv.drawRect(0,h*0.32f,w,h*0.64f,p);
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(Color.rgb(255,230,110)); p.setTextSize(dp(38));
        cv.drawText(title,w/2,h*0.46f,p);
        p.setColor(Color.WHITE); p.setTextSize(dp(18));
        cv.drawText(sub,w/2,h*0.55f,p);
        p.setTextAlign(Paint.Align.LEFT);
    }
    private void completeScreen(Canvas cv){
        float w=getWidth(),h=getHeight();
        p.setColor(Color.argb(190,25,8,50));
        cv.drawRoundRect(rect(w*0.16f,h*0.10f,w*0.84f,h*0.92f),dp(22),dp(22),p);
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(Color.rgb(255,230,110)); p.setTextSize(dp(32));
        cv.drawText(game.gameWon?"🏆 КРАЙ! Лабораторията е спасена!":"🏆 НИВОТО Е ЗАВЪРШЕНО!",w/2,h*0.22f,p);
        p.setColor(Color.WHITE); p.setTextSize(dp(19));
        String coll=game.level.hero==0?"⚙ Зъбни колела: ":"🏅 Значки: ";
        cv.drawText(coll+game.gears+"/"+game.gearsTotal+"    ⏱ Време: "+fmtTime(game.levelTime)
            +" / цел "+fmtTime(game.level.parTime),w/2,h*0.32f,p);
        cv.drawText(game.cdFound?"💿 Скрито CD: намерено — „"+game.level.song+"“"
                                 :"💿 Скрито CD: не е намерено",w/2,h*0.40f,p);
        if(game.gameWon){
            p.setTextSize(dp(16)); p.setColor(Color.rgb(255,240,170));
            cv.drawText("Финиъс и Фърб отново са заедно в двора. Пери се присъедини към тях.",w/2,h*0.45f,p);
            cv.drawText("А Дуфеншмирц още се върти в безкрайния портал и търси помощ... 🌀",w/2,h*0.485f,p);
            p.setColor(Color.WHITE);
        }
        String[] labels={"Всички колела","Скрито CD",
            (game.trophiesEarned&4)!=0?"Време: злато":(game.trophiesEarned&8)!=0?"Време: сребро":"За време"};
        for(int i=0;i<3;i++){
            boolean got=i<2?(game.trophiesEarned&(1<<i))!=0
                           :((game.trophiesEarned&4)!=0||(game.trophiesEarned&8)!=0);
            float cx=w/2+(i-1)*dp(150),cy=h*0.53f;
            if(got){ // блясък около трофея
                float shine=0.5f+0.5f*(float)Math.sin(game.time*5+i*2);
                p.setColor(Color.argb((int)(70+90*shine),255,240,150));
                cv.drawCircle(cx,cy-dp(16),dp(38)+dp(8)*shine,p);
            }
            p.setColor(got?Color.rgb(255,205,40):Color.argb(120,140,140,140));
            p.setTextSize(dp(44));
            cv.drawText(i==2&&(game.trophiesEarned&4)==0&&(game.trophiesEarned&8)!=0?"🥈":"🏆",cx,cy,p);
            p.setTextSize(dp(14)); p.setColor(got?Color.WHITE:Color.argb(160,200,200,200));
            cv.drawText(labels[i],cx,cy+dp(24),p);
        }
        String[] btns={"▶ НАПРЕД",
                       "↻ ИГРАЙ ПАК","🏠 МЕНЮ"};
        for(int i=0;i<3;i++){
            float bw=dp(215),bh=dp(52);
            float bx=w/2+(i-1)*dp(232)-bw/2,by=h*0.70f;
            endBtn[i][0]=bx;endBtn[i][1]=by;endBtn[i][2]=bw;endBtn[i][3]=bh;
            p.setColor(Color.rgb(96,36,160));
            cv.drawRoundRect(rect(bx,by,bx+bw,by+bh),dp(14),dp(14),p);
            p.setColor(Color.WHITE); p.setTextSize(dp(17));
            cv.drawText(btns[i],bx+bw/2,by+bh*0.64f,p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }
    private void storyCard(Canvas cv){
        float w=getWidth(),h=getHeight();
        p.setColor(Color.argb(205,18,6,42));
        cv.drawRoundRect(rect(w*0.10f,h*0.08f,w*0.90f,h*0.92f),dp(20),dp(20),p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3));
        p.setColor(Color.rgb(255,205,40));
        cv.drawRoundRect(rect(w*0.10f,h*0.08f,w*0.90f,h*0.92f),dp(20),dp(20),p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(Color.rgb(255,230,110)); p.setTextSize(dp(26));
        cv.drawText(game.level.storyTitle,w/2,h*0.19f,p);
        p.setColor(Color.WHITE); p.setTextSize(dp(17.5f)); p.setFakeBoldText(false);
        String[] lines=game.level.storyText.split("\n");
        for(int i=0;i<lines.length;i++)
            cv.drawText(lines[i],w/2,h*0.30f+i*dp(30),p);
        p.setColor(Color.rgb(120,255,160)); p.setFakeBoldText(true); p.setTextSize(dp(19));
        cv.drawText("Докосни, за да продължиш ▶",w/2,h*0.86f,p);
        p.setTextAlign(Paint.Align.LEFT);
    }
    private void tutorial(Canvas cv){
        float w=getWidth(),h=getHeight();
        p.setColor(Color.argb(190,18,6,42));
        cv.drawRoundRect(rect(w*0.13f,h*0.12f,w*0.87f,h*0.88f),dp(20),dp(20),p);
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(Color.rgb(255,230,110)); p.setTextSize(dp(25));
        cv.drawText("Как се играе",w/2,h*0.21f,p);
        p.setColor(Color.WHITE); p.setTextSize(dp(16.5f)); p.setFakeBoldText(false);
        String[] lines={
            "🕹 Ляв джойстик — движение (далеч = тичане)",
            "👉 Плъзни дясната страна — камера",
            "⬆ СКОК — Фърб скача двойно с ракетни ботуши,",
            "    Агент П се плъзга с планер, ако задържиш",
            "👊 АТАКА · ✋ ДЕЙСТВИЕ — монитори и ключове",
            "⚙ Събирай колела/значки, търси скритото CD 💿",
            "🏆 3 трофея: колела, CD и време. Спаси Финиъс!"};
        for(int i=0;i<lines.length;i++) cv.drawText(lines[i],w/2,h*0.31f+i*dp(31),p);
        p.setColor(Color.rgb(120,255,160)); p.setFakeBoldText(true); p.setTextSize(dp(19));
        cv.drawText("Докосни екрана, за да започнеш ▶",w/2,h*0.81f,p);
        p.setTextAlign(Paint.Align.LEFT);
    }
    @Override public boolean onTouchEvent(MotionEvent ev){
        int act0=ev.getActionMasked();
        // Вдигане/отказ на пръст се обработва ПЪРВО, преди обучение и
        // екран за завършено ниво — иначе UP се губи и джойстикът засяда.
        if(act0==MotionEvent.ACTION_UP||act0==MotionEvent.ACTION_POINTER_UP
           ||act0==MotionEvent.ACTION_CANCEL||act0==MotionEvent.ACTION_OUTSIDE){
            if(act0==MotionEvent.ACTION_CANCEL||act0==MotionEvent.ACTION_OUTSIDE) resetInput();
            else releasePointer(ev.getPointerId(ev.getActionIndex()));
            return true;
        }
        if(showTutorial){
            if(ev.getActionMasked()==MotionEvent.ACTION_DOWN){
                showTutorial=false; prefs.setTutorialSeen();
            }
            return true;
        }
        if(showStory&&!game.levelComplete){
            if(ev.getActionMasked()==MotionEvent.ACTION_DOWN){
                showStory=false; game.storyPause=false; resetInput();
            }
            return true;
        }
        layoutButtons();
        int action=ev.getActionMasked();
        int idx=ev.getActionIndex();
        int id=ev.getPointerId(idx);
        float x=ev.getX(idx),y=ev.getY(idx);
        if(game.levelComplete){
            if(action==MotionEvent.ACTION_DOWN){
                for(int i=0;i<3;i++){
                    if(x>=endBtn[i][0]&&x<=endBtn[i][0]+endBtn[i][2]
                       &&y>=endBtn[i][1]&&y<=endBtn[i][1]+endBtn[i][3]){
                        resetInput();
                        if(i==0)listener.onNext();
                        else if(i==1)listener.onReplay();
                        else listener.onMenu();
                        break;
                    }
                }
            }
            return true;
        }
        switch(action){
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                String hit=null;
                for(int i=0;i<btnDef.length;i++){
                    float dx=x-btnPos[i][0],dy=y-btnPos[i][1];
                    if(dx*dx+dy*dy<btnPos[i][2]*btnPos[i][2]*1.35f){ hit=btnDef[i][0]; btnHeld[i]=true; break; }
                }
                if(hit!=null){
                    pointers.put(id,hit);
                    onButton(hit,true);
                }else if(x<getWidth()*0.45f&&!joyActive){
                    pointers.put(id,"joy"); joyActive=true; joyPointer=id;
                    joyCx=x;joyCy=y;joyDx=0;joyDy=0;
                    game.joyX=0;game.joyY=0;game.joyActive=true;
                }else{
                    pointers.put(id,"cam"); camPointer=id; camLastX=x;camLastY=y;
                    if(ev.getPointerCount()==2) pinchDist=0;
                }
                break; }
            case MotionEvent.ACTION_MOVE: {
                // сверка: ако пръстът на джойстика вече го няма в събитието,
                // движението спира веднага (изгубено UP).
                if(joyActive&&ev.findPointerIndex(joyPointer)<0) releasePointer(joyPointer);
                int camCount=0; float[] cx2=pinchXY[0],cy2=pinchXY[1];
                for(int i=0;i<ev.getPointerCount();i++){
                    int pid=ev.getPointerId(i);
                    String role=pointers.get(pid);
                    float px=ev.getX(i),py=ev.getY(i);
                    if("joy".equals(role)){
                        float dx=px-joyCx,dy=py-joyCy,r=dp(62);
                        float d=(float)Math.hypot(dx,dy);
                        if(d>r){dx*=r/d;dy*=r/d;}
                        joyDx=dx/r; joyDy=dy/r;
                        if(Math.hypot(joyDx,joyDy)<prefs.joyDeadzone()){ joyDx=0; joyDy=0; }
                        game.joyX=joyDx; game.joyY=joyDy; game.joyActive=true;
                    }else if("cam".equals(role)){
                        if(camCount<2){cx2[camCount]=px;cy2[camCount]=py;}
                        camCount++;
                        if(pid==camPointer&&ev.getPointerCount()<3){
                            float dx=px-camLastX,dy=py-camLastY;
                            if(prefs.camMode()==0){ // Свободна камера; Оригинална следва сама
                                float invX=prefs.camInvertX()?-1:1;
                                float invY=prefs.camInvertY()?-1:1;
                                game.camYaw-=dx*0.0052f*prefs.camSens()*invX;
                                game.camPitch+=dy*0.0042f*prefs.camSens()*invY;
                            }
                            // камера нагоре/надолу в широк диапазон, като оригинала
                            game.camPitch=Math.max(-0.30f,Math.min(1.35f,game.camPitch));
                            camLastX=px;camLastY=py;
                        }
                    }
                }
                if(camCount==2){
                    float d=(float)Math.hypot(cx2[0]-cx2[1],cy2[0]-cy2[1]);
                    if(pinchDist>0){
                        game.camDist=Math.max(4.5f,Math.min(13f,game.camDist-(d-pinchDist)*0.02f));
                    }
                    pinchDist=d;
                } else pinchDist=0;
                break; }
            default: break; // UP/CANCEL се обработват в началото на метода
        }
        return true;
    }
    private void onButton(String name,boolean down){
        switch(name){
            case "jump": if(down)game.pressJump=true; game.btnJump=down; break;
            case "attack": if(down)game.pressAttack=true; break;
            case "interact": if(down)game.pressInteract=true; break;
            case "pause": if(down){ resetInput(); listener.onPause(); } break;
        }
    }
}
