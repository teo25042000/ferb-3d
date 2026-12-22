package com.teodor.ferb3d;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import java.util.Random;

/** Процедурни оригинални звуци (без семпли от сериала). */
public class Sound {
    private final Prefs prefs;
    private AudioTrack ambient;
    private int ambientTrack=-99;
    private final Random rnd=new Random(42);
    public Sound(Prefs p){ prefs=p; }

    private void play(float[] pcm){
        float v=prefs.volMaster()*prefs.volFx();
        if(v<=0.01f) return;
        try{
            int sr=22050;
            short[] buf=new short[pcm.length];
            for(int i=0;i<pcm.length;i++){
                float s=Math.max(-1f,Math.min(1f,pcm[i]*v));
                buf[i]=(short)(s*32767);
            }
            AudioTrack t=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(buf.length*2)
                .setTransferMode(AudioTrack.MODE_STATIC).build();
            t.write(buf,0,buf.length);
            t.setNotificationMarkerPosition(buf.length);
            t.setPlaybackPositionUpdateListener(new AudioTrack.OnPlaybackPositionUpdateListener(){
                public void onMarkerReached(AudioTrack tr){ tr.release(); }
                public void onPeriodicNotification(AudioTrack tr){}
            });
            t.play();
        }catch(Exception ignored){}
    }
    private float[] tone(double dur,double f0,double f1,double vol,int shape){
        int sr=22050,n=(int)(dur*sr); float[] a=new float[n]; double ph=0;
        for(int i=0;i<n;i++){
            double t=(double)i/n, f=f0+(f1-f0)*t; ph+=2*Math.PI*f/sr;
            double s = shape==0? Math.sin(ph) : shape==1? Math.signum(Math.sin(ph))*0.6
                     : shape==2? (rnd.nextDouble()*2-1) : Math.sin(ph)+0.4*Math.sin(2*ph);
            double env=Math.min(1,i/(0.01*sr))*(1-t)*(1-t);
            a[i]=(float)(s*vol*env);
        }
        return a;
    }
    public void step(){ play(tone(0.07,140,80,0.25,2)); }
    public void jump(){ play(tone(0.22,300,720,0.5,0)); }
    public void land(){ play(tone(0.14,160,60,0.6,2)); }
    public void hit(){ play(tone(0.12,220,90,0.7,2)); }
    public void hurt(){ play(tone(0.25,500,180,0.6,1)); }
    public void special(){ play(tone(0.5,200,1400,0.6,3)); }
    public void teleport(){ play(tone(0.45,1200,200,0.55,0)); }
    public void pickup(){ play(tone(0.18,880,1320,0.5,0)); }
    public void door(){ play(tone(0.5,90,60,0.7,2)); }
    public void machine(){ play(tone(0.4,440,880,0.45,3)); }
    public void lever(){ play(tone(0.15,600,300,0.5,1)); }
    public void robotDie(){ play(tone(0.6,900,80,0.65,1)); }
    public void shoot(){ play(tone(0.16,1500,500,0.4,1)); }
    public void rocket(){ play(tone(0.35,180,900,0.55,2)); }
    public void powerup(){ play(tone(0.45,660,1320,0.55,3)); }
    public void freeze(){ play(tone(0.5,1800,2400,0.45,0)); }
    public void victory(){ play(tone(0.9,523,1046,0.55,3)); }

    /** Оригинални chiptune луупове по групи нива (без авторска музика).
     *  track: 0 обучение,1 Фърб 1-3,2 Фърб 4-6,3 Фърб 7-9,
     *         4 Пери 1-3,5 Пери 4-6,6 Пери 7-9,7 неуязвимост (бърз/ярък) */
    public void musicFor(int levelIndex,int hero,boolean invincible){
        int num=levelIndex==0?0:(levelIndex+1)/2;
        int track=invincible?7:levelIndex==0?0:hero==0?(num<=3?1:num<=6?2:3):(num<=3?4:num<=6?5:6);
        if(track!=ambientTrack){ stopAmbient(); ambientTrack=track; startAmbient(); }
    }
    public void startAmbient(){
        if(ambient!=null) return;
        try{
            int track=Math.max(0,ambientTrack);
            int sr=22050,n=sr*8; short[] buf=new short[n];
            float v=prefs.volMaster()*prefs.volMusic()*0.5f;
            double[] roots={220,262,294,330,196,247,277,392};
            double root=roots[track%roots.length];
            int[] scale={0,2,4,7,9,12,14,16};
            int[] pat={0,2,4,5,4,2,1,2, 0,2,4,7,5,4,2,1,
                       0,2,4,5,7,5,4,2, 4,2,1,2,0,-1,0,0};
            double bpm=track==7?172:track<4?132:118;
            double step=60.0/bpm/2; // осмина нота
            Random nr=new Random(100+track*37);
            for(int i=0;i<n;i++){
                double t=(double)i/sr;
                int si=(int)(t/step)%pat.length;
                double f=root*Math.pow(2,scale[Math.max(0,pat[si])%scale.length]/12.0);
                double ph=t/step-Math.floor(t/step);
                double env=Math.min(1,ph*8)*(1-ph*0.75);
                double s=0.30*Math.signum(Math.sin(2*Math.PI*f*t))*env
                        +0.16*Math.sin(2*Math.PI*f*2*t)*env;
                if(si%2==0) s+=0.22*Math.sin(2*Math.PI*root/2*t)*(1-ph);
                if(si%4==2) s+=0.06*(nr.nextDouble()*2-1);
                s+=0.10*Math.sin(2*Math.PI*55*t); // лабораторен фон
                buf[i]=(short)(Math.max(-1,Math.min(1,s*v))*32767);
            }
            ambient=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(buf.length*2)
                .setTransferMode(AudioTrack.MODE_STATIC).build();
            ambient.write(buf,0,buf.length);
            ambient.setLoopPoints(0,buf.length,-1);
            ambient.play();
        }catch(Exception ignored){}
    }
    public void stopAmbient(){
        if(ambient!=null){ try{ambient.stop();ambient.release();}catch(Exception ignored){} ambient=null; }
    }
    public int currentTrack(){ return ambientTrack; }
}
