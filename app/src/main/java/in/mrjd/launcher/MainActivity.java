package in.mrjd.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<ResolveInfo> all = new ArrayList<>();
    private final List<ResolveInfo> shown = new ArrayList<>();
    private BaseAdapter adapter;
    private EditText search;
    private SharedPreferences prefs;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable glass(int radius) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x66FFFFFF, 0x22FFFFFF, 0x44FFFFFF});
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), 0x88FFFFFF);
        return g;
    }

    private TextClock clock(String format, int size) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(format);
        c.setFormat24Hour(format);
        c.setTextSize(size);
        c.setTextColor(Color.WHITE);
        c.setGravity(Gravity.CENTER);
        c.setShadowLayer(12, 0, 4, 0x99000000);
        return c;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("mrjd", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setFocusableInTouchMode(true);
        root.setPadding(dp(14), dp(20), dp(14), dp(14));

        TextClock time = clock("h:mm", 72);
        time.setOnClickListener(v -> startActivity(
                Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")));
        time.setOnLongClickListener(v -> {
            prefs.edit().remove("hidden").apply();
            loadApps();
            return true;
        });

        search = new EditText(this);
        search.setHint("Search apps");
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xCCFFFFFF);
        search.setBackground(glass(24));
        search.setPadding(dp(20), dp(12), dp(20), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            public void afterTextChanged(Editable e) {}
        });

        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(18));
        grid.setBackground(glass(30));
        grid.setPadding(dp(6), dp(18), dp(6), dp(18));

        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int p) { return shown.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int p, View old, ViewGroup parent) {
                LinearLayout cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);

                ImageView icon = new ImageView(MainActivity.this);
                icon.setImageDrawable(shown.get(p).loadIcon(getPackageManager()));
                icon.setOutlineProvider(new ViewOutlineProvider() {
                    public void getOutline(View v, Outline o) {
                        o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(16));
                    }
                });
                icon.setClipToOutline(true);

                TextView name = new TextView(MainActivity.this);
                name.setText(shown.get(p).loadLabel(getPackageManager()));
                name.setTextColor(Color.WHITE);
                name.setTextSize(12);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setGravity(Gravity.CENTER);
                name.setShadowLayer(8, 0, 2, 0xCC000000);

                cell.addView(icon, new LinearLayout.LayoutParams(dp(54), dp(54)));
                cell.addView(name, new LinearLayout.LayoutParams(-1, -2));
                return cell;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(
                    shown.get(pos).activityInfo.packageName);
            if (i != null) startActivity(i);
        });
        grid.setOnItemLongClickListener((p, v, pos, id) -> {
            Set<String> hidden = new HashSet<>(prefs.getStringSet("hidden", new HashSet<>()));
            hidden.add(shown.get(pos).activityInfo.packageName);
            prefs.edit().putStringSet("hidden", hidden).apply();
            loadApps();
            return true;
        });

        root.addView(time);
                TextClock date = clock("EEEE, d MMMM  ▼", 16);
        date.setPadding(dp(20), dp(8), dp(20), dp(8));
        date.setOnClickListener(v -> Panel.show(this));
        root.addView(date);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(0, dp(16), 0, dp(12));
        root.addView(search, sp);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        search.setText("");
        loadApps();
    }

    private void loadApps() {
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = getPackageManager().queryIntentActivities(main, 0);
        found.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        Set<String> hidden = prefs.getStringSet("hidden", new HashSet<>());
        all.clear();
        for (ResolveInfo r : found) {
            String pkg = r.activityInfo.packageName;
            if (!hidden.contains(pkg) && !pkg.equals(getPackageName())) all.add(r);
        }
        filter();
    }

    private void filter() {
        String q = search.getText().toString().toLowerCase();
        shown.clear();
        for (ResolveInfo r : all) {
            if (r.loadLabel(getPackageManager()).toString().toLowerCase().contains(q)) shown.add(r);
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onBackPressed() {
        search.setText("");
    }
}
