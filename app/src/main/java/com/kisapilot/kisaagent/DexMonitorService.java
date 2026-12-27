package com.kisapilot.kisaagent;

import android.app.*;
import android.content.*;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import androidx.core.app.NotificationCompat;

public final class DexMonitorService extends Service implements DisplayManager.DisplayListener {
    private static final String CHANNEL = "dex_monitor";
    private static final String NAME = "displayName", HOST = "host";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final DexSession session = new DexSession();
    private DisplayManager displays;
    private final BroadcastReceiver unlock = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { schedule(); }
    };

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(CHANNEL, MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return prefs(c).contains(NAME) && prefs(c).contains(HOST) && Settings.canDrawOverlays(c);
    }

    static void enable(Context c, String display, String host) {
        prefs(c).edit().putString(NAME, display).putString(HOST, DeviceAddress.normalize(host)).apply();
        if (!restore(c)) {
            disable(c);
            android.widget.Toast.makeText(c, "DeX 연결 감시를 시작할 수 없습니다.", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    static void disable(Context c) {
        prefs(c).edit().clear().apply();
        c.stopService(new Intent(c, DexMonitorService.class));
        DeviceTestPageActivity.closeAutomatic();
    }

    static boolean restore(Context c) {
        if (!enabled(c)) return false;
        try {
            return c.startForegroundService(new Intent(c, DexMonitorService.class)) != null;
        } catch (RuntimeException e) {
            Log.w("DeX", "Start the agent to resume monitoring", e);
            return false;
        }
    }

    public static final class Restore extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                    || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) restore(context);
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "DeX 자동 실행", NotificationManager.IMPORTANCE_LOW));
        PendingIntent settings = PendingIntent.getActivity(this, 0, new Intent(this, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE);
        startForeground(7214, new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("DeX 자동 실행")
                .setContentText("등록된 화면 연결 감지 중 · 눌러서 설정").setContentIntent(settings)
                .setOngoing(true).build());
        displays = getSystemService(DisplayManager.class);
        displays.registerDisplayListener(this, main);
        androidx.core.content.ContextCompat.registerReceiver(this, unlock,
                new IntentFilter(Intent.ACTION_USER_PRESENT), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!enabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        schedule();
        return START_STICKY;
    }

    private boolean scheduled;
    private final Runnable check = () -> {
        scheduled = false;
        if (!enabled(this)) {
            stopSelf();
            return;
        }
        Display d = DrivingWindows.external(this, prefs(this).getString(NAME, ""));
        if (d == null) return;
        int id = d.getDisplayId();
        if (!session.ready(id, d.getState() == Display.STATE_ON,
                !getSystemService(KeyguardManager.class).isKeyguardLocked())) return;
        if (DrivingWindows.open(this, d, prefs(this).getString(HOST, ""), true)) session.launched(id);
    };

    private void schedule() {
        // Display mode updates can arrive continuously during wireless negotiation.
        if (!scheduled) {
            scheduled = true;
            main.postDelayed(check, 1100);
        }
    }

    @Override public void onDisplayAdded(int id) {
        if (id != Display.DEFAULT_DISPLAY) schedule();
    }
    @Override public void onDisplayChanged(int id) { if (id != Display.DEFAULT_DISPLAY) schedule(); }
    @Override public void onDisplayRemoved(int id) {
        session.removed(id);
        DeviceTestPageActivity.closeDisplay(id);
        schedule();
    }

    @Override public void onDestroy() {
        displays.unregisterDisplayListener(this);
        unregisterReceiver(unlock);
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
