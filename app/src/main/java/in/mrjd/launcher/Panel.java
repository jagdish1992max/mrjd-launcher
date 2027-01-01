package in.mrjd.launcher;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.hardware.camera2.CameraManager;
import android.os.*;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.*;
import android.widget.*;

public class Panel {
    private static boolean torch;

    static void show(Activity a) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 40, 40, 40);
        box.setBackground(glass(0xCC30343C));

        int battery = ((BatteryManager) a.getSystemService(Context.BATTERY_SERVICE))
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        box.addView(text(a, "Battery " + battery + "%", 18));

        LinearLayout row = new LinearLayout(a);
        button(a, row, "WiFi", v -> a.startActivity(new Intent(Settings.Panel.ACTION_WIFI)));
        button(a, row, "BT", v -> a.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        button(a, row, "Torch", v -> {
            try {
                CameraManager c = (CameraManager) a.getSystemService(Context.CAMERA_SERVICE);
                c.setTorchMode(c.getCameraIdList()[0], !torch);
                torch = !torch;
            } catch (Exception e) {
                Toast.makeText(a, "Torch nahi chala", Toast.LENGTH_SHORT).show();
            }
        });
        button(a, row, "Settings", v -> a.startActivity(new Intent(Settings.ACTION_SETTINGS)));
        box.addView(row);

        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        NotifService s = NotifService.instance;
        if (s == null) {
            TextView allow = text(a, "Tap: Notification access allow karo", 15);
            allow.setOnClickListener(v -> a.startActivity(
                    new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            list.addView(allow);
        } else {
            for (StatusBarNotification n : s.getActiveNotifications()) {
                Bundle x = n.getNotification().extras;
                CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence body = x.getCharSequence(Notification.EXTRA_TEXT);
                if (title == null) continue;
                TextView card = text(a, title + (body == null ? "" : "\n" + body), 14);
                card.setMaxLines(3);
                card.setBackground(glass(0x33FFFFFF));
                card.setOnClickListener(v -> {
                    open(a, n.getNotification().contentIntent);
                    d.dismiss();
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.topMargin = 16;
                list.addView(card, p);
            }
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(list);
        box.addView(scroll);

        d.setContentView(box);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.TOP);
        if (Build.VERSION.SDK_INT >= 31) {
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            w.getAttributes().setBlurBehindRadius(60);
        }
        d.show();
        w.setLayout(-1, -2);
    }

    private static void open(Activity a, PendingIntent pi) {
        if (pi == null) return;
        try {
            Bundle options = null;
            if (Build.VERSION.SDK_INT >= 34) {
                options = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                        .toBundle();
            }
            pi.send(a, 0, null, null, null, null, options);
        } catch (PendingIntent.CanceledException e) {
            Toast.makeText(a, "Open nahi hua", Toast.LENGTH_SHORT).show();
        }
    }

    private static GradientDrawable glass(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(60);
        g.setStroke(2, 0x88FFFFFF);
        return g;
    }

    private static TextView text(Context c, String s, int size) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setPadding(28, 24, 28, 24);
        return t;
    }

    private static void button(Context c, LinearLayout row, String label, View.OnClickListener l) {
        TextView t = text(c, label, 13);
        t.setGravity(Gravity.CENTER);
        t.setBackground(glass(0x33FFFFFF));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(6, 12, 6, 12);
        row.addView(t, p);
    }
}
