package in.mrjd.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.*;
import android.graphics.drawable.LayerDrawable;
import android.service.notification.StatusBarNotification;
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
    private LinearLayout widgetBox;
    private AppWidgetHost host;
    private FrameLayout wheel;
    private TextView handle, note;
    private View edge;
    private int edgeColor;
    private final android.os.Handler handler = new android.os.Handler();
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateEdge();
            handler.postDelayed(this, 3000);
        }
    };
    private String letter = "";
    private final Set<String> notified = new HashSet<>();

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
        int size = dp(prefs.getInt("icon", 54));
        if (notified.contains(pkg(r))) {
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(0xFFFF3B30);
            LayerDrawable layer = new LayerDrawable(new GradientDrawable[]{dot});
            layer.setLayerSize(0, dp(13), dp(13));
            layer.setLayerGravity(0, Gravity.TOP | Gravity.END);
            icon.setForeground(layer);
        }
        c.addView(icon, new LinearLayout.LayoutParams(size, size));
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
        host = new AppWidgetHost(this, 1);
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
        widgetBox = new LinearLayout(this);
        home.addView(widgetBox, new LinearLayout.LayoutParams(-1, -2));
        note = text("", 16);
        note.setGravity(Gravity.START);
        note.setBackground(glass(24));
        note.setPadding(dp(18), dp(14), dp(18), dp(14));
        note.setMaxLines(6);
        note.setOnClickListener(v -> editNote());
        LinearLayout.LayoutParams noteAt = new LinearLayout.LayoutParams(-1, -2);
        noteAt.topMargin = dp(16);
        home.addView(note, noteAt);
        showNote();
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
                settingsMenu();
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
        grid.setNumColumns(prefs.getInt("cols", 4));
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
        LinearLayout row = new LinearLayout(this);
        row.addView(grid, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        String letters = "#ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        for (char ch : letters.toCharArray()) {
            strip.addView(text(String.valueOf(ch), 11),
                    new LinearLayout.LayoutParams(-1, 0, 1));
        }
        strip.setOnTouchListener((v, e) -> {
            int i = (int) (e.getY() / v.getHeight() * letters.length());
            i = Math.max(0, Math.min(letters.length() - 1, i));
            letter = i == 0 ? "" : letters.substring(i, i + 1);
            filter();
            return true;
        });
        row.addView(strip, new LinearLayout.LayoutParams(dp(24), -1));
        drawer.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout root = new FrameLayout(this);
        root.addView(home);
        root.addView(drawer);
        edge = new View(this);
        edge.setVisibility(View.GONE);
        root.addView(edge, new FrameLayout.LayoutParams(-1, -1));

        handle = text("◉", 22);
        handle.setBackground(glass(28));
        handle.setOnClickListener(v -> showWheel());
        root.addView(handle, new FrameLayout.LayoutParams(dp(56), dp(56),
                side() | Gravity.CENTER_VERTICAL));
        wheel = new FrameLayout(this);
        wheel.setBackgroundColor(0x99000000);
        wheel.setVisibility(View.GONE);
        wheel.setOnClickListener(v -> wheel.setVisibility(View.GONE));
        root.addView(wheel);
        setContentView(root);
    }

    private void menu(View v, String p) {
        PopupMenu m = new PopupMenu(this, v);
        m.getMenu().add("Home pe add");
        m.getMenu().add("Wheel mein add");
        m.getMenu().add("Dock mein add");
        m.getMenu().add("Hide");
        m.getMenu().add("App info");
        m.setOnMenuItemClickListener(item -> {
            String choice = item.getTitle().toString();
            if (choice.equals("Wheel mein add")) {
                List<String> list = wheelList();
                if (!list.contains(p) && list.size() < 7) list.add(p);
                else Toast.makeText(this, "Already hai ya wheel full hai",
                        Toast.LENGTH_SHORT).show();
                prefs.edit().putString("wheel", String.join(",", list)).apply();
            } else if (choice.equals("Home pe add")) {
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

    private ResolveInfo find(List<ResolveInfo> found, String p) {
        for (ResolveInfo r : found) {
            if (pkg(r).equals(p)) return r;
        }
        return null;
    }

    private void loadHome() {
        homeGrid.removeAllViews();
        homeGrid.setOnDragListener((v, e) -> {
            if (e.getAction() != DragEvent.ACTION_DROP) return true;
            int from = (Integer) e.getLocalState();
            v.post(() -> {
                List<String> h = homeList();
                h.add(h.remove(from));
                saveHome(h);
                loadHome();
            });
            return true;
        });
        List<ResolveInfo> found = installed();
        List<String> items = homeList();
        int width = (getResources().getDisplayMetrics().widthPixels - dp(28)) / 4;
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            final String item = items.get(i);
            final boolean folder = item.contains("|");
            View c;
            if (folder) {
                c = folderCell(found, item);
                c.setOnClickListener(v -> openFolder(index));
            } else {
                ResolveInfo r = find(found, item);
                if (r == null) continue;
                c = cell(r, true);
                c.setOnClickListener(v -> launch(item));
            }
            c.setPadding(0, 0, 0, dp(18));
            c.setOnLongClickListener(v -> v.startDragAndDrop(
                    null, new View.DragShadowBuilder(v), index, 0));
            c.setOnDragListener((v, e) -> {
                if (e.getAction() != DragEvent.ACTION_DROP) return true;
                int from = (Integer) e.getLocalState();
                float x = e.getX() / v.getWidth();
                v.post(() -> {
                    if (from == index) homeMenu(v, index, folder, found);
                    else drop(from, index, x);
                });
                return true;
            });
            homeGrid.addView(c, new ViewGroup.LayoutParams(width, -2));
        }
    }

    private void drop(int from, int to, float x) {
        List<String> h = homeList();
        String moved = h.get(from);
        String target = h.get(to);
        boolean merge = x > 0.25f && x < 0.75f && !moved.contains("|")
                && target.split("[|]").length < 9;
        if (merge) {
            h.set(to, target + "|" + moved);
            h.remove(from);
        } else {
            int place = x > 0.5f ? to + 1 : to;
            if (from < place) place--;
            h.remove(from);
            h.add(place, moved);
        }
        saveHome(h);
        loadHome();
    }

    private View folderCell(List<ResolveInfo> found, String item) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        GridLayout mini = new GridLayout(this);
        mini.setColumnCount(2);
        mini.setBackground(glass(16));
        mini.setPadding(dp(5), dp(5), dp(5), dp(5));
        int count = 0;
        for (String p : item.split("[|]")) {
            ResolveInfo r = find(found, p);
            if (r == null || count == 4) continue;
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(r.loadIcon(getPackageManager()));
            mini.addView(icon, new ViewGroup.LayoutParams(dp(22), dp(22)));
            count++;
        }
        c.addView(mini, new LinearLayout.LayoutParams(dp(54), dp(54)));
        c.addView(text("Folder", 12), new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    private void homeMenu(View v, int index, boolean folder, List<ResolveInfo> found) {
        PopupMenu m = new PopupMenu(this, v);
        m.getMenu().add(0, 1000, 0, folder ? "Folder hatao" : "Home se hatao");
        List<String> items = homeList();
        if (!folder) {
            for (int j = 0; j < items.size(); j++) {
                if (j == index) continue;
                String[] parts = items.get(j).split("[|]");
                ResolveInfo r = find(found, parts[0]);
                if (r == null || parts.length >= 9) continue;
                String type = parts.length > 1 ? "Folder: " : "Folder banao: ";
                m.getMenu().add(0, j, 0, type + r.loadLabel(getPackageManager()));
            }
        }
        m.setOnMenuItemClickListener(choice -> {
            List<String> h = homeList();
            int target = choice.getItemId();
            if (target != 1000) h.set(target, h.get(target) + "|" + h.get(index));
            h.remove(index);
            saveHome(h);
            loadHome();
            return true;
        });
        m.show();
    }

    private void openFolder(int index) {
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        GridLayout g = new GridLayout(this);
        g.setColumnCount(3);
        g.setBackground(glass(30));
        g.setPadding(dp(12), dp(20), dp(12), dp(8));
        List<ResolveInfo> found = installed();
        for (String p : homeList().get(index).split("[|]")) {
            ResolveInfo r = find(found, p);
            if (r == null) continue;
            View c = cell(r, true);
            c.setPadding(0, 0, 0, dp(14));
            c.setOnClickListener(v -> {
                d.dismiss();
                launch(p);
            });
            c.setOnLongClickListener(v -> {
                List<String> h = homeList();
                List<String> inside = new ArrayList<>(Arrays.asList(h.get(index).split("[|]")));
                inside.remove(p);
                h.set(index, String.join("|", inside));
                if (inside.isEmpty()) h.remove(index);
                h.add(p);
                saveHome(h);
                d.dismiss();
                loadHome();
                return true;
            });
            g.addView(c, new ViewGroup.LayoutParams(dp(88), -2));
        }
        d.setContentView(g);
        d.getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        d.show();
    }

    private void settingsMenu() {
        String[] options = {"Wallpaper", "Widget lagao", "Widget hatao",
                "Icon size", "Drawer grid 4 / 5", "Hidden apps wapas", "Wheel left / right", "Note likho", "Edge lighting on/off"};
        new AlertDialog.Builder(this).setTitle("MRJD Settings")
                .setItems(options, (d, i) -> {
            if (i == 0) {
                startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"));
            } else if (i == 1) {
                pickWidget();
            } else if (i == 2) {
                saveWidget(0);
            } else if (i == 3) {
                int size = prefs.getInt("icon", 54);
                prefs.edit().putInt("icon", size >= 62 ? 46 : size + 8).apply();
                recreate();
            } else if (i == 4) {
                prefs.edit().putInt("cols", prefs.getInt("cols", 4) == 4 ? 5 : 4).apply();
                recreate();
            } else if (i == 5) {
                prefs.edit().remove("hidden").apply();
                loadApps();
            } else if (i == 6) {
                prefs.edit().putBoolean("left", !prefs.getBoolean("left", false)).apply();
                recreate();
            } else if (i == 7) {
                editNote();
            } else {
                prefs.edit().putBoolean("edge", !prefs.getBoolean("edge", true)).apply();
                updateEdge();
            }
        }).show();
    }

    private void pickWidget() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        List<AppWidgetProviderInfo> list = manager.getInstalledProviders();
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = list.get(i).loadLabel(getPackageManager());
        }
        new AlertDialog.Builder(this).setTitle("Widget").setItems(names, (d, i) -> {
            int id = host.allocateAppWidgetId();
            prefs.edit().putInt("pending", id).apply();
            if (manager.bindAppWidgetIdIfAllowed(id, list.get(i).provider)) {
                configure(id);
            } else {
                Intent ask = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
                ask.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                ask.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, list.get(i).provider);
                startActivityForResult(ask, 1);
            }
        }).show();
    }

    private void configure(int id) {
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(this, id, 0, 2, null);
                return;
            } catch (Exception e) {
                Toast.makeText(this, "Widget setup nahi khula", Toast.LENGTH_SHORT).show();
            }
        }
        saveWidget(id);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        int id = prefs.getInt("pending", 0);
        if (result != RESULT_OK) host.deleteAppWidgetId(id);
        else if (request == 1) configure(id);
        else saveWidget(id);
    }

    private void saveWidget(int id) {
        int old = prefs.getInt("widget", 0);
        if (old != 0 && old != id) host.deleteAppWidgetId(old);
        prefs.edit().putInt("widget", id).apply();
        loadWidget();
    }

    private void loadWidget() {
        widgetBox.removeAllViews();
        int id = prefs.getInt("widget", 0);
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        if (info == null) return;
        widgetBox.addView(host.createView(this, id, info),
                new LinearLayout.LayoutParams(-1, dp(140)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        host.startListening();
        loadWidget();
    }

    @Override
    protected void onStop() {
        super.onStop();
        host.stopListening();
    }

    private void updateEdge() {
        int battery = ((android.os.BatteryManager) getSystemService(BATTERY_SERVICE))
                .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        boolean alert = false;
        if (NotifService.instance != null) {
            for (StatusBarNotification n : NotifService.instance.getActiveNotifications()) {
                if (!n.isOngoing()) alert = true;
            }
        }
        int color = battery <= 20 ? 0xFF3B30 : alert ? 0x00D4FF : 0;
        if (!prefs.getBoolean("edge", true)) color = 0;
        if (color == 0) {
            edge.clearAnimation();
            edge.setVisibility(View.GONE);
            edgeColor = 0;
            return;
        }
        if (color == edgeColor) return;
        edgeColor = color;
        int[] widths = {14, 8, 3};
        int[] alphas = {0x33000000, 0x66000000, 0xFF000000};
        GradientDrawable[] rings = new GradientDrawable[3];
        for (int i = 0; i < 3; i++) {
            rings[i] = new GradientDrawable();
            rings[i].setColor(Color.TRANSPARENT);
            rings[i].setCornerRadius(dp(30));
            rings[i].setStroke(dp(widths[i]), alphas[i] | color);
        }
        edge.setBackground(new LayerDrawable(rings));
        edge.setVisibility(View.VISIBLE);
        android.view.animation.AlphaAnimation pulse =
                new android.view.animation.AlphaAnimation(0.25f, 1f);
        pulse.setDuration(1200);
        pulse.setRepeatCount(-1);
        pulse.setRepeatMode(android.view.animation.Animation.REVERSE);
        edge.startAnimation(pulse);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        edge.clearAnimation();
        edgeColor = 0;
    }

    private void showNote() {
        String saved = prefs.getString("note", "");
        note.setText(saved);
        note.setVisibility(saved.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void editNote() {
        EditText input = new EditText(this);
        input.setText(prefs.getString("note", ""));
        input.setHint("- Milk\n- Bread");
        input.setMinLines(4);
        input.setGravity(Gravity.TOP);
        new AlertDialog.Builder(this).setTitle("Note").setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.edit().putString("note", input.getText().toString().trim()).apply();
                    showNote();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int side() {
        return prefs.getBoolean("left", false) ? Gravity.LEFT : Gravity.RIGHT;
    }

    private List<String> wheelList() {
        List<String> list = new ArrayList<>(
                Arrays.asList(prefs.getString("wheel", "").split(",")));
        list.remove("");
        return list;
    }

    private void showWheel() {
        wheel.removeAllViews();
        List<String> list = wheelList();
        if (list.isEmpty()) {
            Toast.makeText(this, "App long-press karke Wheel mein add karo",
                    Toast.LENGTH_LONG).show();
            return;
        }
        List<ResolveInfo> found = installed();
        boolean left = prefs.getBoolean("left", false);
        int size = dp(76);
        int radius = dp(140);
        for (int i = 0; i < list.size(); i++) {
            String p = list.get(i);
            ResolveInfo r = find(found, p);
            if (r == null) continue;
            double angle = Math.PI * (i + 0.5) / list.size() - Math.PI / 2;
            int x = (int) (radius * Math.cos(angle));
            int y = (int) (radius * Math.sin(angle));
            View c = cell(r, true);
            c.setOnClickListener(v -> {
                wheel.setVisibility(View.GONE);
                launch(p);
            });
            c.setOnLongClickListener(v -> {
                List<String> now = wheelList();
                now.remove(p);
                prefs.edit().putString("wheel", String.join(",", now)).apply();
                wheel.setVisibility(View.GONE);
                return true;
            });
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(size, size);
            at.leftMargin = left ? x : home.getWidth() - x - size;
            at.topMargin = home.getHeight() / 2 + y - size / 2;
            wheel.addView(c, at);
        }
        wheel.setVisibility(View.VISIBLE);
    }

    private void openDrawer(boolean open) {
        letter = "";
        wheel.setVisibility(View.GONE);
        handle.setVisibility(open ? View.GONE : View.VISIBLE);
        search.setText("");
        drawer.setVisibility(open ? View.VISIBLE : View.GONE);
        home.setVisibility(open ? View.GONE : View.VISIBLE);
        if (open) drawer.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        handler.post(tick);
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
        notified.clear();
        if (NotifService.instance != null) {
            for (StatusBarNotification n : NotifService.instance.getActiveNotifications()) {
                if (!n.isOngoing()) notified.add(n.getPackageName());
            }
        }
        filter();
        loadDock();
        loadHome();
    }

    private void filter() {
        String q = search.getText().toString().toLowerCase();
        shown.clear();
        for (ResolveInfo r : all) {
            if (r.loadLabel(getPackageManager()).toString().toLowerCase().contains(q)
                    && r.loadLabel(getPackageManager()).toString()
                            .toUpperCase().startsWith(letter)) {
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
