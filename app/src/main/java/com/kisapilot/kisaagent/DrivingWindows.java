package com.kisapilot.kisaagent;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.util.Log;
import android.view.Display;
import android.widget.Toast;

final class DrivingWindows {
    private DrivingWindows() {}

    static Display external(Context context, String name) {
        Display found = null;
        DisplayManager manager = context.getSystemService(DisplayManager.class);
        for (Display d : manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (!DexSession.eligible(d.getDisplayId(), d.isValid(), (d.getFlags() & Display.FLAG_PRIVATE) != 0,
                    d.getName(), name)) continue;
            if (found != null) return null;
            found = d;
        }
        return found;
    }

    @SuppressWarnings("deprecation")
    static void manual(Activity activity, String ip) {
        Display d = activity.getWindowManager().getDefaultDisplay();
        if (d.getDisplayId() == Display.DEFAULT_DISPLAY) d = external(activity, null);
        if (d == null) {
            activity.startActivity(new Intent(activity, DeviceTestPageActivity.class).putExtra("driveMonitor", true));
        } else if (!open(activity, d, ip, false)) {
            Toast.makeText(activity, "DeX 화면을 확인하세요.", Toast.LENGTH_LONG).show();
        }
    }

    @SuppressWarnings("deprecation")
    static boolean open(Context context, Display d, String ip, boolean automatic) {
        if (!d.isValid() || d.getDisplayId() == Display.DEFAULT_DISPLAY) return false;
        int id = d.getDisplayId();
        if (DeviceTestPageActivity.showExisting(id)) return true;
        Point size = new Point();
        d.getRealSize(size);
        if (size.x <= 0 || size.y <= 0) return false;
        Intent map = context.getPackageManager().getLaunchIntentForPackage("com.skt.tmap.ku");
        int split = map == null ? 0 : DexSession.split(size.x, size.y);
        if (split > 0) {
            try {
                context.startActivity(map.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        ActivityOptions.makeBasic().setLaunchDisplayId(id)
                                .setLaunchBounds(new Rect(0, 0, split, size.y)).toBundle());
            } catch (RuntimeException e) {
                Log.w("DeX", "Cannot start TMAP", e);
                split = 0;
            }
        }
        Intent road = new Intent(context, DeviceTestPageActivity.class)
                .putExtra("driveMonitor", true).putExtra("displayId", id)
                .putExtra("monitorHost", ip).putExtra("automatic", automatic)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        try {
            context.startActivity(road, ActivityOptions.makeBasic().setLaunchDisplayId(id)
                    .setLaunchBounds(new Rect(split, 0, size.x, size.y)).toBundle());
            return true;
        } catch (RuntimeException e) {
            Log.w("DeX", "Cannot open monitor", e);
            return false;
        }
    }
}
