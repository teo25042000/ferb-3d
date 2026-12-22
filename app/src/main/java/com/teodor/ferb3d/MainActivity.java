package com.teodor.ferb3d;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {
    private Prefs prefs;
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=new Prefs(this);
        if(getIntent().getBooleanExtra("settings",false)) showSettings();
        else showMenu();
    }
    private LinearLayout root(){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(48,36,48,36);
        l.setBackgroundColor(Color.rgb(38,14,72));
        return l;
    }
    private TextView title(String s,int size,int color){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size);
        t.setTextColor(color); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER); t.setPadding(0,10,0,10);
        return t;
    }
    private Button btn(String s,final Runnable r){
        Button b=new Button(this); b.setText(s); b.setTextSize(19);
        b.setTextColor(Color.WHITE); b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundColor(Color.rgb(96,36,160));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,8,0,8); b.setLayoutParams(lp);
        b.setPadding(0,22,0,22);
        b.setOnClickListener(new View.OnClickListener(){
            public void onClick(View v){ r.run(); }});
        return b;
    }
    private void startGame(int level){
        Intent i=new Intent(this,GameActivity.class);
        i.putExtra("level",level);
        startActivity(i);
    }
    private void showLevels(){
        LinearLayout l=root();
        l.addView(title("🗺 Избор на ниво",26,Color.rgb(140,255,160)));
        l.addView(title("🏆 Трофеи общо: "+prefs.totalTrophies()+" / "+(Level.LEVEL_COUNT*3),
            16,Color.rgb(255,230,110)));
        l.addView(title("За всяка двойка избери първо страна:\nФърб или Агент П — и двете за напредък!",14,Color.WHITE));
        for(int i=0;i<Level.LEVEL_COUNT;i++){
            if(i>0&&i%2==1) l.addView(title("— Ниво "+Level.numOf(i)+" —",15,Color.rgb(255,230,110)));
            final int lvl=i;
            int hero=Level.heroOf(i),num=Level.numOf(i);
            String nm=i==0?"🎓 Обучение (Фърб)":
                (hero==0?"🟢 Фърб "+num:"🎩 Агент П "+num);
            int tr=prefs.trophies(i);
            String stars=((tr&1)!=0?"🏆":"☆")+((tr&2)!=0?"🏆":"☆")+((tr&4)!=0?"🏆":"☆");
            float best=prefs.bestTime(i);
            String bt=best>0?String.format(" · ⏱ %d:%02d",(int)best/60,(int)best%60):"";
            boolean locked=!prefs.isUnlocked(i);
            Button b=btn((locked?"🔒 ":"")+(prefs.levelDone(i)?"✓ ":"")+nm+"  "+stars+bt,new Runnable(){
                public void run(){ if(prefs.isUnlocked(lvl)) startGame(lvl); }});
            if(locked) b.setBackgroundColor(Color.rgb(70,60,90));
            else if(hero==1) b.setBackgroundColor(Color.rgb(16,110,105));
            l.addView(b);
        }
        l.addView(btn("⬅ НАЗАД",new Runnable(){public void run(){ showMenu(); }}));
        ScrollView sv=new ScrollView(this); sv.addView(l); setContentView(sv);
    }
    private void showMenu(){
        LinearLayout l=root();
        l.addView(title("🟢 ФЪРБ 3D 🟣",34,Color.rgb(140,255,160)));
        l.addView(title("Транспорт-инаторите на Дуфеншмирц",19,Color.rgb(255,230,110)));
        l.addView(title("Финиъс е изчезнал в лабораторията!\n19 нива: Фърб и Агент П срещу\nТранспорт-инаторите на Дуфеншмирц.",15,Color.WHITE));
        l.addView(btn("▶ ИГРАЙ",new Runnable(){public void run(){ startGame(prefs.firstUnfinished()); }}));
        l.addView(btn("🗺 ИЗБОР НА НИВО  🏆 "+prefs.totalTrophies()+"/"+(Level.LEVEL_COUNT*3),
            new Runnable(){public void run(){ showLevels(); }}));
        l.addView(btn("🆕 НОВА ИГРА",new Runnable(){public void run(){
            prefs.clearSave(); startGame(0); }}));
        l.addView(btn("⚙ НАСТРОЙКИ",new Runnable(){public void run(){ showSettings(); }}));
        l.addView(btn("🕹 УПРАВЛЕНИЕ",new Runnable(){public void run(){ showControls(); }}));
        l.addView(btn("ℹ ЗА ИГРАТА",new Runnable(){public void run(){ showAbout(); }}));
        ScrollView sv=new ScrollView(this); sv.addView(l); setContentView(sv);
    }
    private void showControls(){
        LinearLayout l=root();
        l.addView(title("🕹 Управление",26,Color.rgb(140,255,160)));
        l.addView(title(
            "Ляв джойстик — движение във всички посоки.\n"+
            "Избутай го докрай, за да тичаш бързо.\n"+
            "В настройките има и танково управление:\n"+
            "ляво/дясно върти героя, нагоре е напред.\n\n"+
            "Плъзни дясната страна на екрана — камера\n"+
            "(режим Свободна). Режим Оригинална следва\n"+
            "автоматично зад героя, както през 2010 г.\n"+
            "Два пръста — приближаване/отдалечаване.\n\n"+
            "⬆ СКОК — Фърб скача двойно (ракетни ботуши),\n"+
            "Агент П се плъзга с планер, ако задържиш СКОК\n"+
            "👊 АТАКА — Фърб с бутало, Агент П с лапи\n"+
            "✋ ДЕЙСТВИЕ — монитори, ключове, конзоли\n\n"+
            "🧲 магнит · ⚡ неуязвимост · 🛑 стоп на роботите\n"+
            "💿 Търси скритото CD във всяко ниво!\n\n"+
            "Всичко работи едновременно с няколко пръста!",16,Color.WHITE));
        l.addView(btn("⬅ НАЗАД",new Runnable(){public void run(){ showMenu(); }}));
        ScrollView sv=new ScrollView(this); sv.addView(l); setContentView(sv);
    }
    private void showAbout(){
        LinearLayout l=root();
        l.addView(title("ℹ За играта",26,Color.rgb(140,255,160)));
        l.addView(title(
            "Фен римейк, вдъхновен от 3D играта\n"+
            "„The Transport-inators of Doooom“ (2010).\n\n"+
            "19 нива като в оригинала от 2010 г.:\n"+
            "обучение + 9 нива с Фърб + 9 с Агент П.\n"+
            "Конвейерни ленти, кубове, портали,\n"+
            "замразяващи лъчи и Хокей-инаторът.\n"+
            "3 трофея на ниво: колела, CD и време.\n\n"+
            "Направена специално за Teodor. 💚\n"+
            "Чист Java + OpenGL ES, без двигател.",16,Color.WHITE));
        l.addView(btn("⬅ НАЗАД",new Runnable(){public void run(){ showMenu(); }}));
        ScrollView sv=new ScrollView(this); sv.addView(l); setContentView(sv);
    }
    private void cycleBtn(LinearLayout l,final String label,final String[] opts,
                          final java.util.function.IntSupplier get,
                          final java.util.function.IntConsumer set){
        final Button b=btn("",null);
        final Runnable refresh=new Runnable(){public void run(){
            b.setText(label+": "+opts[get.getAsInt()]); }};
        refresh.run();
        b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            set.accept((get.getAsInt()+1)%opts.length); refresh.run(); }});
        l.addView(b);
    }
    private void slider(LinearLayout l,String label,float min,float max,
                        final java.util.function.DoubleSupplier get,
                        final java.util.function.DoubleConsumer set){
        final TextView t=title(label,15,Color.WHITE); l.addView(t);
        SeekBar sb=new SeekBar(this); sb.setMax(100);
        sb.setProgress((int)((get.getAsDouble()-min)/(max-min)*100));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int pr,boolean user){
                if(user) set.accept(min+(max-min)*pr/100.0); }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        l.addView(sb);
    }
    private void showSettings(){
        LinearLayout l=root();
        l.addView(title("⚙ Настройки",26,Color.rgb(140,255,160)));
        cycleBtn(l,"Графика",new String[]{"Ниска","Средна","Висока"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.graphics();}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("gfx",v);}});
        cycleBtn(l,"Кадри в секунда",new String[]{"30","45","60"},
            new java.util.function.IntSupplier(){public int getAsInt(){
                return prefs.fpsCap()==30?0:prefs.fpsCap()==45?1:2;}},
            new java.util.function.IntConsumer(){public void accept(int v){
                prefs.put("fps",v==0?30:v==1?45:60);}});
        cycleBtn(l,"Камера",new String[]{"Свободна","Оригинална"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.camMode();}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("camMode",v);}});
        cycleBtn(l,"Танково управление",new String[]{"Изключено","Включено"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.tankControls()?1:0;}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("tank",v==1);}});
        cycleBtn(l,"Обръщане камера X",new String[]{"Не","Да"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.camInvertX()?1:0;}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("camInvX",v==1);}});
        cycleBtn(l,"Обръщане камера Y",new String[]{"Не","Да"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.camInvertY()?1:0;}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("camInvY",v==1);}});
        cycleBtn(l,"Качество на ефектите",new String[]{"Ниско","Средно","Високо"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.fxQuality();}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("fxQ",v);}});
        cycleBtn(l,"Субтитри / диалог",new String[]{"Изключени","Включени"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.subtitles()?1:0;}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("subs",v==1);}});
        cycleBtn(l,"Разтърсване на екрана",new String[]{"Изключено","Включено"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.screenShake()?1:0;}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("shake",v==1);}});
        cycleBtn(l,"🎄 Празничен режим",new String[]{"Изключен","Включен"},
            new java.util.function.IntSupplier(){public int getAsInt(){return prefs.holiday()?1:0;}},
            new java.util.function.IntConsumer(){public void accept(int v){prefs.put("holiday",v==1);}});
        slider(l,"Чувствителност на камерата",0.4f,2.0f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.camSens();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("camSens",(float)v);}});
        slider(l,"Дистанция на камерата",4.5f,13f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.camDist();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("camDist",(float)v);}});
        slider(l,"Размер на бутоните",0.7f,1.4f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.btnSize();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("btnSize",(float)v);}});
        slider(l,"Прозрачност на бутоните",0.35f,1f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.btnAlpha();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("btnAlpha",(float)v);}});
        slider(l,"Мъртва зона на джойстика",0.02f,0.4f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.joyDeadzone();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("joyDead",(float)v);}});
        slider(l,"Чувствителност на джойстика",0.6f,1.5f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.joySens();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("joySens",(float)v);}});
        slider(l,"Общ звук",0f,1f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.volMaster();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("volM",(float)v);}});
        slider(l,"Музика / фон",0f,1f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.volMusic();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("volMu",(float)v);}});
        slider(l,"Ефекти",0f,1f,
            new java.util.function.DoubleSupplier(){public double getAsDouble(){return prefs.volFx();}},
            new java.util.function.DoubleConsumer(){public void accept(double v){prefs.put("volFx",(float)v);}});
        l.addView(btn("⬅ НАЗАД",new Runnable(){public void run(){
            if(getIntent().getBooleanExtra("settings",false)) finish(); else showMenu(); }}));
        ScrollView sv=new ScrollView(this); sv.addView(l); setContentView(sv);
    }
    @Override public void onBackPressed(){ showMenu(); }
}
