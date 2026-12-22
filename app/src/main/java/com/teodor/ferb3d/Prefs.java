package com.teodor.ferb3d;
import android.content.Context;
import android.content.SharedPreferences;

/** Настройки + прогрес по нива/трофеи (локално). */
public class Prefs {
    public final SharedPreferences sp;
    public Prefs(Context c){ sp=c.getSharedPreferences("ferb3d",Context.MODE_PRIVATE); }
    public int graphics(){ return sp.getInt("gfx",2); }
    public int fpsCap(){ return sp.getInt("fps",60); }
    public float camSens(){ return sp.getFloat("camSens",1f); }
    public float camDist(){ return sp.getFloat("camDist",9.0f); }
    public boolean camInvert(){ return sp.getBoolean("camInv",false); }
    public float btnSize(){ return sp.getFloat("btnSize",1f); }
    public float btnAlpha(){ return sp.getFloat("btnAlpha",0.75f); }
    public float joySens(){ return sp.getFloat("joySens",1f); }
    public float volMaster(){ return sp.getFloat("volM",0.9f); }
    public float volMusic(){ return sp.getFloat("volMu",0.5f); }
    public float volFx(){ return sp.getFloat("volFx",0.9f); }
    public boolean holiday(){ return sp.getBoolean("holiday",false); }
    // v2.2 настройки (всички се пазят локално)
    public int camMode(){ return sp.getInt("camMode",0); } // 0 Свободна, 1 Оригинална
    public boolean tankControls(){ return sp.getBoolean("tank",false); }
    public boolean camInvertX(){ return sp.getBoolean("camInvX",camInvert()); }
    public boolean camInvertY(){ return sp.getBoolean("camInvY",camInvert()); }
    public float joyDeadzone(){ return sp.getFloat("joyDead",0.12f); }
    public boolean subtitles(){ return sp.getBoolean("subs",true); }
    public boolean screenShake(){ return sp.getBoolean("shake",true); }
    public int fxQuality(){ return sp.getInt("fxQ",graphics()); } // 0 ниска 1 средна 2 висока
    public boolean tutorialSeen(){ return sp.getBoolean("tut2",false); }
    public void setTutorialSeen(){ sp.edit().putBoolean("tut2",true).apply(); }
    public void put(String k,int v){ sp.edit().putInt(k,v).apply(); }
    public void put(String k,float v){ sp.edit().putFloat(k,v).apply(); }
    public void put(String k,boolean v){ sp.edit().putBoolean(k,v).apply(); }
    // прогрес v2
    public int unlocked(){ return sp.getInt("unlocked2",0); }
    public int trophies(int lvl){ return sp.getInt("troph"+lvl,0); }
    public float bestTime(int lvl){ return sp.getFloat("best"+lvl,0); }
    public boolean levelDone(int lvl){ return sp.getBoolean("done"+lvl,false); }
    /** Като оригинала: за всяка двойка нива първо избираш страна —
     *  Фърб или Агент П — и двете трябва да се завършат за напредък. */
    public boolean isUnlocked(int lvl){
        if(lvl<=0) return true;
        int pair=(lvl-1)/2; // 0..8
        if(pair==0) return levelDone(0)||unlocked()>=1;
        int prevF=2*pair-1, prevP=2*pair; // предишна двойка
        return (levelDone(prevF)&&levelDone(prevP))||unlocked()>=2*pair+1;
    }
    public int firstUnfinished(){
        for(int i=0;i<Level.LEVEL_COUNT;i++)
            if(isUnlocked(i)&&!levelDone(i)) return i;
        return Level.LEVEL_COUNT-1;
    }
    public void saveLevelResult(int lvl,int trophies,float time){
        SharedPreferences.Editor e=sp.edit();
        e.putBoolean("done"+lvl,true);
        e.putInt("troph"+lvl,trophies(lvl)|trophies);
        float b=bestTime(lvl);
        if(b<=0||time<b) e.putFloat("best"+lvl,time);
        int un=unlocked();
        if(lvl+1>un&&lvl+1<Level.LEVEL_COUNT) e.putInt("unlocked2",lvl+1);
        e.putBoolean("hasSave",true);
        e.apply();
    }
    public boolean hasSave(){ return unlocked()>0||levelDone(0); }
    public void clearSave(){
        SharedPreferences.Editor e=sp.edit();
        e.remove("unlocked2").remove("hasSave");
        for(int i=0;i<Level.LEVEL_COUNT;i++){
            e.remove("troph"+i).remove("best"+i).remove("done"+i);
        }
        e.apply();
    }
    public int totalTrophies(){
        int t=0;
        for(int i=0;i<Level.LEVEL_COUNT;i++){
            int m=trophies(i);
            t+=((m&1)!=0?1:0)+((m&2)!=0?1:0)+(((m&4)!=0||(m&8)!=0)?1:0);
        }
        return t;
    }
}
