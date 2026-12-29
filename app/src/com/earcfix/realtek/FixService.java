package com.earcfix.realtek;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;
import android.util.Log;

/**
 * Re-sends the soundbar's audio capability list to the TV audio HAL while eARC is active.
 * Based on Alexa-RR/tcl-earc-atmos-fix (MIT).
 */
public class FixService extends Service {
    static final String TAG = "TclEarcFix";
    static final long[] BURST = {1500, 4000, 8000, 15000, 30000};
    static final long PERIOD = 20000;
    static volatile String status = "starting";
    static volatile int count = 0;

    Handler h;
    AudioManager am;

    final Runnable periodic = new Runnable() { public void run() { tryApply("periodic"); h.postDelayed(this, PERIOD); } };

    final AudioDeviceCallback cb = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] ds) {
            for (AudioDeviceInfo d : ds)
                if (d.isSink() && (d.getType() == AudioDeviceInfo.TYPE_HDMI_EARC || d.getType() == AudioDeviceInfo.TYPE_HDMI_ARC)) { burst("device-added"); return; }
        }
    };

    final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { burst(i.getAction()); }
    };

    @Override public void onCreate() {
        super.onCreate();
        h = new Handler(Looper.getMainLooper());
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("fix", "eARC fix", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "fix").setContentTitle(Config.localized(this).getString(R.string.notif))
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        am.registerAudioDeviceCallback(cb, h);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction("android.media.action.HDMI_AUDIO_PLUG");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(screen, f);
        burst("start");
        h.postDelayed(periodic, PERIOD);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "apply".equals(i.getAction())) tryApply("manual");
        return START_STICKY;
    }

    void burst(final String why) {
        Log.i(TAG, "trigger " + why);
        for (long d : BURST) h.postDelayed(new Runnable() { public void run() { tryApply(why); } }, d);
    }

    boolean earcActive() {
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
            if (d.getType() == AudioDeviceInfo.TYPE_HDMI_EARC) return true;
        return false;
    }

    void tryApply(String why) {
        if (!Config.enabled(this)) { status = "paused"; return; }
        if (!earcActive()) { status = "eARC output not present (" + why + ")"; return; }
        try {
            String kvp = Config.kvp(this);
            am.setParameters(kvp);
            count++;
            status = "applied (" + why + ") #" + count;
            if (!"periodic".equals(why)) Log.i(TAG, status + " " + kvp);
        } catch (Throwable t) {
            status = "error: " + t;
            Log.e(TAG, "apply failed", t);
        }
    }

    @Override public void onDestroy() {
        am.unregisterAudioDeviceCallback(cb);
        unregisterReceiver(screen);
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    static void start(Context c) { c.startForegroundService(new Intent(c, FixService.class)); }
    static void applyNow(Context c) { c.startService(new Intent(c, FixService.class).setAction("apply")); }
}
