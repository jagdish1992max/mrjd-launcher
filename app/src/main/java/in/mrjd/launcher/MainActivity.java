package in.mrjd.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<ResolveInfo> all = new ArrayList<>();
    private final List<ResolveInfo> shown = new ArrayList<>();
    private BaseAdapter adapter;
    private EditText search;
    private LinearLayout home, drawer, dock;
    private SharedPreferences prefs;
    private GridLayout homeGrid;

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

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(8, 0, 2, 0xCC000000);
        return t;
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

    private String pkg(ResolveInfo r) {
        return r.activityInfo.packageName;
    }

    private void launch(String p) {
        Intent i = getPackageManager().getLaunchIntentForPackage(p);
        if (i != null) startActivity(i);
    }

    private List<ResolveInfo> installed() {
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        return getPackageManager().queryIntentActivities(main, 0);
    }

    private View cell(ResolveInfo r, boolean label) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(r.loadIcon(getPackageManager()));
        c.addView(icon, new LinearLayout.LayoutParams(dp(54), dp(54)));
        if (label) {
            TextView name = text(r.loadLabel(getPackageManager()).toString(), 12);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            c.addView(name, new LinearLayout.LayoutParams(-1, -2));
        }
        return c;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("mrjd", MODE_PRIVATE);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);

        home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setFitsSystemWindows(true);
        home.setPadding(dp(14), dp(40), dp(14), dp(14));
        home.addView(clock("h:mm", 72));
        home.addView(clock("EEEE, d MMMM", 16));
        homeGrid = new GridLayout(this);
        homeGrid.setColumnCount(4);
        homeGrid.setPadding(0, dp(24), 0, 0);
        home.addView(homeGrid, new LinearLayout.LayoutParams(-1, 0, 1));
        home.addView(text("︿", 18));

        dock = new LinearLayout(this);
        dock.setBackground(glass(32));
        dock.setPadding(dp(8), dp(14), dp(8), dp(14));
        home.addView(dock, new LinearLayout.LayoutParams(-1, -2));

        GestureDetector swipe = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (vy < -800) openDrawer(true);
                else if (vy > 800) Panel.show(MainActivity.this);
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"));
            }
        });
        home.setOnTouchListener((v, e) -> {
            swipe.onTouchEvent(e);
            return true;
        });

        drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setFitsSystemWindows(true);
        drawer.setFocusableInTouchMode(true);
        drawer.setBackgroundColor(0x99000000);
        drawer.setPadding(dp(14), dp(16), dp(14), dp(8));
        drawer.setVisibility(View.GONE);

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
        grid.setPadding(0, dp(18), 0, dp(18));
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int p) { return shown.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int p, View old, ViewGroup parent) {
                return cell(shown.get(p), true);
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> launch(pkg(shown.get(pos))));
        grid.setOnItemLongClickListener((p, v, pos, id) -> {
            menu(v, pkg(shown.get(pos)));
            return true;
        });

        drawer.addView(search, new LinearLayout.LayoutParams(-1, -2));
        drawer.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout root = new FrameLayout(this);
        root.addView(home);
        root.addView(drawer);
        setContentView(root);
    }

    private void menu(View v, String p) {
        PopupMenu m = new PopupMenu(this, v);
        m.getMenu().add("Home pe add");
        m.getMenu().add("Dock mein add");
        m.getMenu().add("Hide");
        m.getMenu().add("App info");
        m.setOnMenuItemClickListener(item -> {
            String choice = item.getTitle().toString();
            if (choice.equals("Home pe add")) {
                List<String> h = homeList();
                if (!h.contains(p) && h.size() < 16) h.add(p);
                else Toast.makeText(this, "Already hai ya home full hai",
                        Toast.LENGTH_SHORT).show();
                saveHome(h);
            } else if (choice.equals("Dock mein add")) {
                List<String> d = dockList();
                if (!d.contains(p) && d.size() < 5) d.add(p);
                else Toast.makeText(this, "Already hai ya dock full hai",
                        Toast.LENGTH_SHORT).show();
                saveDock(d);
            } else if (choice.equals("Hide")) {
                Set<String> h = new HashSet<>(prefs.getStringSet("hidden", new HashSet<>()));
                h.add(p);
                prefs.edit().putStringSet("hidden", h).apply();
            } else {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + p)));
            }
            loadApps();
            return true;
        });
        m.show();
    }

    private void saveDock(List<String> d) {
        prefs.edit().putString("dock", String.join(",", d)).apply();
    }

    private List<String> dockList() {
        String saved = prefs.getString("dock", null);
        if (saved != null) {
            List<String> d = new ArrayList<>(Arrays.asList(saved.split(",")));
            d.remove("");
            return d;
        }
        Intent[] defaults = {
                new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                new Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        };
        List<String> d = new ArrayList<>();
        for (Intent i : defaults) {
            ResolveInfo r = getPackageManager().resolveActivity(i, 0);
            if (r != null && getPackageManager().getLaunchIntentForPackage(pkg(r)) != null) {
                d.add(pkg(r));
            }
        }
        return d;
    }

    private void loadDock() {
        dock.removeAllViews();
        List<ResolveInfo> found = installed();
        for (String p : dockList()) {
            for (ResolveInfo r : found) {
                if (!pkg(r).equals(p)) continue;
                View c = cell(r, false);
                c.setOnClickListener(v -> launch(p));
                c.setOnLongClickListener(v -> {
                    List<String> d = dockList();
                    d.remove(p);
                    saveDock(d);
                    loadDock();
                    return true;
                });
                dock.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
                break;
            }
        }
    }

    private List<String> homeList() {
        List<String> h = new ArrayList<>(
                Arrays.asList(prefs.getString("home", "").split(",")));
        h.remove("");
        return h;
    }

    private void saveHome(List<String> h) {
        prefs.edit().putString("home", String.join(",", h)).apply();
    }

    private void loadHome() {
        homeGrid.removeAllViews();
        List<ResolveInfo> found = installed();
        int width = (getResources().getDisplayMetrics().widthPixels - dp(28)) / 4;
        for (String p : homeList()) {
            for (ResolveInfo r : found) {
                if (!pkg(r).equals(p)) continue;
                View c = cell(r, true);
                c.setPadding(0, 0, 0, dp(18));
                c.setOnClickListener(v -> launch(p));
                c.setOnLongClickListener(v -> {
                    List<String> h = homeList();
                    h.remove(p);
                    saveHome(h);
                    loadHome();
                    return true;
                });
                homeGrid.addView(c, new ViewGroup.LayoutParams(width, -2));
                break;
            }
        }
    }

    private void openDrawer(boolean open) {
        search.setText("");
        drawer.setVisibility(open ? View.VISIBLE : View.GONE);
        home.setVisibility(open ? View.GONE : View.VISIBLE);
        if (open) drawer.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        openDrawer(false);
    }

    private void loadApps() {
        List<ResolveInfo> found = installed();
        found.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        Set<String> hidden = prefs.getStringSet("hidden", new HashSet<>());
        all.clear();
        for (ResolveInfo r : found) {
            if (!hidden.contains(pkg(r)) && !pkg(r).equals(getPackageName())) all.add(r);
        }
        filter();
        loadDock();
        loadHome();
    }

    private void filter() {
        String q = search.getText().toString().toLowerCase();
        shown.clear();
        for (ResolveInfo r : all) {
            if (r.loadLabel(getPackageManager()).toString().toLowerCase().contains(q)) {
                shown.add(r);
            }
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onBackPressed() {
        openDrawer(false);
    }
}
