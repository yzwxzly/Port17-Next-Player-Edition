package com.local.waylith.port;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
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
 * What opens before the game: the mod list as a workbench (enabled on the left, disabled on the right), the checks that
 * would stop the next start, snapshots of the order, and the last crash. Nothing of the game runs here, so a mod that
 * breaks the loading can always be turned off.
 *
 * Everything is a draft until 保存并开始: taps, moves and 智能排序 change the order in memory only, and the game's
 * ModsConfig.xml is written when the player starts the game (or safe start is taken). The first change of all also
 * leaves the previous file as ModsConfig.xml.launcher-backup, which 恢复上次配置 puts back.
 */
public final class LauncherActivity extends Activity
{
    private static final String OFFICIAL = "ludeon.rimworld";
    private static final String HARMONY = "brrainz.harmony";
    private static final String[] DLCS = { "ludeon.rimworld.royalty", "ludeon.rimworld.ideology", "ludeon.rimworld.biotech", "ludeon.rimworld.anomaly", "ludeon.rimworld.odyssey" };
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final Pattern ACTIVE = Pattern.compile("(?s)<activeMods>(.*?)</activeMods>");
    private static final Pattern LI = Pattern.compile("<li>([^<]+)</li>");
    private static final Pattern PACKAGE = Pattern.compile("<packageId>\\s*([^<\\s]+)\\s*</packageId>");
    private static final Pattern NAME = Pattern.compile("<name>\\s*([^<]+?)\\s*</name>");
    private static final Pattern SUPPORTED = Pattern.compile("(?s)<supportedVersions>(.*?)</supportedVersions>");
    private static final Pattern DEPS = Pattern.compile("(?s)<modDependencies>(.*?)</modDependencies>");
    private static final Pattern AFTER = Pattern.compile("(?s)<loadAfter>(.*?)</loadAfter>");
    private static final Pattern BEFORE = Pattern.compile("(?s)<loadBefore>(.*?)</loadBefore>");

    private File ext;
    private File game;
    private File config;
    private File snapshots;
    private File ludeon;

    private final List<Mod> mods = new ArrayList<Mod>();
    private final List<String> order = new ArrayList<String>();
    private final List<Mod> activeView = new ArrayList<Mod>();
    private final List<Mod> inactiveView = new ArrayList<Mod>();
    private final List<String> issues = new ArrayList<String>();

    private TextView status;
    private EditText search;
    private ListView activeList;
    private ListView inactiveList;
    private TextView activeTitle;
    private TextView inactiveTitle;
    private ModAdapter activeAdapter;
    private ModAdapter inactiveAdapter;
    private String filter = "";
    private String configText = "";
    private boolean ready;
    private boolean dirty;

    private static final class Mod
    {
        String id = "";
        String name = "";
        String supported = "";
        boolean present = true;
        final List<String> deps = new ArrayList<String>();
        final List<String> after = new ArrayList<String>();
        final List<String> before = new ArrayList<String>();

        String label()
        {
            return name.length() == 0 || name.equals(id) ? id : name + "  " + id;
        }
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
        ludeon = new File(ext, "home/unity3d/Ludeon Studios/RimWorld by Ludeon Studios");
        config = new File(ludeon, "Config/ModsConfig.xml");
        snapshots = new File(ludeon, "Config/snapshots");

        if (!gameReady())
        {
            startGame();
            return;
        }
        setContentView(buildUi());
        loadAsync();
    }

    // ---- the screen ----

    private View buildUi()
    {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF14100C);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(head);

        TextView title = new TextView(this);
        title.setText("Port17 启动器");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button more = button("更多", 0xFF263238, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showMore();
            }
        });
        head.addView(more, new LinearLayout.LayoutParams(dp(72), dp(36)));

        status = new TextView(this);
        status.setTextColor(0xFFBFAE92);
        status.setTextSize(12);
        status.setPadding(0, dp(2), 0, dp(6));
        status.setText("读取中…");
        root.addView(status);

        search = new EditText(this);
        search.setHint("搜索模组");
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(0xFFE6EDF3);
        search.setHintTextColor(0xFF66727D);
        search.setBackgroundColor(0xFF161C24);
        search.setPadding(dp(8), 0, dp(8), 0);
        search.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c)
            {
                filter = s.toString().trim().toLowerCase(Locale.US);
                refreshLists();
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        root.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

        LinearLayout columns = new LinearLayout(this);
        columns.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        columnParams.topMargin = dp(6);
        root.addView(columns, columnParams);

        columns.addView(column("已启用", true), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        columns.addView(column("未启用", false), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(0, dp(8), 0, 0);
        root.addView(bar);

        bar.addView(button("智能排序", 0xFF5A4632, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                smartSort();
            }
        }), weight());

        bar.addView(button("保存并开始", 0xFF6B7A3A, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                saveAndStart(false);
            }
        }), weight());

        bar.addView(button("安全启动", 0xFF8A5A2B, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                confirmSafeStart();
            }
        }), weight());

        return root;
    }

    private View column(String heading, final boolean active)
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView head = new TextView(this);
        head.setText(heading);
        head.setTextColor(0xFFE8D9BE);
        head.setTextSize(13);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setPadding(dp(4), dp(2), 0, dp(2));
        box.addView(head);
        if (active)
        {
            activeTitle = head;
        }
        else
        {
            inactiveTitle = head;
        }

        ListView list = new ListView(this);
        list.setBackgroundColor(0xFF1A140E);
        list.setDividerHeight(0);
        ModAdapter adapter = new ModAdapter(active);
        list.setAdapter(adapter);
        box.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener()
        {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id)
            {
                toggle(active, position);
            }
        });
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener()
        {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id)
            {
                return longPress(active, position);
            }
        });

        if (active)
        {
            activeList = list;
            activeAdapter = adapter;
        }
        else
        {
            inactiveList = list;
            inactiveAdapter = adapter;
        }
        return box;
    }

    private Button button(String text, int color, View.OnClickListener click)
    {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13);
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

    // ---- loading ----

    private void loadAsync()
    {
        ready = false;
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final String text = read(config);
                final Map<String, Mod> found = scanMods();
                final List<String> ids = parseActive(text);
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        configText = text;
                        mods.clear();
                        mods.addAll(found.values());
                        Collections.sort(mods, new Comparator<Mod>()
                        {
                            @Override
                            public int compare(Mod a, Mod b)
                            {
                                return a.label().compareToIgnoreCase(b.label());
                            }
                        });
                        // Mods enabled in the file but not on disk still belong in the order.
                        for (String id : ids)
                        {
                            if (!found.containsKey(id))
                            {
                                Mod missing = new Mod();
                                missing.id = id;
                                missing.name = id;
                                missing.present = false;
                                mods.add(missing);
                            }
                        }
                        order.clear();
                        order.addAll(ids);
                        // Anything enabled but not in the file's list is not enabled at all.
                        order.retainAll(ids);
                        dirty = false;
                        ready = true;
                        precheck();
                        refreshLists();
                    }
                });
            }
        }, "launcher-load").start();
    }

    private Map<String, Mod> scanMods()
    {
        Map<String, Mod> found = new HashMap<String, Mod>();
        File modsDir = new File(game, "Mods");
        File[] dirs = modsDir.listFiles();
        if (dirs != null)
        {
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
                Mod mod = new Mod();
                mod.id = id.group(1);
                Matcher name = NAME.matcher(xml);
                mod.name = name.find() ? name.group(1) : mod.id;
                Matcher supported = SUPPORTED.matcher(xml);
                mod.supported = supported.find() ? supported.group(1).trim() : "";
                collect(xml, DEPS, mod.deps);
                collect(xml, AFTER, mod.after);
                collect(xml, BEFORE, mod.before);
                found.put(mod.id, mod);
            }
        }
        // The game's own content has no About.xml under Mods; name it anyway.
        official(found, OFFICIAL, "Core");
        official(found, HARMONY, "Harmony");
        String[] dlcNames = { "Royalty", "Ideology", "Biotech", "Anomaly", "Odyssey" };
        for (int i = 0; i < DLCS.length; i++)
        {
            official(found, DLCS[i], dlcNames[i]);
        }
        return found;
    }

    private void official(Map<String, Mod> found, String id, String name)
    {
        if (!found.containsKey(id))
        {
            Mod mod = new Mod();
            mod.id = id;
            mod.name = name;
            found.put(id, mod);
        }
    }

    private void collect(String xml, Pattern block, List<String> into)
    {
        Matcher m = block.matcher(xml);
        if (!m.find())
        {
            return;
        }
        Matcher li = LI.matcher(m.group(1));
        while (li.find())
        {
            into.add(li.group(1).trim());
        }
        // modDependencies nests <packageId> inside <li>.
        Matcher dep = PACKAGE.matcher(m.group(1));
        while (dep.find())
        {
            if (!into.contains(dep.group(1)))
            {
                into.add(dep.group(1));
            }
        }
    }

    private List<String> parseActive(String text)
    {
        List<String> ids = new ArrayList<String>();
        Matcher m = ACTIVE.matcher(text);
        if (m.find())
        {
            Matcher li = LI.matcher(m.group(1));
            while (li.find())
            {
                ids.add(li.group(1).trim());
            }
        }
        return ids;
    }

    private Mod byId(String id)
    {
        for (Mod mod : mods)
        {
            if (mod.id.equals(id))
            {
                return mod;
            }
        }
        return null;
    }

    // ---- the lists ----

    private void refreshLists()
    {
        if (!ready)
        {
            return;
        }
        activeView.clear();
        inactiveView.clear();
        Set<String> on = new HashSet<String>(order);
        for (String id : order)
        {
            Mod mod = byId(id);
            if (mod != null && matches(mod))
            {
                activeView.add(mod);
            }
        }
        for (Mod mod : mods)
        {
            if (!on.contains(mod.id) && !isCore(mod.id) && matches(mod))
            {
                inactiveView.add(mod);
            }
        }
        activeAdapter.notifyDataSetChanged();
        inactiveAdapter.notifyDataSetChanged();
        activeTitle.setText("已启用 " + order.size());
        inactiveTitle.setText("未启用 " + inactiveView.size());
        updateStatus();
    }

    private boolean matches(Mod mod)
    {
        return filter.length() == 0
            || mod.name.toLowerCase(Locale.US).contains(filter)
            || mod.id.toLowerCase(Locale.US).contains(filter);
    }

    private void updateStatus()
    {
        StringBuilder b = new StringBuilder();
        b.append(gameVersion()).append(" · ").append(mods.size()).append(" 个模组 · 启用 ").append(order.size());
        if (!issues.isEmpty())
        {
            b.append(" · ").append(issues.size()).append(" 个问题");
        }
        if (dirty)
        {
            b.append(" · 草稿未保存");
        }
        status.setText(b.toString());
    }

    private void toggle(boolean active, int position)
    {
        List<Mod> list = active ? activeView : inactiveView;
        if (position < 0 || position >= list.size())
        {
            return;
        }
        Mod mod = list.get(position);
        if (isCore(mod.id))
        {
            toast(mod.name + " 是游戏本体，不能关闭");
            return;
        }
        if (active)
        {
            order.remove(mod.id);
        }
        else if (!order.contains(mod.id))
        {
            order.add(mod.id);
        }
        dirty = true;
        precheck();
        refreshLists();
        int index = active ? inactiveView.indexOf(mod) : activeView.indexOf(mod);
        ListView other = active ? inactiveList : activeList;
        if (index >= 0)
        {
            other.setSelection(index);
        }
    }

    private boolean longPress(final boolean active, final int position)
    {
        final List<Mod> list = active ? activeView : inactiveView;
        if (position < 0 || position >= list.size())
        {
            return false;
        }
        final Mod mod = list.get(position);
        List<String> items = new ArrayList<String>();
        items.add("详情");
        if (active && !isCore(mod.id))
        {
            items.add("上移");
            items.add("下移");
            items.add("移到最前");
            items.add("禁用");
        }
        else if (!active)
        {
            items.add("启用");
        }
        new AlertDialog.Builder(this)
            .setTitle(mod.label())
            .setItems(items.toArray(new String[items.size()]), new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    String what = items.get(which);
                    if (what.equals("详情"))
                    {
                        details(mod);
                    }
                    else if (what.equals("启用"))
                    {
                        toggle(false, position);
                    }
                    else if (what.equals("禁用"))
                    {
                        toggle(true, position);
                    }
                    else
                    {
                        move(mod, what);
                    }
                }
            })
            .show();
        return true;
    }

    private void move(Mod mod, String what)
    {
        int at = order.indexOf(mod.id);
        if (at < 0)
        {
            return;
        }
        order.remove(at);
        if (what.equals("上移"))
        {
            order.add(Math.max(1, at - 1), mod.id);
        }
        else if (what.equals("下移"))
        {
            order.add(Math.min(order.size(), at + 1), mod.id);
        }
        else
        {
            order.add(Math.min(1, order.size()), mod.id);
        }
        dirty = true;
        refreshLists();
        int index = activeView.indexOf(mod);
        if (index >= 0)
        {
            activeList.setSelection(index);
        }
    }

    private void details(Mod mod)
    {
        StringBuilder b = new StringBuilder();
        b.append("id: ").append(mod.id).append("\n");
        b.append("文件夹: ").append(mod.present ? "有" : "缺失").append("\n");
        b.append("支持版本: ").append(mod.supported.length() == 0 ? "未标注" : mod.supported).append("\n");
        if (!mod.deps.isEmpty())
        {
            b.append("依赖: ").append(join(mod.deps)).append("\n");
        }
        if (!mod.after.isEmpty())
        {
            b.append("需后加载: ").append(join(mod.after)).append("\n");
        }
        if (!mod.before.isEmpty())
        {
            b.append("需先加载: ").append(join(mod.before)).append("\n");
        }
        new AlertDialog.Builder(this).setTitle(mod.name).setMessage(b.toString()).setPositiveButton("好", null).show();
    }

    private String join(List<String> list)
    {
        StringBuilder b = new StringBuilder();
        for (String s : list)
        {
            if (b.length() > 0)
            {
                b.append(", ");
            }
            b.append(s);
        }
        return b.toString();
    }

    // ---- checks and sorting ----

    private void precheck()
    {
        issues.clear();
        Set<String> on = new HashSet<String>(order);
        for (String id : order)
        {
            Mod mod = byId(id);
            if (mod == null)
            {
                continue;
            }
            if (!mod.present)
            {
                issues.add("缺文件夹: " + mod.id);
            }
            if (mod.supported.length() > 0 && !mod.supported.contains("1.7"))
            {
                issues.add("未标 1.7: " + mod.name);
            }
            for (String dep : mod.deps)
            {
                if (!on.contains(dep))
                {
                    issues.add("缺依赖 " + dep + " ← " + mod.name);
                }
            }
        }
        if (issues.size() > 40)
        {
            issues.subList(40, issues.size()).clear();
        }
    }

    private void smartSort()
    {
        List<String> next = new ArrayList<String>(order);
        // The game's own content first, in the game's order, then Harmony.
        next.remove(OFFICIAL);
        next.add(0, OFFICIAL);
        int at = 1;
        for (String dlc : DLCS)
        {
            if (next.remove(dlc))
            {
                next.add(at++, dlc);
            }
        }
        if (next.remove(HARMONY))
        {
            next.add(at++, HARMONY);
        }
        // Then the rules the mods declare: dependencies, loadAfter, loadBefore.
        for (int pass = 0; pass < 6; pass++)
        {
            boolean changed = false;
            for (int i = 0; i < next.size(); i++)
            {
                Mod mod = byId(next.get(i));
                if (mod == null)
                {
                    continue;
                }
                List<String> after = new ArrayList<String>(mod.deps);
                after.addAll(mod.after);
                for (String need : after)
                {
                    int j = next.indexOf(need);
                    if (j > i)
                    {
                        next.remove(j);
                        next.add(i, need);
                        changed = true;
                    }
                }
                for (String first : mod.before)
                {
                    int j = next.indexOf(first);
                    if (j >= 0 && j < i)
                    {
                        next.remove(j);
                        next.add(i, first);
                        changed = true;
                    }
                }
            }
            if (!changed)
            {
                break;
            }
        }
        order.clear();
        order.addAll(next);
        dirty = true;
        precheck();
        refreshLists();
        toast("已排序：官方 → Harmony → 依赖/加载规则");
    }

    // ---- saving and starting ----

    private void saveAndStart(boolean safe)
    {
        if (configText.length() == 0)
        {
            startGame();
            return;
        }
        List<String> ids = new ArrayList<String>();
        if (safe)
        {
            ids.add(OFFICIAL);
            ids.add(HARMONY);
        }
        else
        {
            ids.addAll(order);
            if (!ids.contains(OFFICIAL))
            {
                ids.add(0, OFFICIAL);
            }
        }
        if (!backupOnce())
        {
            toast("没能备份 ModsConfig.xml，已停下");
            return;
        }
        String text = withActiveMods(configText, ids);
        if (!text.equals(read(config)) && !write(config, text))
        {
            toast("写 ModsConfig.xml 失败");
            return;
        }
        startGame();
    }

    private void confirmSafeStart()
    {
        StringBuilder b = new StringBuilder();
        b.append("只保留官方内容与 Harmony，其余 ").append(Math.max(0, order.size() - 1)).append(" 个模组这次全部关掉。\n\n");
        b.append("当前配置会先备份，之后可以「恢复上次配置」还原。\n\n");
        b.append("适合上次崩在加载阶段的情况。");
        new AlertDialog.Builder(this)
            .setTitle("安全启动")
            .setMessage(b.toString())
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

    private boolean backupOnce()
    {
        File backup = new File(config.getParentFile(), "ModsConfig.xml.launcher-backup");
        return backup.isFile() || write(backup, read(config));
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
            toast("已恢复");
            loadAsync();
        }
        else
        {
            toast("恢复失败");
        }
    }

    // ---- snapshots ----

    private void saveSnapshot()
    {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File file = new File(snapshots, "ModsConfig-" + stamp + ".xml");
        if (write(file, withActiveMods(configText, order)))
        {
            toast("已保存快照 " + file.getName());
        }
        else
        {
            toast("保存快照失败");
        }
    }

    private void listSnapshots()
    {
        File[] files = snapshots.listFiles();
        if (files == null || files.length == 0)
        {
            toast("还没有快照");
            return;
        }
        final List<File> list = new ArrayList<File>();
        for (File f : files)
        {
            if (f.getName().endsWith(".xml"))
            {
                list.add(f);
            }
        }
        Collections.sort(list, new Comparator<File>()
        {
            @Override
            public int compare(File a, File b)
            {
                return b.getName().compareTo(a.getName());
            }
        });
        String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++)
        {
            names[i] = list.get(i).getName();
        }
        new AlertDialog.Builder(this)
            .setTitle("恢复快照")
            .setItems(names, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    if (write(config, read(list.get(which))))
                    {
                        toast("已写入，重新读取中");
                        loadAsync();
                    }
                    else
                    {
                        toast("恢复失败");
                    }
                }
            })
            .show();
    }

    // ---- logs ----

    private void showLogs()
    {
        StringBuilder b = new StringBuilder();
        File crashDir = new File(ludeon, "Crashes");
        File[] crashes = crashDir.listFiles();
        if (crashes != null && crashes.length > 0)
        {
            File newest = crashes[0];
            for (File f : crashes)
            {
                if (f.lastModified() > newest.lastModified())
                {
                    newest = f;
                }
            }
            b.append("=== 最近崩溃: ").append(newest.getName()).append(" ===\n");
            b.append(head(newest, 6000)).append("\n\n");
        }
        else
        {
            b.append("=== 没有崩溃文件 ===\n\n");
        }
        File log = new File(ludeon, "Logs/Port17.log");
        if (log.isFile())
        {
            b.append("=== Port17.log 尾部 ===\n");
            b.append(tail(log, 24000, 120));
        }
        else
        {
            b.append("=== 没有 Port17.log ===\n");
        }

        TextView text = new TextView(this);
        text.setText(b.toString());
        text.setTextSize(11);
        text.setTextColor(0xFFD8E1E8);
        text.setPadding(dp(10), dp(10), dp(10), dp(10));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        new AlertDialog.Builder(this)
            .setTitle("日志与崩溃")
            .setView(scroll)
            .setPositiveButton("好", null)
            .setNeutralButton("分享", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    shareLogs();
                }
            })
            .show();
    }

    private void shareLogs()
    {
        StringBuilder b = new StringBuilder();
        b.append(gameVersion()).append('\n');
        for (String issue : issues)
        {
            b.append(issue).append('\n');
        }
        b.append("\n");
        b.append(tail(new File(ludeon, "Logs/Port17.log"), 24000, 80));
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, b.toString());
        startActivity(Intent.createChooser(send, "分享日志"));
    }

    private void showMore()
    {
        String[] items = { "保存快照", "恢复快照", "查看日志与崩溃", "恢复上次配置", "重新读取", "排序说明" };
        new AlertDialog.Builder(this)
            .setTitle("更多")
            .setItems(items, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    switch (which)
                    {
                        case 0:
                            saveSnapshot();
                            break;
                        case 1:
                            listSnapshots();
                            break;
                        case 2:
                            showLogs();
                            break;
                        case 3:
                            restore();
                            break;
                        case 4:
                            loadAsync();
                            break;
                        default:
                            new AlertDialog.Builder(LauncherActivity.this)
                                .setMessage("「智能排序」只做三件事：\n\n1. 官方内容在前（Core → 各 DLC），Harmony 紧随；\n2. 按模组自己声明的 loadAfter / loadBefore 调整前后；\n3. 按 modDependencies 把依赖排到使用它的模组之前。\n\n不联网、不用社区规则库；排完请检查一遍再保存。")
                                .setPositiveButton("好", null)
                                .show();
                            break;
                    }
                }
            })
            .show();
    }

    private void startGame()
    {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        finish();
    }

    private boolean gameReady()
    {
        return new File(game, "Assembly-CSharp.dll").isFile() && new File(game, "port-setup.txt").isFile();
    }

    // ---- text ----

    private String withActiveMods(String text, List<String> ids)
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

    private String gameVersion()
    {
        String v = read(new File(game, "Version.txt")).trim();
        int nl = v.indexOf('\n');
        return nl > 0 ? v.substring(0, nl).trim() : (v.length() > 0 ? v : "未知版本");
    }

    private boolean isCore(String id)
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

    private void toast(String text)
    {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private String read(File file)
    {
        if (file == null || !file.isFile())
        {
            return "";
        }
        try (InputStream in = new FileInputStream(file))
        {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0)
            {
                out.write(buffer, 0, n);
            }
            return new String(out.toByteArray(), UTF8);
        }
        catch (IOException problem)
        {
            return "";
        }
    }

    private String head(File file, int bytes)
    {
        try (InputStream in = new FileInputStream(file))
        {
            byte[] buffer = new byte[Math.min(bytes, (int)file.length())];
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

    private String tail(File file, int bytes, int lines)
    {
        if (!file.isFile())
        {
            return "";
        }
        try (InputStream in = new FileInputStream(file))
        {
            long length = file.length();
            long skip = Math.max(0, length - bytes);
            long skipped = 0;
            while (skipped < skip)
            {
                long got = in.skip(skip - skipped);
                if (got <= 0)
                {
                    break;
                }
                skipped += got;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0)
            {
                out.write(buffer, 0, n);
            }
            String text = new String(out.toByteArray(), UTF8);
            String[] all = text.split("\n");
            int from = Math.max(0, all.length - lines);
            StringBuilder b = new StringBuilder();
            for (int i = from; i < all.length; i++)
            {
                b.append(all[i]).append('\n');
            }
            return b.toString();
        }
        catch (IOException problem)
        {
            return "";
        }
    }

    private boolean write(File file, String text)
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

    // ---- the rows ----

    private final class ModAdapter extends BaseAdapter
    {
        private final boolean active;

        ModAdapter(boolean active)
        {
            this.active = active;
        }

        @Override
        public int getCount()
        {
            return active ? activeView.size() : inactiveView.size();
        }

        @Override
        public Object getItem(int position)
        {
            return active ? activeView.get(position) : inactiveView.get(position);
        }

        @Override
        public long getItemId(int position)
        {
            return position;
        }

        @Override
        public View getView(int position, View reuse, ViewGroup parent)
        {
            TextView row = reuse instanceof TextView ? (TextView)reuse : new TextView(LauncherActivity.this);
            Mod mod = (Mod)getItem(position);
            StringBuilder b = new StringBuilder(mod.name);
            if (!mod.name.equals(mod.id))
            {
                b.append("\n").append(mod.id);
            }
            if (!mod.present)
            {
                b.append("  ✗缺失");
            }
            else if (mod.supported.length() > 0 && !mod.supported.contains("1.7"))
            {
                b.append("  ⚠版本");
            }
            row.setText(b.toString());
            row.setTextSize(12);
            row.setPadding(dp(6), dp(6), dp(4), dp(6));
            row.setTextColor(active ? 0xFFE8D9BE : 0xFF9C8B72);
            row.setBackgroundColor(active ? 0xFF241C14 : 0xFF1A140E);
            return row;
        }
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
}
