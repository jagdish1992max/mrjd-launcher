package in.mrjd.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<ResolveInfo> apps = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("mrjd", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(40, 40, 40, 40);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(64);
        clock.setTextColor(Color.WHITE);
        clock.setGravity(Gravity.CENTER);
        clock.setOnClickListener(v -> startActivity(
                Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")));
        clock.setOnLongClickListener(v -> {
            prefs.edit().remove("hidden").apply();
            loadApps();
            return true;
        });

        ListView list = new ListView(this);
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0x33FFFFFF);
        glass.setCornerRadius(60);
        glass.setStroke(2, 0x66FFFFFF);
        list.setBackground(glass);

        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, names) {
            @Override
            public View getView(int pos, View old, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, old, parent);
                t.setTextColor(Color.WHITE);
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            String pkg = apps.get(pos).activityInfo.packageName;
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) startActivity(i);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            Set<String> hidden = new HashSet<>(prefs.getStringSet("hidden", new HashSet<>()));
            hidden.add(apps.get(pos).activityInfo.packageName);
            prefs.edit().putStringSet("hidden", hidden).apply();
            loadApps();
            return true;
        });

        root.addView(clock);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
    }

    private void loadApps() {
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = getPackageManager().queryIntentActivities(main, 0);
        found.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        Set<String> hidden = prefs.getStringSet("hidden", new HashSet<>());
        apps.clear();
        names.clear();
        for (ResolveInfo r : found) {
            String pkg = r.activityInfo.packageName;
            if (hidden.contains(pkg) || pkg.equals(getPackageName())) continue;
            apps.add(r);
            names.add(r.loadLabel(getPackageManager()).toString());
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onBackPressed() { }
}
