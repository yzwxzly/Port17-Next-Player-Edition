package com.local.waylith.port;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What opens before the game does: the mod list, the way to start without the mods that broke the last start, and the
 * last crash. The game's own mod page needs the game to start and its mods to load, which is exactly what a mod that
 * stops the start in the loading takes away; here nothing of the game runs yet, so it can always be read and changed.
 *
 * It changes two files only: the game's ModsConfig.xml (the list the game loads) and, beside it, its own backup of the
 * list as it was before the first change (ModsConfig.xml.launcher-backup), which "恢复上次配置" puts back.
 *
 * The first start, before the player's own copy of the game was imported, goes straight to MainActivity: its setup
 * asks for the game, and there is nothing to list yet.
 */
public final class LauncherActivity extends Activity
{
    private static final String OFFICIAL = "ludeon.rimworld";
    private static final String HARMONY = "brrainz.harmony";
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final Pattern ACTIVE = Pattern.compile("(?s)<activeMods>(.*?)</activeMods>");
    private static final Pattern LI = Pattern.compile("<li>([^<]+)</li>");
    private static final Pattern PACKAGE = Pattern.compile("<packageId>\\s*([^<\\s]+)\\s*</packageId>");
    private static final Pattern NAME = Pattern.compile("<name>\\s*([^<]+?)\\s*</name>");

    private File ext;
    private File config;
    private File game;

    /** Every mod that can be loaded: its id, its name, and whether it is on now. */
    private final List<Row> rows = new ArrayList<Row>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status;
    private ListView list;
    private ModAdapter adapter;
    private volatile String configText = "";

    private static final class Row
    {
        String id;
        String name;
        boolean on;
        boolean locked;
        boolean missing;
    }

    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        ext = getExternalFilesDir(null);
        if (ext == null)
        {
            startGame();
            return;
        }
        game = new File(ext, "game");
        config = new File(ludeonDir(ext), "Config/ModsConfig.xml");
        setTitle("Port17 启动器");

        if (!gameReady())
        {
            // Nothing to list yet: the game's own first-start import.
            startGame();
            return;
        }

        setContentView(buildUi());
        loadAsync();
    }

    @Override
    protected void onResume()
    {
        super.onResume();
        // Back from the game: the files may have changed there.
        if (adapter != null && rows.isEmpty())
        {
            loadAsync();
        }
    }

    // ---- the screen ----

    private View buildUi()
    {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF10141A);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));

        TextView title = new TextView(this);
        title.setText("Port17 启动器");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        status = new TextView(this);
        status.setTextColor(0xFF9FB3C8);
        status.setTextSize(13);
        status.setPadding(0, dp(4), 0, dp(8));
        status.setText("读取中…");
        root.addView(status);

        list = new ListView(this);
        list.setBackgroundColor(0xFF161C24);
        adapter = new ModAdapter();
        list.setAdapter(adapter);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(list, listParams);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(0, dp(10), 0, 0);
        root.addView(bar);

        bar.addView(button("开始游戏", 0xFF2E7D32, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                saveAndStart(false);
            }
        }), weight());

        bar.addView(button("安全启动", 0xFFB26A00, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                confirmSafeStart();
            }
        }), weight());

        bar.addView(button("恢复上次配置", 0xFF37474F, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                restore();
            }
        }), weight());

        return root;
    }

    private View button(String text, int color, View.OnClickListener click)
    {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundColor(color);
        b.setOnClickListener(click);
        return b;
    }

    private LinearLayout.LayoutParams weight()
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(3), 0, dp(3), 0);
        return p;
    }

    private int dp(int value)
    {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---- the data ----

    private void loadAsync()
    {
        rows.clear();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final String loaded = read(config);
                final List<Row> built = buildRows(loaded);
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        configText = loaded;
                        rows.clear();
                        rows.addAll(built);
                        adapter.notifyDataSetChanged();
                        status.setText(summary());
                    }
                });
            }
        }, "launcher-mods").start();
    }

    private List<Row> buildRows(String text)
    {
        List<String> active = new ArrayList<String>();
        Matcher m = ACTIVE.matcher(text);
        if (m.find())
        {
            Matcher li = LI.matcher(m.group(1));
            while (li.find())
            {
                active.add(li.group(1).trim());
            }
        }
        Set<String> on = new HashSet<String>(active);
        Map<String, String> names = modNames();
        List<Row> out = new ArrayList<Row>();
        Set<String> seen = new HashSet<String>();

        // In the list's own order first: that is the order the game loads them in.
        for (String id : active)
        {
            Row row = new Row();
            row.id = id;
            row.name = names.containsKey(id) ? names.get(id) : id;
            row.on = true;
            row.locked = isLocked(id);
            row.missing = !names.containsKey(id) && !id.equals(OFFICIAL) && !isOfficial(id);
            if (!seen.add(id))
            {
                continue;
            }
            out.add(row);
        }
        List<String> rest = new ArrayList<String>();
        for (String id : names.keySet())
        {
            if (!on.contains(id) && !seen.contains(id))
            {
                rest.add(id);
            }
        }
        Collections.sort(rest, new Comparator<String>()
        {
            @Override
            public int compare(String a, String b)
            {
                return names.get(a).compareToIgnoreCase(names.get(b));
            }
        });
        for (String id : rest)
        {
            Row row = new Row();
            row.id = id;
            row.name = names.get(id);
            row.on = false;
            row.locked = isLocked(id);
            out.add(row);
        }
        return out;
    }

    /** Only the game's own core is fixed: every mod, the DLCs too, can be turned off here. */
    private boolean isLocked(String id)
    {
        return OFFICIAL.equals(id);
    }

    private boolean isOfficial(String id)
    {
        if (id == null)
        {
            return false;
        }
        String low = id.toLowerCase(Locale.US);
        return low.equals(OFFICIAL) || low.startsWith("ludeon.rimworld.");
    }

    /** packageId -> name, from every About.xml under game/Mods. */
    private Map<String, String> modNames()
    {
        Map<String, String> names = new HashMap<String, String>();
        File mods = new File(game, "Mods");
        File[] dirs = mods.listFiles();
        if (dirs == null)
        {
            return names;
        }
        for (File dir : dirs)
        {
            File about = new File(dir, "About/About.xml");
            if (!about.isFile())
            {
                about = new File(dir, "About/about.xml");
            }
            if (!about.isFile())
            {
                continue;
            }
            String xml = read(about);
            Matcher id = PACKAGE.matcher(xml);
            if (!id.find())
            {
                continue;
            }
            Matcher name = NAME.matcher(xml);
            names.put(id.group(1), name.find() ? name.group(1) : id.group(1));
        }
        return names;
    }

    private String summary()
    {
        int on = 0;
        for (Row r : rows)
        {
            if (r.on)
            {
                on++;
            }
        }
        StringBuilder b = new StringBuilder();
        b.append(gameVersion()).append("  ·  ").append(on).append("/").append(rows.size()).append(" 个模组启用");
        String crash = lastCrash();
        if (crash != null)
        {
            b.append("\n上次崩溃：").append(crash);
        }
        return b.toString();
    }

    private String gameVersion()
    {
        String v = read(new File(game, "Version.txt")).trim();
        int nl = v.indexOf('\n');
        return nl > 0 ? v.substring(0, nl).trim() : (v.length() > 0 ? v : "未知版本");
    }

    private String lastCrash()
    {
        File dir = new File(ludeonDir(ext), "Crashes");
        File[] files = dir.listFiles();
        if (files == null || files.length == 0)
        {
            return null;
        }
        File newest = files[0];
        for (File f : files)
        {
            if (f.lastModified() > newest.lastModified())
            {
                newest = f;
            }
        }
        SimpleDateFormat format = new SimpleDateFormat("MM-dd HH:mm", Locale.US);
        return newest.getName() + " (" + format.format(new Date(newest.lastModified())) + ")";
    }

    // ---- the buttons ----

    private void saveAndStart(boolean safeOnly)
    {
        if (configText.length() == 0)
        {
            // No list read yet (or none on disk): nothing to change, just start.
            startGame();
            return;
        }
        List<String> ids = new ArrayList<String>();
        if (safeOnly)
        {
            ids.add(OFFICIAL);
            ids.add(HARMONY);
        }
        else
        {
            for (Row r : rows)
            {
                if (r.on)
                {
                    ids.add(r.id);
                }
            }
        }
        if (!ids.contains(OFFICIAL))
        {
            ids.add(0, OFFICIAL);
        }
        if (!safeOnly && ids.size() == 1)
        {
            toast("一个模组都没选，先选几个吧");
            return;
        }
        if (!backupOnce())
        {
            toast("没能备份 ModsConfig.xml，已停下");
            return;
        }
        String text = withActiveMods(configText, ids);
        if (!text.equals(read(config)))
        {
            if (!write(config, text))
            {
                toast("写 ModsConfig.xml 失败");
                return;
            }
        }
        startGame();
    }

    private void confirmSafeStart()
    {
        new AlertDialog.Builder(this)
            .setTitle("安全启动")
            .setMessage("只加载官方内容与 Harmony，其余模组这次全部关掉。\n\n当前配置会先备份，"
                + "之后可以在启动器里点「恢复上次配置」还原。\n\n适合上次崩在加载阶段的情况。")
            .setNegativeButton("取消", null)
            .setPositiveButton("安全启动", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    saveAndStart(true);
                }
            })
            .show();
    }

    private void restore()
    {
        File backup = new File(config.getParentFile(), "ModsConfig.xml.launcher-backup");
        if (!backup.isFile())
        {
            toast("还没有备份可恢复");
            return;
        }
        if (write(config, read(backup)))
        {
            toast("已恢复上次备份的配置");
            loadAsync();
        }
        else
        {
            toast("恢复失败");
        }
    }

    /** The list as it was before the launcher first changed it; made once, so a safe start never overwrites it. */
    private boolean backupOnce()
    {
        File backup = new File(config.getParentFile(), "ModsConfig.xml.launcher-backup");
        if (backup.isFile())
        {
            return true;
        }
        return write(backup, read(config));
    }

    private void startGame()
    {
        Intent intent = new Intent(this, MainActivity.class);
        // The game gets a task of its own (MainActivity's taskAffinity is ":game" in the manifest): the launcher stays
        // what the icon opens, and coming back to it and pressing 开始游戏 returns to the running game instead of
        // starting a second one.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        finish();
    }

    private boolean gameReady()
    {
        return new File(game, "Assembly-CSharp.dll").isFile() && new File(game, "port-setup.txt").isFile();
    }

    // ---- text ----

    private static String withActiveMods(String text, List<String> ids)
    {
        Matcher m = ACTIVE.matcher(text);
        StringBuilder list = new StringBuilder();
        for (String id : ids)
        {
            list.append("    <li>").append(id).append("</li>\n");
        }
        if (m.find())
        {
            return text.substring(0, m.start(1)) + "\n" + list + "  " + text.substring(m.end(1));
        }
        return text;
    }

    private void toast(String text)
    {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show();
    }

    private static File ludeonDir(File ext)
    {
        return new File(ext, "home/unity3d/Ludeon Studios/RimWorld by Ludeon Studios");
    }

    private static String read(File file)
    {
        if (!file.isFile())
        {
            return "";
        }
        try (InputStream in = new FileInputStream(file))
        {
            byte[] buffer = new byte[(int)Math.min(4L * 1024 * 1024, file.length())];
            int n = 0;
            while (n < buffer.length)
            {
                int got = in.read(buffer, n, buffer.length - n);
                if (got < 0)
                {
                    break;
                }
                n += got;
            }
            return new String(buffer, 0, n, UTF8);
        }
        catch (IOException problem)
        {
            return "";
        }
    }

    private static boolean write(File file, String text)
    {
        try
        {
            File dir = file.getParentFile();
            if (dir != null && !dir.isDirectory() && !dir.mkdirs())
            {
                return false;
            }
            try (OutputStream out = new FileOutputStream(file))
            {
                out.write(text.getBytes(UTF8));
            }
            return true;
        }
        catch (IOException problem)
        {
            return false;
        }
    }

    // ---- the list ----

    private final class ModAdapter extends BaseAdapter
    {
        @Override
        public int getCount()
        {
            return rows.size();
        }

        @Override
        public Object getItem(int position)
        {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position)
        {
            return position;
        }

        @Override
        public View getView(int position, View reuse, ViewGroup parent)
        {
            CheckBox box = reuse instanceof CheckBox ? (CheckBox)reuse : new CheckBox(LauncherActivity.this);
            Row row = rows.get(position);
            String label = row.name;
            if (!row.name.equals(row.id))
            {
                label = row.name + "  " + row.id;
            }
            if (row.locked)
            {
                label = label + "  (必需)";
            }
            if (row.missing)
            {
                label = label + "  (缺失)";
            }
            box.setText(label);
            box.setTextColor(row.on ? 0xFFE6EDF3 : 0xFF8B949E);
            box.setTextSize(14);
            box.setPadding(dp(8), dp(4), dp(8), dp(4));
            box.setChecked(row.on);
            box.setEnabled(!row.locked);
            box.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    int index = list.getPositionForView(v);
                    if (index < 0 || index >= rows.size())
                    {
                        return;
                    }
                    Row r = rows.get(index);
                    if (r.locked)
                    {
                        ((CheckBox)v).setChecked(true);
                        return;
                    }
                    r.on = ((CheckBox)v).isChecked();
                    notifyDataSetChanged();
                    status.setText(summary());
                }
            });
            return box;
        }
    }
}
