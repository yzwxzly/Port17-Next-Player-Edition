package com.local.waylith.port;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.StrictMode;
import android.view.DragEvent;
import android.view.MotionEvent;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.SeekBar;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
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
import java.net.HttpURLConnection;
import java.net.URL;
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
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.json.JSONArray;
import org.json.JSONObject;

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
    private static final Pattern DESC = Pattern.compile("(?s)<description>(.*?)</description>");
    private static final Pattern AUTHOR = Pattern.compile("(?s)<author>(.*?)</author>");
    private static final Pattern INCOMPAT = Pattern.compile("(?s)<incompatibleWith>(.*?)</incompatibleWith>");
    private static final Pattern FORCE_AFTER = Pattern.compile("(?s)<forceLoadAfter>(.*?)</forceLoadAfter>");
    private static final Pattern FORCE_BEFORE = Pattern.compile("(?s)<forceLoadBefore>(.*?)</forceLoadBefore>");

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
    private ListView modList;
    private ModAdapter modAdapter;
    private TextView tabActive, tabInactive, summary, health;
    private TextView chipAll, chipBad, chipDll;
    private String filter = "";
    private int modTab;
    private ListView modList2;
    private ModAdapter modAdapter2;
    private LinearLayout modTabsRow;
    private TextView colActiveHead;
    private TextView colInactiveHead;
    private boolean landTwoLists;
    private static final java.nio.charset.Charset ZIP_CS = java.nio.charset.Charset.forName("GB18030");
    private List<String> importPackOrder;
    private java.util.Map<String, String> importPackNames;
    private android.app.ProgressDialog importPd;
    private boolean importPackRules;
    private int dragFromTab;
    private int modFilter;
    private Mod tapMod;
    private long tapAt;
    private String configText = "";
    private boolean ready;
    private boolean dirty;
    private static final int REQ_BORDER = 4101;
    private static final int REQ_CURSOR = 4102;
    private static final int REQ_MOD_ZIP = 4103;
    private static final int REQ_THEME_ZIP = 4110;
    private static final int REQ_IMPORT_GAME = 4111;
    private static final int REQ_MOD_TREE = 4104;
    private static final int REQ_RML_EXPORT = 4110;
    private static final int REQ_RML_IMPORT = 4111;
    private static final int REQ_SAVE_EXPORT = 4112;
    private static final int REQ_SAVE_IMPORT = 4113;
    private static final int REQ_MODDATA_EXPORT = 4114;
    private static final int REQ_MODDATA_IMPORT = 4115;
    private static final int REQ_SAVE_EXPORT_ONE = 4116;
    private static final int REQ_MIGRATE_EXPORT = 4120;
    private static final int REQ_MIGRATE_IMPORT = 4121;

    // ---- the virtual pad, edited here from game/portpad.json ----
    private static final class PadCtl
    {
        int index;
        JSONObject obj;
        String id = "", label = "", keyName = "";
        int kind, style, sides, tint, cr, cg, cb, ca;
        float nx, ny, scale, wScale, hScale, rot, alpha;
        boolean customColor, borderOn, tap;
        int borderMode, borderR, borderG, borderB, borderA, knobTint, kcr, kcg, kcb, kca;
        float borderW;
        String borderStyle = "";
        boolean knobCustom;
    }

    private JSONObject padRoot;
    private boolean padLoaded;
    private boolean padDirty;
    private boolean padSettingUp;
    private final List<PadCtl> padCtls = new ArrayList<PadCtl>();
    private float padChipNX = 0.5f, padChipNY = 0.03f, padChipScale = 1f, padChipW = 1f, padChipH = 1f, padChipAlpha = 1f;
    private boolean padFixed = true;
    private PadPreview padMini, padBig;
    private int padSel = -1;
    private int padMode;
    private TextView padSelName, padModeBtn, padSaveBtn, padSub;
    private final TextView[] padLab = new TextView[3];
    private final SeekBar[] padBar = new SeekBar[3];
    private final float[] padBarMin = { 0.5f, 0f, 0f };
    private final float[] padBarMax = { 2.4f, 1f, 1f };
    private View padLayoutView, padSettingsView, padSimView;
    private FrameLayout padPageBox;
    private View navBar;
    private FrameLayout padFloat;
    private LinearLayout padFloatBody;
    private TextView padFloatTitle;
    private PadPreview padSim;
    private SeekBar simBarX, simBarY;
    private TextView simValX, simValY;
    private EditText simSizeNum, simNumX, simNumY;
    private final TextView[] padModeBtns = new TextView[3];
    private final Map<String, Bitmap> padCursorCache = new HashMap<String, Bitmap>();
    private float simX = 0.5f, simY = 0.5f;
    private boolean uiReady;
    private TextView wsNotice;
    private TextView wsOut;
    private String wsUpdateNames = "";
    private FrameLayout uiRoot;
    private FrameLayout wsOverlay;
    private android.widget.ScrollView wsScroll;
    private android.widget.ScrollView wsDetailScroll;
    private LinearLayout wsContent;
    private LinearLayout wsList;
    private LinearLayout wsDetail;
    private TextView wsStatusPage;
    private android.widget.EditText wsQueryBox;
    private android.widget.CheckBox wsDirectBox;
    private android.widget.EditText wsDlgQuery;
    private TextView wsDlgSearchBtn;
    private TextView[] wsRangeChips;
    private TextView[] wsDlgRangeChips;
    private TextView[] wsSortChips;
    private TextView[] wsDlgSortChips;
    private TextView wsMoreBtn;
    private boolean wsInDetail;
    private int wsSavedScrollY;
    private boolean wsRestoreScroll;
    private String wsAnchorId = "";
    private int wsAnchorViewportOffset;
    private String wsListStatus = "";
    private WsCollection wsCollection;
    private boolean wsReturnToCollection;
    private android.app.AlertDialog wsCollectionMainDlg;
    private android.app.AlertDialog wsCollectionDetailDlg;
    private String wsSortState = "trend";
    private int wsDaysState = 7;
    private final java.util.LinkedHashSet<String> wsTags = new java.util.LinkedHashSet<String>();
    private TextView wsTagBtn;
    private String wsLastQuery = "";
    private int wsLastPage = 1;
    private TextView wsDescTv;
    private TextView wsDescToggle;
    private String wsDescOrig = "";
    private String wsDescTr = "";
    private boolean wsSwapMode;
    private boolean wsShowingOrig;
    private TextView wsQueueView;
    private AlertDialog wsSettingsDlg;
    private AlertDialog wsQueueDlg;
    private final List<String[]> wsQueue = new ArrayList<String[]>();
    private int wsQueueActive;
    private boolean landCompact; // 横屏时页面整体缩紧一档（左栏导航 + 内容限宽）
    private boolean landTwoCol;  // 横屏（左栏导航）布局：后面的重新渲染也按两栏走
    private static final float LAND_SCALE = 0.85f;
    private int pendingTab = -1, pendingModTab, pendingModFilter, pendingPadMode, pendingPadSel = -1;
    private boolean pendingDirty, pendingPadDirty, pendingPadLoaded;
    private List<String> pendingOrder;
    private List<String> keepOrderOnLoad;
    private boolean keepDirtyOnLoad;
    private String pendingFilter, pendingPadJson;

    private static final class Mod
    {
        String id = "";
        String name = "";
        String supported = "";
        boolean present = true;
        File dir;
        File icon;
        File bigIcon;
        boolean hasDll;
        String desc = "";
        String author = "";
        final List<String> deps = new ArrayList<String>();
        final List<String> after = new ArrayList<String>();
        final List<String> before = new ArrayList<String>();
        final List<String> incompatible = new ArrayList<String>();
        final List<String> forceAfter = new ArrayList<String>();
        final List<String> forceBefore = new ArrayList<String>();

        String label()
        {
            return name.length() == 0 || name.equals(id) ? id : name + "  " + id;
        }
    }

    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        bigIcons = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("bigIcons", false);
        dragHoldMs = getSharedPreferences("launcher", MODE_PRIVATE).getInt("dragHoldMs", 100);
        uiDp = getSharedPreferences("launcher", MODE_PRIVATE).getFloat("uiDp", 1f);
        if (uiDp < 0.6f || uiDp > 1.4f)
        {
            uiDp = 1f;
        }
        if (state != null)
        {
            pendingTab = state.getInt("tab", -1);
            pendingModTab = state.getInt("modTab", 0);
            pendingModFilter = state.getInt("modFilter", 0);
            pendingFilter = state.getString("filter", null);
            pendingDirty = state.getBoolean("dirty", false);
            pendingOrder = state.getStringArrayList("order");
            pendingPadMode = state.getInt("padMode", 0);
            pendingPadSel = state.getInt("padSel", -1);
            pendingPadDirty = state.getBoolean("padDirty", false);
            pendingPadLoaded = state.getBoolean("padLoaded", false);
            pendingPadJson = state.getString("padJson", null);
            simX = state.getFloat("simX", 0.5f);
            simY = state.getFloat("simY", 0.5f);
        }
        // 竖版启动器（游戏本身横屏）；虚拟按键编辑页用横屏；工具里也能选横屏
        uiOrientLandscape = getSharedPreferences("launcher", MODE_PRIVATE).getInt("uiOrient", 0) == 1;
        setRequestedOrientation(pendingTab == 4 ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            : (uiOrientLandscape ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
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
        uiReady = true;
        cleanWorkshopTemp();
        wsApplySavedAccount();
        loadAsync();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable()
        {
            @Override
            public void run()
            {
                maybePromptWindowAdapt();
            }
        }, 1500);
    }

    @Override
    protected void onSaveInstanceState(Bundle out)
    {
        super.onSaveInstanceState(out);
        out.putInt("tab", tabIndex);
        out.putInt("modTab", modTab);
        out.putInt("modFilter", modFilter);
        if (filter != null)
        {
            out.putString("filter", filter);
        }
        out.putBoolean("dirty", dirty);
        out.putStringArrayList("order", new ArrayList<String>(order));
        out.putInt("padMode", padMode);
        out.putInt("padSel", padSel);
        out.putBoolean("padDirty", padDirty);
        out.putBoolean("padLoaded", padLoaded);
        if (padRoot != null)
        {
            out.putString("padJson", padRoot.toString());
        }
        out.putFloat("simX", simX);
        out.putFloat("simY", simY);
    }

    @Override
    public void onBackPressed()
    {
        if (wsOverlay != null && wsOverlay.getVisibility() == View.VISIBLE)
        {
            onWorkshopBack();
            return;
        }
        if (tabIndex == 4)
        {
            leaveEditor();
            return;
        }
        if (tabIndex != 0)
        {
            switchTab(0);
            return;
        }
        super.onBackPressed();
    }

    // ---- colours: 泰南风 — the game's dark panel, gold-brown buttons, warm text ----

    private static final int D_BG = 0xFF0A0C0F;
    private static int C_BG = D_BG;
    private static final int D_CARD = 0xFF15181D;
    private static int C_CARD = D_CARD;
    private static final int D_CARD2 = 0xFF0F1216;
    private static int C_CARD2 = D_CARD2;
    private static final int D_LINE = 0xFF2A3038;
    private static int C_LINE = D_LINE;
    private static final int D_LINE2 = 0xFF4A5560;
    private static int C_LINE2 = D_LINE2;
    private static final int D_TEXT = 0xFFEDE6D6;
    private static int C_TEXT = D_TEXT;
    private static final int D_MUTED = 0xFF98A1AB;
    private static int C_MUTED = D_MUTED;
    private static final int D_GOLD = 0xFFC9A45F;
    private static int C_GOLD = D_GOLD;
    private static final int D_GOLD_BG = 0xFF6B5330;
    private static int C_GOLD_BG = D_GOLD_BG;
    private static final int D_GOLD_HI = 0xFFA58B5C;
    private static int C_GOLD_HI = D_GOLD_HI;
    private static final int D_GOLD_LO = 0xFF3A2B16;
    private static int C_GOLD_LO = D_GOLD_LO;
    private static final int D_OPT_FILL = 0xFF363636;
    private static int C_OPT_FILL = D_OPT_FILL;
    private static final int D_OPT_LINE = 0xFF6E6E70;
    private static int C_OPT_LINE = D_OPT_LINE;
    private static final int D_GREEN = 0xFF8FB66A;
    private static int C_GREEN = D_GREEN;
    private static final int D_WARN = 0xFFE0A46A;
    private static int C_WARN = D_WARN;
    private static final int D_BAD = 0xFFD9736B;
    private static int C_BAD = D_BAD;

    // ---- the screen (portrait, 泰南风 cards; bottom nav: home / mods / tools / directory) ----

    private View[] pages = new View[4];
    private TextView[] navItems = new TextView[4];
    private FrameLayout padOverlay;
    private TextView iconBtn;
    private boolean bigIcons;
    private TextView verPill, verRange;
    private String dragModId, pickModId;
    private String pendingSaveExport;
    private EditText aiUrlBox, aiModelBox, aiKeyBox;
    private TextView aiStatus;
    private TextView[] aiBatchChips, aiThinkChips, aiErrChips;
    private int aiBatch = 25;
    private String aiThink = "medium";
    private String aiErrMode = "advice";
    private JSONArray aiChat;
    private TextView aiTransStatus;
    private TextView[] uiScaleChips;
    private TextView uiScaleNow;
    private SeekBar[] hudBars;
    private TextView[] aiTabs;
    private View[] aiPages;
    private int aiTabIndex;
    private TextView trStats, trFilterText, trTermsLine, trCount, trTermsBtn;
    private TextView migStatus;
    private TextView ddsStatus;
    private EditText trSearch;
    private LinearLayout trListBox;
    private List<TrRow> trAll = new ArrayList<TrRow>();
    private String trQuery = "";
    private String trModFilter;
    private TextView[] hudVals;
    private CheckBox hudSyncBox;
    private SeekBar uiScaleBar;
    private EditText uiScaleNum;
    private TextView uiScaleMinus, uiScalePlus;
    private float uiScaleVal = 1.85f;
    private float uiDp = 1f;
    private TextView[] launcherDpChips;
    private TextView[] toolTabs;
    private HudPreviewView uiPreview, hudPreview;
    private View[] toolScrolls;
    private LinearLayout[] toolBodies;
    private int toolTabIndex;
    private View dragHoverView;
    private boolean dragMode;
    private boolean homeNoGame;
    private int dragHoldMs;
    private AlertDialog settingsDialog;
    private static final int DRAG_HOLD_MS = 330;
    private static final class ModOrderStep
    {
        private final String kind;
        private final java.util.ArrayList<String> before;
        private final java.util.ArrayList<String> after;

        private ModOrderStep(String kind, java.util.ArrayList<String> before, java.util.ArrayList<String> after)
        {
            this.kind = kind;
            this.before = before;
            this.after = after;
        }
    }

    private final java.util.ArrayList<ModOrderStep> modHistory = new java.util.ArrayList<ModOrderStep>();
    private int modHistoryAt;
    private java.util.ArrayList<String> pendingMoveBefore;
    private boolean modHistoryApplying;
    private TextView modUndoBtn, modRedoBtn;
    private boolean dragAutoScrolling;
    private float dragAutoX, dragAutoY;
    private final Runnable dragAutoRunnable = new Runnable()
    {
        @Override
        public void run()
        {
            if (!dragAutoScrolling || dragModId == null)
            {
                dragAutoScrolling = false;
                return;
            }
            dragAutoScrollStep();
            ui.postDelayed(this, 16);
        }
    };
    private TextView selEnableBtn, selDisableBtn, selDeleteBtn;
    private boolean uiOrientLandscape;
    private TextView orientPortraitChip, orientLandscapeChip;
    private TextView dragBtn;
    private boolean uiSettingUp;
    private EditText[] hudNums;
    private boolean selMode;
    private final Set<String> sel = new HashSet<String>();
    private LinearLayout selBar;
    private TextView selCount;
    private String moveId;
    private LinearLayout moveBar;
    private TextView moveTitle;
    private LinearLayout actionsRow;
    private LinearLayout moveTop;
    private android.os.Handler rowTapHandler;
    private TextView delInactiveBtn;
    private String rowTapId;
    private Runnable rowTapRun;
    private TriBadge verBadge;
    private MemBar memBar;

    // the game builds this port is known to work on (same numbers as PortMobile's VersionNotice: OldestWorking / BuiltFor)
    private static final int GAME_MIN_BUILD = 4982;
    private static final int GAME_MAX_BUILD = 5041;
    private int tabIndex;
    private TextView homeSub;
    private TextView lastLaunch;
    private TextView[] statVal = new TextView[4];
    private TextView[] statSub = new TextView[4];
    private TextView perfState, perfSub, perfToggle, checkState, checkSub;
    private final List<Mod> perfMods = new ArrayList<Mod>();
    private int saveCount;
    private long saveBytes, memAvail, memTotal;
    private ActivityManager am;

    private static int themeColor(org.json.JSONObject c, String key, int def)
    {
        try
        {
            String v = c.optString(key, "");
            if (v == null)
            {
                return def;
            }
            v = v.trim();
            if (v.startsWith("#"))
            {
                v = v.substring(1);
            }
            if (v.length() == 6)
            {
                v = "FF" + v;
            }
            if (v.length() == 8)
            {
                return (int) Long.parseLong(v, 16);
            }
        }
        catch (Throwable ignored)
        {
        }
        return def;
    }

    private void applyThemeColors()
    {
        C_BG = D_BG;
        C_CARD = D_CARD;
        C_CARD2 = D_CARD2;
        C_LINE = D_LINE;
        C_LINE2 = D_LINE2;
        C_TEXT = D_TEXT;
        C_MUTED = D_MUTED;
        C_GOLD = D_GOLD;
        C_GOLD_BG = D_GOLD_BG;
        C_GOLD_HI = D_GOLD_HI;
        C_GOLD_LO = D_GOLD_LO;
        C_OPT_FILL = D_OPT_FILL;
        C_OPT_LINE = D_OPT_LINE;
        C_GREEN = D_GREEN;
        C_WARN = D_WARN;
        C_BAD = D_BAD;
        try
        {
            String name = getSharedPreferences("launcher", MODE_PRIVATE).getString("theme", "");
            if (name == null || name.length() == 0)
            {
                return;
            }
            File f = new File(game, "themes/" + name + "/theme.json");
            if (!f.isFile())
            {
                return;
            }
            org.json.JSONObject root = new org.json.JSONObject(read(f));
            org.json.JSONObject c = root.optJSONObject("colors");
            if (c == null)
            {
                return;
            }
            C_BG = themeColor(c, "bg", D_BG);
            C_CARD = themeColor(c, "card", D_CARD);
            C_CARD2 = themeColor(c, "card2", D_CARD2);
            C_LINE = themeColor(c, "line", D_LINE);
            C_LINE2 = themeColor(c, "line2", D_LINE2);
            C_TEXT = themeColor(c, "text", D_TEXT);
            C_MUTED = themeColor(c, "muted", D_MUTED);
            C_GOLD = themeColor(c, "gold", D_GOLD);
            C_GOLD_BG = themeColor(c, "goldBg", D_GOLD_BG);
            C_GOLD_HI = themeColor(c, "goldHi", D_GOLD_HI);
            C_GOLD_LO = themeColor(c, "goldLo", D_GOLD_LO);
            C_OPT_FILL = themeColor(c, "optFill", D_OPT_FILL);
            C_OPT_LINE = themeColor(c, "optLine", D_OPT_LINE);
            C_GREEN = themeColor(c, "green", D_GREEN);
            C_WARN = themeColor(c, "warn", D_WARN);
            C_BAD = themeColor(c, "bad", D_BAD);
        }
        catch (Throwable ignored)
        {
        }
    }

    private View buildUi()
    {
        applyThemeColors();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(C_BG);
        uiRoot = root;
        boolean land = uiOrientLandscape;
        landCompact = land;
        landTwoCol = land;

        pages = new View[5];
        pages[0] = buildHome();
        pages[1] = buildMods();
        pages[2] = buildTools();
        pages[3] = buildAi();
        landCompact = false;
        padOverlay = new FrameLayout(this);
        pages[4] = buildPadEditor();

        FrameLayout box = new FrameLayout(this);
        for (int k = 0; k < pages.length; k++)
        {
            View p = pages[k];
            if (p == null)
            {
                continue;
            }
            box.addView(p);
        }

        if (land)
        {
            // 横屏：类别导航放左边一列（像游戏内设置页），内容在右
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.HORIZONTAL);
            navBar = buildNav(true);
            wrap.addView(navBar, new LinearLayout.LayoutParams(dp(88), ViewGroup.LayoutParams.MATCH_PARENT));
            wrap.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            root.addView(wrap, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        else
        {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            navBar = buildNav(false);
            col.addView(navBar);
            root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        root.addView(padOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        try
        {
            android.graphics.Bitmap tb = loadThemeBackground(land);
            if (tb != null)
            {
                android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), tb);
                bd.setColorFilter(0x70FFFFFF, android.graphics.PorterDuff.Mode.MULTIPLY);
                root.setBackground(bd);
            }
        }
        catch (Throwable ignored)
        {
        }
        switchTab(0);
        return root;
    }

    private View buildHome()
    {
        homeNoGame = false;
        ScrollView scroll = new ScrollView(this);
        try
        {
            android.graphics.Bitmap themeBmp = loadThemeBackground(landCompact);
            if (themeBmp != null)
            {
                android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), themeBmp);
                bd.setColorFilter(0x70FFFFFF, android.graphics.PorterDuff.Mode.MULTIPLY);
                scroll.setBackground(bd);
            }
        }
        catch (Throwable ignored)
        {
        }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(12), dp(14), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 横屏：主页分两栏（左：实例 + 统计；右：启动准备 + 虚拟按键）
        boolean twoCol = landCompact;
        LinearLayout colL = null;
        LinearLayout colR = null;
        if (twoCol)
        {
            LinearLayout cols = new LinearLayout(this);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpL.rightMargin = dp(6);
            colL = new LinearLayout(this);
            colL.setOrientation(LinearLayout.VERTICAL);
            cols.addView(colL, lpL);
            LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpR.leftMargin = dp(6);
            colR = new LinearLayout(this);
            colR.setOrientation(LinearLayout.VERTICAL);
            cols.addView(colR, lpR);
            body.addView(cols, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        android.view.View icon;
        android.graphics.Bitmap iconBmp = null;
        try
        {
            java.io.File iconFile = null;
            String tn = getSharedPreferences("launcher", MODE_PRIVATE).getString("theme", "");
            if (tn != null && tn.length() > 0)
            {
                File td = new File(game, "themes/" + tn);
                File tm = new File(td, "mascot.png");
                if (!tm.isFile())
                {
                    tm = new File(td, "logo.png");
                }
                if (tm.isFile())
                {
                    iconFile = tm;
                }
            }
            if (iconFile == null)
            {
                iconFile = new java.io.File(game, "rimduck_icon.png");
            }
            if (iconFile.isFile())
            {
                iconBmp = android.graphics.BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            }
        }
        catch (Throwable ignored)
        {
        }
        if (iconBmp != null)
        {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageBitmap(iconBmp);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(option(false));
            icon = iv;
        }
        else
        {
            TextView iconTv = tv("P17", 11, C_GOLD, true);
            iconTv.setGravity(Gravity.CENTER);
            iconTv.setBackground(option(false));
            icon = iconTv;
        }
        head.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(10), 0, 0, 0);
        titles.addView(tv("Port17: RimDuck", 20, C_TEXT, true));
        homeSub = tv("读取中…", 12, C_MUTED, false);
        status = homeSub;
        titles.addView(homeSub);
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView homeSetBtn = btnSmall("设置", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showPageSettings();
            }
        });
        LinearLayout.LayoutParams homeSetLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        homeSetLp.rightMargin = dp(6);
        head.addView(homeSetBtn, homeSetLp);
        head.addView(btnBright("关于", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showCredits();
            }
        }));

        boolean gameReady = new File(game, "port-setup.txt").isFile() || new File(game, "Assembly-CSharp.dll").isFile();
        if (!gameReady)
        {
            homeNoGame = true;
            LinearLayout empty = card();
            empty.addView(tv("尚未添加游戏", 22, C_GOLD, true));
            empty.addView(tv("这个启动包不含游戏本体。请导入你自己拥有的 RimWorld 1.7 游戏文件（zip 压缩包或文件夹）。\n导入完成前，模组/工具/AI 等游戏相关功能暂不可用。", 12, C_MUTED, false));
            TextView addGameBtn = btnPrimary("添加游戏", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    startAddGameImport();
                }
            });
            LinearLayout.LayoutParams agp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
            agp.topMargin = dp(14);
            empty.addView(addGameBtn, agp);
            empty.addView(tv("之后也可以在「工具 → 重新导入游戏」里更换版本，存档/设置/模组会保留。", 11, C_MUTED, false));
            if (twoCol)
            {
                colL.addView(empty);
            }
            else
            {
                body.addView(empty);
            }
            return scroll;
        }
        // 当前实例
        LinearLayout card = card();
        LinearLayout line = row();
        line.addView(tv("●", 9, C_GREEN, false));
        TextView now = tv("当前实例", 12, C_GOLD, true);
        now.setPadding(dp(5), 0, 0, 0);
        line.addView(now);
        line.addView(spacer(), new LinearLayout.LayoutParams(0, 1, 1f));
        verPill = pillText(gameVersion(), C_CARD2, C_GOLD, C_LINE2, 12);
        line.addView(verPill);
        verBadge = new TriBadge(this);
        verBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams vbp = new LinearLayout.LayoutParams(dp(22), dp(22));
        vbp.leftMargin = dp(6);
        line.addView(verBadge, vbp);
        card.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        verRange = tv("", 11, C_MUTED, false);
        LinearLayout.LayoutParams vrp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vrp.topMargin = dp(2);
        card.addView(verRange, vrp);
        card.addView(tv("RimWorld", 26, C_TEXT, true));
        lastLaunch = tv("", 12, C_MUTED, false);
        card.addView(lastLaunch);
        TextView go = btnPrimary("立即启动", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                saveAndStart(false);
            }
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        gp.topMargin = dp(12);
        card.addView(go, gp);
        LinearLayout sec = row();
        sec.setPadding(0, dp(8), 0, 0);
        TextView sortBtn = btnBox("智能排序", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                smartSort();
            }
        });
        LinearLayout.LayoutParams wp1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        wp1.rightMargin = dp(5);
        sec.addView(sortBtn, wp1);
        TextView safeBtn = btnBox("安全启动", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                confirmSafeStart();
            }
        });
        LinearLayout.LayoutParams wp2 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        wp2.leftMargin = dp(5);
        sec.addView(safeBtn, wp2);
        card.addView(sec, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (twoCol)
        {
            colL.addView(card);
        }
        else
        {
            body.addView(card);
        }

        // 统计卡 2x2
        LinearLayout r1 = row();
        LinearLayout.LayoutParams cw0 = colWeight();
        cw0.leftMargin = dp(5);
        cw0.rightMargin = dp(5);
        r1.addView(statCard(0, "模组"), colWeight());
        r1.addView(statCard(1, "存档"), colWeight());
        if (twoCol)
        {
            colL.addView(r1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        else
        {
            body.addView(r1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        LinearLayout memCard = statCard(2, "可用内存");
        memBar = new MemBar(this);
        LinearLayout.LayoutParams mbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        mbp.topMargin = dp(6);
        memCard.addView(memBar, mbp);
        LinearLayout r2 = row();
        r2.addView(memCard, colWeight());
        r2.addView(statCard(3, "启动前检查"), colWeight());
        if (twoCol)
        {
            colL.addView(r2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        else
        {
            body.addView(r2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 启动准备
        LinearLayout prep = card();
        prep.addView(tv("启动准备与性能", 16, C_TEXT, true));
        LinearLayout prow = row();
        LinearLayout pleft = new LinearLayout(this);
        pleft.setOrientation(LinearLayout.VERTICAL);
        perfState = tv("性能优化模组", 14, C_TEXT, false);
        perfSub = tv("", 11, C_MUTED, false);
        pleft.addView(perfState);
        pleft.addView(perfSub);
        prow.addView(pleft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        perfToggle = pillText("开启", C_CARD2, C_GOLD, C_LINE2, 18);
        perfToggle.setPadding(dp(14), dp(8), dp(14), dp(8));
        perfToggle.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                togglePerfMods();
            }
        });
        prow.addView(perfToggle);
        prep.addView(prow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        prep.addView(divider());

        checkState = tv("正常", 14, C_TEXT, false);
        checkSub = tv("启动前检查（缺依赖 / 未标 1.7 / 缺文件夹）", 11, C_MUTED, false);
        LinearLayout crow = clickableRow(checkState, checkSub, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showIssues();
            }
        });
        prep.addView(crow);
        prep.addView(divider());

        LinearLayout drow = clickableRow(tv("数据目录", 14, C_TEXT, false), tv("files · 在「工具」里查看", 11, C_MUTED, false), new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                switchTab(2);
            }
        });
        prep.addView(drow);
        if (twoCol)
        {
            colR.addView(prep);
        }
        else
        {
            body.addView(prep);
        }

        // 虚拟按键：版面小预览，点开进启动器里的编辑器
        LinearLayout padCard = card();
        LinearLayout ptop = row();
        ptop.addView(tv("虚拟按键", 16, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ptop.addView(tv("编辑 ›", 13, C_GOLD, true));
        padCard.addView(ptop, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        padSub = tv("", 11, C_MUTED, false);
        padCard.addView(padSub);
        padMini = new PadPreview(false);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.topMargin = dp(8);
        padCard.addView(padMini, mp);
        padCard.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                padMode = 0;
                if (!padLoaded)
                {
                    padLoad();
                }
                padRefreshSelection();
                applyPadMode();
                switchTab(4);
            }
        });
        if (twoCol)
        {
            colR.addView(padCard);
        }
        else
        {
            body.addView(padCard);
        }
        return scroll;
    }

    private View buildMods()
    {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(10), dp(12), dp(8));

        // summary: 已启用 N / 全部 + health (tap for the diagnose dialog)
        LinearLayout top = card();
        LinearLayout l1 = row();
        summary = tv("已启用 — / —", 16, C_TEXT, true);
        l1.addView(summary, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        iconBtn = tv(bigIcons ? "图标：大图" : "图标：小图", 11, C_MUTED, false);
        iconBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
        iconBtn.setBackground(option(false));
        iconBtn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                bigIcons = !bigIcons;
                getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("bigIcons", bigIcons).apply();
                iconBtn.setText(bigIcons ? "图标：大图" : "图标：小图");
                if (modAdapter != null)
                {
                    modAdapter.notifyDataSetChanged();
                }
            }
        });
        LinearLayout.LayoutParams ibp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ibp.rightMargin = dp(6);
        l1.addView(iconBtn, ibp);
        health = pillText("健康", C_CARD2, C_GREEN, C_LINE2, 6);
        health.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                diagnoseDialog();
            }
        });
        l1.addView(health);
        modUndoBtn = btnSmall("↶ 回退", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                undoModOrder();
            }
        });
        modUndoBtn.setOnLongClickListener(new View.OnLongClickListener()
        {
            @Override
            public boolean onLongClick(View v)
            {
                modHistoryScopeDialog(true);
                return true;
            }
        });
        l1.addView(modUndoBtn);
        modRedoBtn = btnSmall("↷ 前进", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                redoModOrder();
            }
        });
        modRedoBtn.setOnLongClickListener(new View.OnLongClickListener()
        {
            @Override
            public boolean onLongClick(View v)
            {
                modHistoryScopeDialog(false);
                return true;
            }
        });
        l1.addView(modRedoBtn);
        TextView modSetBtn = btnSmall("设置", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showPageSettings();
            }
        });
        LinearLayout.LayoutParams modSetLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modSetLp.leftMargin = dp(6);
        l1.addView(modSetBtn, modSetLp);
        updateModHistoryButtons();
        top.addView(l1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout actions = row();
        actions.setPadding(0, dp(6), 0, 0);
        actions.addView(btnSmall("智能排序", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                smartSort();
            }
        }), btnSmallWeight());
        actions.addView(btnSmall("快照", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                snapshotChoice();
            }
        }), btnSmallWeight());
        actions.addView(btnSmall("导入模组", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                importMenu();
            }
        }), btnSmallWeight());
        dragBtn = btnSmall("拖动", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                dragMode = !dragMode;
                if (dragBtn != null)
                {
                    dragBtn.setText(dragMode ? "拖动：开" : "拖动");
                    dragBtn.setTextColor(dragMode ? C_GOLD : C_TEXT);
                }
                toast(dragMode ? "拖动模式：直接拖动；单击不打开详情，双击启停" : "拖动模式已关");
                if (modAdapter != null)
                {
                    modAdapter.notifyDataSetChanged();
                }
            }
        });
        actions.addView(dragBtn, btnSmallWeight());
        actions.addView(btnSmall("批量管理", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                enterSelMode();
            }
        }), btnSmallWeight());
        actionsRow = actions;
        top.addView(actions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        moveTop = row();
        moveTop.setPadding(0, dp(6), 0, 0);
        moveTop.addView(btnSmall("放最上面", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                moveEdge(true);
            }
        }), btnSmallWeight());
        moveTop.addView(btnSmall("放最下面", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                moveEdge(false);
            }
        }), btnSmallWeight());
        moveTop.addView(btnSmall("DLC后", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                moveAfterOfficial();
            }
        }), btnSmallWeight());
        moveTop.addView(btnSmall("指定#", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                moveToNumber();
            }
        }), btnSmallWeight());
        moveTop.addView(btnSmall("取消", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                moveId = null;
                refreshLists();
            }
        }), btnSmallWeight());
        moveTop.setVisibility(View.GONE);
        top.addView(moveTop, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wsNotice = tv("", 12, C_GOLD, true);
        wsNotice.setPadding(0, dp(8), 0, dp(2));
        wsNotice.setVisibility(View.GONE);
        wsNotice.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showWsNoticeDialog();
            }
        });
        LinearLayout wsRow = landCompact ? actions : row();
        if (!landCompact)
        {
            wsRow.setPadding(0, dp(6), 0, 0);
        }
        wsRow.addView(btnSmall("创意工坊…", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                openWorkshopPage();
            }
        }), btnSmallWeight());
        wsRow.addView(btnSmall("检查工坊更新", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                checkWorkshopUpdates();
            }
        }), btnSmallWeight());
        if (!landCompact)
        {
            top.addView(wsRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (landCompact)
        {
            LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(dp(150), dp(32));
            svlp.leftMargin = dp(6);
            l1.addView(btnPrimary("保存并打开游戏", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    saveAndStart(false);
                }
            }), svlp);
        }
        else
        {
            LinearLayout saveRow = row();
            saveRow.setPadding(0, dp(6), 0, 0);
            saveRow.addView(btnPrimary("保存并打开游戏", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    saveAndStart(false);
                }
            }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            top.addView(saveRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        root.addView(top);

        // 已启用 / 未启用 分段
        LinearLayout tabs = row();
        tabs.setPadding(0, dp(8), 0, 0);
        modTabsRow = tabs;
        tabActive = btnTab("已启用 (0)", true, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                modTab = 0;
                refreshLists();
                refreshSelButtons();
                if (modList != null)
                {
                    modList.setSelection(0);
                }
            }
        });
        tabInactive = btnTab("未启用 (0)", false, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                modTab = 1;
                refreshLists();
                refreshSelButtons();
                if (modList != null)
                {
                    modList.setSelection(0);
                }
            }
        });
        LinearLayout.LayoutParams tp1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        tp1.rightMargin = dp(4);
        LinearLayout.LayoutParams tp2 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        tp2.leftMargin = dp(4);
        tabs.addView(tabActive, tp1);
        tabs.addView(tabInactive, tp2);
        if (landCompact)
        {
            tabs.setVisibility(View.GONE);
        }
        root.addView(tabs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        delInactiveBtn = btnSmall("删除所有未启用模组", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                deleteAllInactive();
            }
        });
        delInactiveBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams dip = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dip.topMargin = dp(6);
        root.addView(delInactiveBtn, dip);

        // filter chips
        LinearLayout chips = row();
        chips.setPadding(0, dp(6), 0, 0);
        chipAll = chip("全部", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                modFilter = 0;
                refreshLists();
            }
        });
        chipBad = chip("异常", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                modFilter = 1;
                refreshLists();
            }
        });
        chipDll = chip("含DLL", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                modFilter = 2;
                refreshLists();
            }
        });
        LinearLayout.LayoutParams cp1 = new LinearLayout.LayoutParams(0, dp(32), 1f);
        cp1.rightMargin = dp(4);
        LinearLayout.LayoutParams cp2 = new LinearLayout.LayoutParams(0, dp(32), 1f);
        cp2.leftMargin = dp(4);
        cp2.rightMargin = dp(4);
        LinearLayout.LayoutParams cp3 = new LinearLayout.LayoutParams(0, dp(32), 1f);
        cp3.leftMargin = dp(4);
        chips.addView(chipAll, cp1);
        chips.addView(chipBad, cp2);
        chips.addView(chipDll, cp3);
        if (!landCompact)
        {
            root.addView(chips, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        search = new EditText(this);
        search.setHint("筛选已启用 / ID / #序号…");
        search.setSingleLine(true);
        search.setTextSize(13);
        search.setTextColor(C_TEXT);
        search.setHintTextColor(0xFF6A7480);
        search.setBackground(frame(C_CARD2, C_LINE, 4, false));
        search.setPadding(dp(10), 0, dp(10), 0);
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
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(landCompact ? 34 : 40));
        sp.topMargin = dp(landCompact ? 4 : 6);
        root.addView(search, sp);

        selBar = new LinearLayout(this);
        selBar.setOrientation(LinearLayout.VERTICAL);
        selBar.setBackground(frame(C_CARD2, C_GOLD, 4, false));
        selBar.setPadding(dp(8), dp(6), dp(8), dp(6));
        selCount = tv("已选 0 个", 12, C_GOLD, true);
        selBar.addView(selCount);
        LinearLayout selBtns = row();
        selBtns.setPadding(0, dp(4), 0, 0);
        selEnableBtn = btnBox("启用", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                bulkEnable();
            }
        });
        selBtns.addView(selEnableBtn, btnWeight());
        selDisableBtn = btnBox("禁用", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                bulkDisable();
            }
        });
        selBtns.addView(selDisableBtn, btnWeight());
        selDeleteBtn = btnBox("删除", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                bulkDelete();
            }
        });
        selBtns.addView(selDeleteBtn, btnWeight());
        selBtns.addView(btnBox("取消", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                exitSelMode();
            }
        }), btnWeight());
        selBar.addView(selBtns);
        selBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbp.topMargin = dp(6);
        root.addView(selBar, sbp);

        TextView hintTv = tv("单击简介 · 双击启用 / 停用 · 长按可调整排序 · 拖动模式下直接拖动（单击不打开详情）", 11, C_MUTED, false);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(6);
        if (!landCompact)
        {
            root.addView(hintTv, hp);
        }

        modList = new ListView(this);
        modList.setBackgroundColor(C_CARD);
        modList.setDivider(new android.graphics.drawable.ColorDrawable(C_CARD));
        modList.setDividerHeight(dp(3));
        modAdapter = new ModAdapter(landCompact ? 0 : -1);
        modList.setAdapter(modAdapter);
        modList.setOnDragListener(new View.OnDragListener()
        {
            @Override
            public boolean onDrag(View v, DragEvent event)
            {
                return modDragEvent(event);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = dp(6);
        if (landCompact)
        {
            landTwoLists = true;
            modList2 = new ListView(this);
            modList2.setBackgroundColor(C_CARD);
            modList2.setDivider(new android.graphics.drawable.ColorDrawable(C_CARD));
            modList2.setDividerHeight(dp(3));
            modAdapter2 = new ModAdapter(1);
            modList2.setAdapter(modAdapter2);
            LinearLayout cols = new LinearLayout(this);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            colActiveHead = tv("已启用 (0)", 13, C_GOLD, true);
            colActiveHead.setPadding(dp(6), dp(2), dp(6), dp(4));
            left.addView(colActiveHead);
            left.addView(modList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            colInactiveHead = tv("未启用 (0)", 13, C_MUTED, true);
            colInactiveHead.setPadding(dp(6), dp(2), dp(6), dp(4));
            right.addView(colInactiveHead);
            right.addView(modList2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            llp.rightMargin = dp(4);
            cols.addView(left, llp);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            rlp.leftMargin = dp(4);
            cols.addView(right, rlp);
            root.addView(cols, lp);
        }
        else
        {
            root.addView(modList, lp);
        }
        return root;
    }

    private static final String[] TOOL_KEYS = { "look", "launcher", "ui", "hud", "snap", "cfg", "rml", "log", "moddata", "dds", "sorthelp", "save", "mig", "dirs" };
    private static final String[] TOOL_NAMES = { "边框与鼠标贴纸", "启动器界面大小", "界面缩放（游戏 UI）", "HUD 分区缩放", "快照（模组排序）", "配置", "RML 排序文件", "日志", "模组数据", "贴图压缩（PNG→DDS）", "排序说明", "存档", "数据迁移 / 备份", "数据目录" };
    private static final int[] TOOL_CAT = { 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2 };
    private static final String[] TOOL_CAT_NAMES = { "游戏相关", "模组相关", "数据相关" };

    private boolean toolSortMode;
    private TextView toolSortBtn;

    private void updateToolSortBtn()
    {
        if (toolSortBtn == null)
        {
            return;
        }
        toolSortBtn.setText(toolSortMode ? "排序中" : "排序");
        toolSortBtn.setAlpha(toolSortMode ? 0.4f : 1f);
    }

    private void applyToolSwap(View wrap, int my, int target)
    {
        android.view.ViewGroup parent = (android.view.ViewGroup)wrap.getParent();
        if (parent == null || my < 0 || target < 0)
        {
            return;
        }
        List<String> seq = new ArrayList<String>();
        for (int i = 0; i < parent.getChildCount(); i++)
        {
            Object tg = parent.getChildAt(i).getTag();
            if (tg instanceof String)
            {
                seq.add((String)tg);
            }
        }
        if (my >= seq.size() || target >= seq.size() || my == target)
        {
            return;
        }
        String moved = seq.remove(my);
        seq.add(Math.min(target, seq.size()), moved);
        List<String> order = toolOrderKeys();
        int si = 0;
        for (int i = 0; i < order.size(); i++)
        {
            int ki = toolKeyIndex(order.get(i));
            if (ki >= 0 && TOOL_CAT[ki] == toolTabIndex && si < seq.size())
            {
                order.set(i, seq.get(si++));
            }
        }
        StringBuilder jb = new StringBuilder();
        for (int i = 0; i < order.size(); i++)
        {
            if (i > 0)
            {
                jb.append(',');
            }
            jb.append(order.get(i));
        }
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("toolOrder", jb.toString()).apply();
    }

    private void saveToolOrder(View wrap)
    {
        android.view.ViewGroup parent = (android.view.ViewGroup)wrap.getParent();
        if (parent == null)
        {
            return;
        }
        List<String> order = toolOrderKeys();
        List<String> seq = new ArrayList<String>();
        for (int i = 0; i < parent.getChildCount(); i++)
        {
            Object tg = parent.getChildAt(i).getTag();
            if (tg instanceof String)
            {
                seq.add((String)tg);
            }
        }
        int si = 0;
        for (int i = 0; i < order.size(); i++)
        {
            int ki = toolKeyIndex(order.get(i));
            if (ki >= 0 && TOOL_CAT[ki] == toolTabIndex && si < seq.size())
            {
                order.set(i, seq.get(si++));
            }
        }
        StringBuilder jb = new StringBuilder();
        for (int i = 0; i < order.size(); i++)
        {
            if (i > 0)
            {
                jb.append(',');
            }
            jb.append(order.get(i));
        }
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("toolOrder", jb.toString()).apply();
    }

    private void attachToolDrag(final View v)
    {
        v.setOnTouchListener(new android.view.View.OnTouchListener()
        {
            float downY;
            boolean dragging;

            @Override
            public boolean onTouch(View view, android.view.MotionEvent ev)
            {
                android.view.ViewGroup parent = (android.view.ViewGroup)view.getParent();
                if (parent == null)
                {
                    return false;
                }
                int a = ev.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN)
                {
                    downY = ev.getRawY();
                    dragging = false;
                    return true;
                }
                if (a == android.view.MotionEvent.ACTION_MOVE)
                {
                    if (!dragging && Math.abs(ev.getRawY() - downY) > dp(6))
                    {
                        dragging = true;
                    }
                    if (dragging)
                    {
                        int[] loc = new int[2];
                        parent.getLocationOnScreen(loc);
                        float py = ev.getRawY() - loc[1];
                        int my = parent.indexOfChild(view);
                        int target = -1;
                        for (int i = 0; i < parent.getChildCount(); i++)
                        {
                            if (i == my)
                            {
                                continue;
                            }
                            View ch = parent.getChildAt(i);
                            float mid = ch.getTop() + ch.getHeight() * 0.5f;
                            if (i > my && py > mid)
                            {
                                target = i;
                            }
                            if (i < my && py < mid)
                            {
                                target = i;
                                break;
                            }
                        }
                        if (target >= 0 && target != my)
                        {
                            parent.removeView(view);
                            int at = target;
                            if (at > my && at >= parent.getChildCount())
                            {
                                at = parent.getChildCount() - 1;
                            }
                            if (at > parent.getChildCount())
                            {
                                at = parent.getChildCount();
                            }
                            if (at < 0)
                            {
                                at = 0;
                            }
                            parent.addView(view, at);
                        }
                    }
                    return true;
                }
                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL)
                {
                    if (dragging)
                    {
                        dragging = false;
                        List<String> order = toolOrderKeys();
                        List<String> seq = new ArrayList<String>();
                        for (int i = 0; i < parent.getChildCount(); i++)
                        {
                            Object tg = parent.getChildAt(i).getTag();
                            if (tg instanceof String)
                            {
                                seq.add((String)tg);
                            }
                        }
                        int si = 0;
                        for (int i = 0; i < order.size(); i++)
                        {
                            int ki = toolKeyIndex(order.get(i));
                            if (ki >= 0 && TOOL_CAT[ki] == toolTabIndex && si < seq.size())
                            {
                                order.set(i, seq.get(si++));
                            }
                        }
                        StringBuilder jb = new StringBuilder();
                        for (int i = 0; i < order.size(); i++)
                        {
                            if (i > 0)
                            {
                                jb.append(',');
                            }
                            jb.append(order.get(i));
                        }
                        getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("toolOrder", jb.toString()).apply();
                        v.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                renderToolTabs();
                            }
                        });
                    }
                    return true;
                }
                return true;
            }
        });
    }

    private View buildTools()
    {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(10), dp(14), 0);
        LinearLayout head = row();
        head.addView(tv("工具", 16, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView toolSetBtn = btnTab("设置", false, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showPageSettings();
            }
        });
        toolSetBtn.setMinWidth(dp(58));
        toolSetBtn.setGravity(Gravity.CENTER);
        head.addView(toolSetBtn);
        toolSetBtn = null;
        toolSortBtn = btnTab("排序", false, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                toolSortMode = !toolSortMode;
                updateToolSortBtn();
                renderToolTabs();
                if (toolSortMode)
                {
                    toast("排序模式：按住工具上下拖动，改完再点「排序中」退出");
                }
            }
        });
        toolSortBtn.setMinWidth(dp(76));
        toolSortBtn.setGravity(Gravity.CENTER);
        head.addView(toolSortBtn);
        root.addView(head);
        LinearLayout tabs = row();
        tabs.setPadding(0, dp(8), 0, 0);
        toolTabs = new TextView[3];
        toolScrolls = new View[3];
        toolBodies = new LinearLayout[3];
        for (int i = 0; i < 3; i++)
        {
            final int idx = i;
            toolTabs[i] = btnTab(TOOL_CAT_NAMES[i], false, new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    toolSwitchTab(idx);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(40), 1f);
            p.setMargins(dp(2), 0, dp(2), 0);
            tabs.addView(toolTabs[i], p);
        }
        root.addView(tabs);
        FrameLayout box = new FrameLayout(this);
        for (int i = 0; i < 3; i++)
        {
            ScrollView sc = new ScrollView(this);
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setPadding(0, dp(10), 0, dp(18));
            sc.addView(b, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            toolScrolls[i] = sc;
            toolBodies[i] = b;
            box.addView(sc);
        }
        root.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        renderToolTabs();
        toolSwitchTab(toolTabIndex);
        return root;
    }

    private void toolSwitchTab(int i)
    {
        toolTabIndex = i;
        if (toolScrolls != null)
        {
            for (int k = 0; k < toolScrolls.length; k++)
            {
                if (toolScrolls[k] != null)
                {
                    toolScrolls[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
                }
            }
        }
        if (toolTabs != null)
        {
            for (int k = 0; k < toolTabs.length; k++)
            {
                if (toolTabs[k] != null)
                {
                    styleTab(toolTabs[k], k == i);
                }
            }
        }
    }

    private static int toolKeyIndex(String key)
    {
        for (int i = 0; i < TOOL_KEYS.length; i++)
        {
            if (TOOL_KEYS[i].equals(key))
            {
                return i;
            }
        }
        return -1;
    }

    private List<String> toolOrderKeys()
    {
        List<String> out = new ArrayList<String>();
        String saved = getSharedPreferences("launcher", MODE_PRIVATE).getString("toolOrder", "");
        if (saved != null && saved.length() > 0)
        {
            for (String s : saved.split(","))
            {
                String k = s.trim();
                if (toolKeyIndex(k) >= 0 && !out.contains(k))
                {
                    out.add(k);
                }
            }
        }
        for (String k : TOOL_KEYS)
        {
            if (!out.contains(k))
            {
                out.add(k);
            }
        }
        return out;
    }

    private void renderToolTabs()
    {
        if (toolBodies == null)
        {
            return;
        }
        if (toolScrolls != null)
        {
            for (int ti = 0; ti < toolScrolls.length; ti++)
            {
                if (toolScrolls[ti] instanceof android.widget.ScrollView)
                {
                    android.widget.ScrollView sct = (android.widget.ScrollView)toolScrolls[ti];
                    sct.setVerticalScrollBarEnabled(false);
                }
            }
        }
        List<String> order = toolOrderKeys();
        for (int tb = 0; tb < toolBodies.length; tb++)
        {
            LinearLayout b = toolBodies[tb];
            if (b == null)
            {
                continue;
            }
            b.removeAllViews();
            boolean two = landTwoCol && !toolSortMode;
            b.setOrientation(two ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            LinearLayout tcolA = null;
            LinearLayout tcolB = null;
            if (two)
            {
                tcolA = new LinearLayout(this);
                tcolA.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams tla = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tla.rightMargin = dp(6);
                b.addView(tcolA, tla);
                tcolB = new LinearLayout(this);
                tcolB.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams tlb = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tlb.leftMargin = dp(6);
                b.addView(tcolB, tlb);
            }
            for (String k : order)
            {
                int idx = toolKeyIndex(k);
                if (idx < 0 || TOOL_CAT[idx] != tb)
                {
                    continue;
                }
                View card2 = toolSection(k);
                if (card2 != null)
                {
                    if (toolSortMode)
                    {
                        final FrameLayout wrap = new FrameLayout(this);
                        wrap.setTag(k);
                        wrap.setBackground(frame(0x00000000, C_GOLD, 8, true));
                        wrap.setPadding(dp(4), dp(4), dp(4), dp(4));
                        card2.setAlpha(0.45f);
                        wrap.addView(card2, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                        // 盖一层灰 + 吃触摸：里面的工具按钮全部静默；未长按时滑动＝滚动；长按 350ms 后可拖，松手才换位
                        final android.view.View overlay = new android.view.View(this)
                        {
                            float lastY;
                            boolean dragging;
                            boolean timerDone;
                            boolean downSeen;
                            final Runnable lp = new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    timerDone = true;
                                    // 选中（可拖动）的那个高亮、恢复不透明；其余保持灰暗
                                    wrap.setBackground(frame(0x66B08A3C, C_GOLD, 8, true));
                                    card2.setAlpha(1f);
                                }
                            };

                            @Override
                            public boolean onTouchEvent(android.view.MotionEvent ev)
                            {
                                float y = ev.getRawY();
                                int a = ev.getActionMasked();
                                if (a == android.view.MotionEvent.ACTION_DOWN)
                                {
                                    lastY = y;
                                    dragging = false;
                                    timerDone = false;
                                    downSeen = true;
                                    removeCallbacks(lp);
                                    postDelayed(lp, 500);
                                    return true;
                                }
                                if (!downSeen)
                                {
                                    return true;
                                }
                                if (a == android.view.MotionEvent.ACTION_MOVE)
                                {
                                    android.view.ViewGroup parent = (android.view.ViewGroup)wrap.getParent();
                                    if (!timerDone)
                                    {
                                        float dy = lastY - y;
                                        lastY = y;
                                        if (parent != null)
                                        {
                                            android.view.ViewParent sp = parent.getParent();
                                            if (sp instanceof android.widget.ScrollView)
                                            {
                                                ((android.widget.ScrollView)sp).scrollBy(0, (int)dy);
                                            }
                                        }
                                        return true;
                                    }
                                    if (parent != null)
                                    {
                                        dragging = true;
                                        parent.requestDisallowInterceptTouchEvent(true);
                                    }
                                    return true;
                                }
                                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL)
                                {
                                    removeCallbacks(lp);
                                    downSeen = false;
                                    if (!dragging && timerDone)
                                    {
                                        wrap.setBackground(frame(0x00000000, C_GOLD, 8, true));
                                        card2.setAlpha(0.45f);
                                    }
                                    if (dragging)
                                    {
                                        dragging = false;
                                        android.view.ViewGroup parent = (android.view.ViewGroup)wrap.getParent();
                                        if (parent != null)
                                        {
                                            parent.requestDisallowInterceptTouchEvent(false);
                                            int[] loc = new int[2];
                                            parent.getLocationOnScreen(loc);
                                            float py = y - loc[1];
                                            int my = parent.indexOfChild(wrap);
                                            int target = -1;
                                            for (int i = 0; i < parent.getChildCount(); i++)
                                            {
                                                if (i == my)
                                                {
                                                    continue;
                                                }
                                                android.view.View ch = parent.getChildAt(i);
                                                float mid = ch.getTop() + ch.getHeight() * 0.5f;
                                                if (i > my && py > mid)
                                                {
                                                    target = i;
                                                }
                                                if (i < my && py < mid)
                                                {
                                                    target = i;
                                                    break;
                                                }
                                            }
                                            if (target >= 0 && target != my)
                                            {
                                                applyToolSwap(wrap, my, target);
                                            }
                                        }
                                        postDelayed(new Runnable()
                                        {
                                            @Override
                                            public void run()
                                            {
                                                renderToolTabs();
                                            }
                                        }, 60);
                                    }
                                    return true;
                                }
                                return true;
                            }
                        };
                        overlay.setBackgroundColor(0x55000000);
                        wrap.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        wlp.topMargin = dp(6);
                        b.addView(wrap, wlp);
                    }
                    else if (two)
                    {
                        if (tcolA.getChildCount() <= tcolB.getChildCount())
                        {
                            tcolA.addView(card2);
                        }
                        else
                        {
                            tcolB.addView(card2);
                        }
                    }
                    else
                    {
                        b.addView(card2);
                    }
                }
            }
        }
    }

    private View toolSection(String key)
    {
        if ("look".equals(key)) return toolLook();
        if ("launcher".equals(key)) return toolLauncher();
        if ("ui".equals(key)) return toolUi();
        if ("hud".equals(key)) return toolHud();
        if ("snap".equals(key)) return toolSnap();
        if ("cfg".equals(key)) return toolCfg();
        if ("rml".equals(key)) return toolRml();
        if ("log".equals(key)) return toolLog();
        if ("moddata".equals(key)) return toolModdata();
        if ("dds".equals(key)) return toolDds();
        if ("sorthelp".equals(key)) return toolSorthelp();
        if ("save".equals(key)) return toolSave();
        if ("mig".equals(key)) return toolMig();
        if ("dirs".equals(key)) return toolDirs();
        return null;
    }

    private View toolDds()
    {
        LinearLayout c = card();
        c.addView(tv("贴图压缩（PNG→DDS）", 13, C_GOLD, true));
        c.addView(tv("把模组里的 PNG 贴图压成 BC 格式的 .dds（同目录同名）。1.7 引擎的 ModDdsLoader 会用 .dds 盖住同名 PNG，显存/内存更省。试验性：转换后进游戏看贴图是否正常，异常就点「清除生成的 DDS」。", 11, C_MUTED, false));
        LinearLayout r = row();
        r.setPadding(0, dp(8), 0, 0);
        r.addView(btnBox("选择模组并转换…", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                ddsPickMods();
            }
        }), btnWeight());
        r.addView(btnBox("清除生成的 DDS", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                ddsClean();
            }
        }), btnWeight());
        c.addView(r);
        LinearLayout rv = row();
        rv.setPadding(0, dp(6), 0, 0);
        rv.addView(btnBox("贴图显存排行 / 压缩对比…", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                ddsVramReport();
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        c.addView(rv);
        ddsStatus = tv("", 11, C_MUTED, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(4);
        c.addView(ddsStatus, p);
        return c;
    }

    private int countPng(File dir)
    {
        int n = 0;
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return 0;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                n += countPng(f);
            }
            else if (f.getName().toLowerCase(Locale.US).endsWith(".png"))
            {
                n++;
            }
        }
        return n;
    }

    private void collectPng(File dir, List<File> out)
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                collectPng(f, out);
            }
            else if (f.getName().toLowerCase(Locale.US).endsWith(".png"))
            {
                out.add(f);
            }
        }
    }

    private void ddsPickMods()
    {
        final List<Mod> list = new ArrayList<Mod>();
        final List<String> labels = new ArrayList<String>();
        for (Mod m : mods)
        {
            if (m.dir != null && m.dir.isDirectory())
            {
                int n = countPng(m.dir);
                if (n > 0)
                {
                    list.add(m);
                    labels.add(m.name + "（" + n + " PNG）");
                }
            }
        }
        if (list.isEmpty())
        {
            toast("没有找到带 PNG 贴图的模组");
            return;
        }
        final boolean[] checked = new boolean[list.size()];
        new AlertDialog.Builder(this)
            .setTitle("贴图转 DDS：选模组")
            .setMultiChoiceItems(labels.toArray(new String[labels.size()]), checked, new DialogInterface.OnMultiChoiceClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w, boolean on)
                {
                    checked[w] = on;
                }
            })
            .setPositiveButton("开始转换", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    List<Mod> pick = new ArrayList<Mod>();
                    for (int i = 0; i < list.size(); i++)
                    {
                        if (checked[i])
                        {
                            pick.add(list.get(i));
                        }
                    }
                    if (pick.isEmpty())
                    {
                        toast("没有选模组");
                        return;
                    }
                    ddsRun(pick);
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void ddsRun(final List<Mod> pick)
    {
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final int[] cnt = { 0, 0, 0 };
                final Set<String> made = new HashSet<String>();
                try
                {
                    File listFile = new File(game, "portdds.txt");
                    if (listFile.isFile())
                    {
                        for (String l : read(listFile).split("\n"))
                        {
                            if (l.trim().length() > 0)
                            {
                                made.add(l.trim());
                            }
                        }
                    }
                    final List<File> pngs = new ArrayList<File>();
                    for (Mod m : pick)
                    {
                        if (m.dir != null)
                        {
                            collectPng(m.dir, pngs);
                        }
                    }
                    cnt[2] = pngs.size();
                    for (int i = 0; i < pngs.size(); i++)
                    {
                        final File png = pngs.get(i);
                        final String nm = png.getName();
                        final int done = cnt[0];
                        final int tot = cnt[2];
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                if (ddsStatus != null)
                                {
                                    ddsStatus.setText("转换中 " + done + " / " + tot + "：" + nm);
                                }
                            }
                        });
                        File dds = new File(png.getParentFile(), png.getName().substring(0, png.getName().length() - 4) + ".dds");
                        String ap = dds.getAbsolutePath();
                        if (made.contains(ap) && dds.isFile() && dds.lastModified() >= png.lastModified())
                        {
                            cnt[0]++;
                            continue;
                        }
                        if (DdsTool.convert(png, dds))
                        {
                            made.add(ap);
                            cnt[0]++;
                        }
                        else
                        {
                            cnt[1]++;
                        }
                    }
                    StringBuilder b = new StringBuilder();
                    for (String x : made)
                    {
                        b.append(x).append("\n");
                    }
                    write(listFile, b.toString());
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            if (ddsStatus != null)
                            {
                                ddsStatus.setText("完成：成功 " + cnt[0] + "，失败 " + cnt[1] + "（共 " + cnt[2] + "）");
                            }
                            toast("贴图转 DDS：成功 " + cnt[0] + "，失败 " + cnt[1]);
                        }
                    });
                }
                catch (Exception e)
                {
                    final String msg = e.getMessage();
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            toast("转换失败：" + msg);
                        }
                    });
                }
            }
        }, "dds-run").start();
    }

    private static final class TexStat
    {
        String mod = "";
        String rel = "";
        int w;
        int h;
        int colorType;
        long pngSize;
        long vram;
        long dds;
        boolean hasDds;
    }

    private static boolean texReadPng(File f, TexStat st)
    {
        byte[] b = new byte[33];
        java.io.FileInputStream in = null;
        try
        {
            in = new java.io.FileInputStream(f);
            int n = 0;
            while (n < b.length)
            {
                int r = in.read(b, n, b.length - n);
                if (r <= 0)
                {
                    break;
                }
                n += r;
            }
            if (n < 26 || (b[0] & 255) != 0x89 || b[1] != 'P' || b[2] != 'N' || b[3] != 'G')
            {
                return false;
            }
            st.w = ((b[16] & 255) << 24) | ((b[17] & 255) << 16) | ((b[18] & 255) << 8) | (b[19] & 255);
            st.h = ((b[20] & 255) << 24) | ((b[21] & 255) << 16) | ((b[22] & 255) << 8) | (b[23] & 255);
            st.colorType = b[25] & 255;
            return st.w > 0 && st.h > 0;
        }
        catch (Throwable e)
        {
            return false;
        }
        finally
        {
            if (in != null)
            {
                try
                {
                    in.close();
                }
                catch (Throwable ignored)
                {
                }
            }
        }
    }

    private static void texScan(File modRoot, File modDir, File dir, final java.util.List<TexStat> out, final long[] totals)
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (int i = 0; i < fs.length; i++)
        {
            File f = fs[i];
            if (f.isDirectory())
            {
                texScan(modRoot, modDir, f, out, totals);
                continue;
            }
            String name = f.getName();
            if (!name.toLowerCase(Locale.US).endsWith(".png"))
            {
                continue;
            }
            TexStat st = new TexStat();
            if (!texReadPng(f, st))
            {
                continue;
            }
            st.mod = modDir.getName();
            st.rel = f.getAbsolutePath().substring(modRoot.getAbsolutePath().length() + 1);
            st.pngSize = f.length();
            boolean alpha = st.colorType == 4 || st.colorType == 6;
            long px = (long) st.w * (long) st.h;
            st.vram = px * 4L * 4L / 3L;
            st.dds = (px * (alpha ? 1L : 1L) + 8L * 8L - 1L) / 64L * 16L; // placeholder, replaced below
            long bw = (st.w + 3L) / 4L;
            long bh = (st.h + 3L) / 4L;
            st.dds = bw * bh * (alpha ? 16L : 8L);
            st.dds = st.dds * 4L / 3L;
            st.hasDds = new File(f.getParentFile(), name.substring(0, name.length() - 4) + ".dds").isFile();
            out.add(st);
            totals[0]++;
            totals[1] += st.vram;
            totals[2] += st.dds;
        }
    }

    private void ddsVramReport()
    {
        final File modsDir = new File(game, "Mods");
        if (!modsDir.isDirectory())
        {
            toast("没有 Mods 文件夹（先导入游戏/安装模组）");
            return;
        }
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setMessage("正在扫描模组贴图（只读 PNG 头部）…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final java.util.List<TexStat> all = new java.util.ArrayList<TexStat>();
                final long[] totals = new long[3];
                Throwable error = null;
                try
                {
                    File[] mods = modsDir.listFiles();
                    if (mods != null)
                    {
                        for (int i = 0; i < mods.length; i++)
                        {
                            if (mods[i].isDirectory())
                            {
                                texScan(modsDir, mods[i], mods[i], all, totals);
                            }
                        }
                    }
                    java.util.Collections.sort(all, new java.util.Comparator<TexStat>()
                    {
                        @Override
                        public int compare(TexStat a, TexStat b)
                        {
                            return a.vram > b.vram ? -1 : (a.vram < b.vram ? 1 : 0);
                        }
                    });
                }
                catch (Throwable e)
                {
                    error = e;
                }
                final Throwable ferr = error;
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            pd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        if (ferr != null)
                        {
                            toast("扫描失败：" + ferr.getMessage());
                            return;
                        }
                        if (all.size() == 0)
                        {
                            toast("Mods 里没有找到可读的 PNG 贴图");
                            return;
                        }
                        StringBuilder b = new StringBuilder();
                        b.append("共 ").append(totals[0]).append(" 张 PNG，估算显存 ").append(mbText(totals[1])).append("；转 DDS 后约 ").append(mbText(totals[2])).append("。\n");
                        b.append("估算含 mipmap（约 1.33 倍）；无透明通道按 BC1、有透明按 BC3；实际以转换结果为准。\n\n");
                        int n = Math.min(30, all.size());
                        for (int i = 0; i < n; i++)
                        {
                            TexStat st = all.get(i);
                            b.append("#").append(i + 1).append("  ").append(st.mod).append(" / ").append(st.rel).append("\n");
                            b.append("    ").append(st.w).append("x").append(st.h).append(" · PNG ").append(mbText(st.pngSize)).append(" · 显存≈").append(mbText(st.vram)).append(" → DDS≈").append(mbText(st.dds)).append(st.hasDds ? "（已有 DDS）" : "").append("\n");
                        }
                        if (all.size() > n)
                        {
                            b.append("\n其余 ").append(all.size() - n).append(" 张略。");
                        }
                        TextView msg = tv(b.toString(), 11, C_TEXT, false);
                        msg.setTextIsSelectable(true);
                        ScrollView sv = new ScrollView(LauncherActivity.this);
                        sv.addView(msg);
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("贴图显存排行 / 压缩对比")
                            .setView(sv)
                            .setPositiveButton("好", null)
                            .show();
                    }
                });
            }
        }, "PortTexVram").start();
    }

    private static String mbText(long bytes)
    {
        double mb = bytes / 1048576.0;
        if (mb >= 100.0)
        {
            return String.format(Locale.US, "%.0f MB", mb);
        }
        return String.format(Locale.US, "%.1f MB", mb);
    }

    private void ddsClean()
    {
        final File listFile = new File(game, "portdds.txt");
        if (!listFile.isFile())
        {
            toast("没有生成过 DDS");
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("清除生成的 DDS")
            .setMessage("删除 portdds.txt 里记录的、由启动器生成的 .dds 文件（不会动模组自己的文件）。")
            .setNegativeButton("取消", null)
            .setPositiveButton("清除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    new Thread(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            int n = 0;
                            StringBuilder keep = new StringBuilder();
                            for (String l : read(listFile).split("\n"))
                            {
                                String p2 = l.trim();
                                if (p2.length() == 0)
                                {
                                    continue;
                                }
                                File f = new File(p2);
                                if (p2.indexOf("/Mods/") >= 0 && p2.endsWith(".dds") && f.isFile() && f.delete())
                                {
                                    n++;
                                }
                                else
                                {
                                    keep.append(p2).append("\n");
                                }
                            }
                            write(listFile, keep.toString());
                            final int nf = n;
                            ui.post(new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    if (ddsStatus != null)
                                    {
                                        ddsStatus.setText("已清除 " + nf + " 个 DDS");
                                    }
                                    toast("已清除 " + nf + " 个生成的 DDS");
                                }
                            });
                        }
                    }, "dds-clean").start();
                }
            })
            .show();
    }

    private void toolOrderDialog()
    {
        final List<String> order = toolOrderKeys();
        final List<Integer> idxs = new ArrayList<Integer>();
        for (int i = 0; i < order.size(); i++)
        {
            int k0 = toolKeyIndex(order.get(i));
            if (k0 >= 0 && TOOL_CAT[k0] == toolTabIndex)
            {
                idxs.add(i);
            }
        }
        String[] labels = new String[idxs.size()];
        for (int i = 0; i < idxs.size(); i++)
        {
            labels[i] = (i + 1) + ". " + TOOL_NAMES[toolKeyIndex(order.get(idxs.get(i)))];
        }
        new AlertDialog.Builder(this)
            .setTitle("「" + TOOL_CAT_NAMES[toolTabIndex] + "」顺序（点一个工具改位置）")
            .setItems(labels, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    toolOrderMove(order, idxs.get(w));
                }
            })
            .setNeutralButton("恢复默认", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    getSharedPreferences("launcher", MODE_PRIVATE).edit().remove("toolOrder").apply();
                    renderToolTabs();
                    toast("已恢复默认顺序");
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void toolOrderMove(final List<String> order, final int at)
    {
        int idx = toolKeyIndex(order.get(at));
        final String[] acts = { "上移一位", "下移一位", "移到最前", "取消" };
        new AlertDialog.Builder(this)
            .setTitle(idx >= 0 ? TOOL_NAMES[idx] : "")
            .setItems(acts, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (w == 3)
                    {
                        return;
                    }
                    String key = order.get(at);
                    int cat = TOOL_CAT[toolKeyIndex(key)];
                    int neighbor = -1;
                    if (w == 0)
                    {
                        for (int j = at - 1; j >= 0; j--)
                        {
                            if (TOOL_CAT[toolKeyIndex(order.get(j))] == cat)
                            {
                                neighbor = j;
                                break;
                            }
                        }
                        if (neighbor >= 0)
                        {
                            order.set(at, order.get(neighbor));
                            order.set(neighbor, key);
                        }
                    }
                    else if (w == 1)
                    {
                        for (int j = at + 1; j < order.size(); j++)
                        {
                            if (TOOL_CAT[toolKeyIndex(order.get(j))] == cat)
                            {
                                neighbor = j;
                                break;
                            }
                        }
                        if (neighbor >= 0)
                        {
                            order.set(at, order.get(neighbor));
                            order.set(neighbor, key);
                        }
                    }
                    else if (w == 2)
                    {
                        order.remove(at);
                        int first = -1;
                        for (int j = 0; j < order.size(); j++)
                        {
                            if (TOOL_CAT[toolKeyIndex(order.get(j))] == cat)
                            {
                                first = j;
                                break;
                            }
                        }
                        order.add(first < 0 ? 0 : first, key);
                    }
                    StringBuilder b = new StringBuilder();
                    for (String k : order)
                    {
                        if (b.length() > 0)
                        {
                            b.append(',');
                        }
                        b.append(k);
                    }
                    getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("toolOrder", b.toString()).apply();
                    renderToolTabs();
                    toolOrderDialog();
                }
            })
            .show();
    }

    private View toolLook()
    {
        LinearLayout look = card();
        look.addView(tv("按键与外观", 13, C_GOLD, true));
        look.addView(toolRow("虚拟按键边框…", "导入 PNG 九宫格边框", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showBorders();
            }
        }));
        look.addView(toolRow("鼠标贴纸…", "导入自定义鼠标贴图", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showCursors();
            }
        }));
        return look;
    }

    private View toolLauncher()
    {
        LinearLayout launcherCard = card();
        launcherCard.addView(tv("启动器界面大小", 13, C_GOLD, true));
        launcherCard.addView(tv("调整启动器自己的按钮/文字大小（游戏内界面缩放另有一项），点选后界面会重新载入。", 11, C_MUTED, false));
        LinearLayout lrow = row();
        lrow.setPadding(0, dp(6), 0, 0);
        launcherDpChips = new TextView[5];
        final float[] dpVals = { 0.85f, 0.92f, 1.00f, 1.10f, 1.20f };
        for (int i = 0; i < dpVals.length; i++)
        {
            final float v = dpVals[i];
            launcherDpChips[i] = chip(Math.round(v * 100) + "%", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setLauncherDp(v);
                }
            });
            lrow.addView(launcherDpChips[i], btnSmallWeight());
        }
        launcherCard.addView(lrow);
        refreshLauncherDp();
        LinearLayout orow = row();
        orow.setPadding(0, dp(6), 0, 0);
        orientPortraitChip = chip("竖屏", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setLauncherOrient(false);
            }
        });
        orientLandscapeChip = chip("横屏", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setLauncherOrient(true);
            }
        });
        orow.addView(orientPortraitChip, btnSmallWeight());
        orow.addView(orientLandscapeChip, btnSmallWeight());
        launcherCard.addView(orow);
        launcherCard.addView(tv("启动器方向（点一下重新载入；虚拟按键编辑页总是横屏）；启动器界面大小与方向都在这一张卡里", 11, C_MUTED, false));
        final CheckBox winBox = new CheckBox(this);
        winBox.setText("1.7.5028+ 全屏窗口适配（PortWindowing）");
        winBox.setTextColor(C_TEXT);
        winBox.setTextSize(12);
        winBox.setChecked(getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("winAdapt", true));
        winBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("winAdapt", on).putBoolean("winAdaptAskDone", true).apply();
                applyWindowAdapt();
                toast(on ? "已启用窗口适配（PortWindowing）" : "已关闭窗口适配（PortWindowing）");
            }
        });
        launcherCard.addView(winBox);
        launcherCard.addView(tv("仅 1.7.5028+ 需要；关闭时把 PortWindowing.dll 改名成 .off（下次启动游戏生效）", 11, C_MUTED, false));
        View updDll = btnBox("更新移植层 DLL（来自 APK）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                updatePayloadDlls();
            }
        });
        LinearLayout.LayoutParams upddlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        upddlp.topMargin = dp(8);
        launcherCard.addView(updDll, upddlp);
        launcherCard.addView(tv("把 APK 里带的 PortHooks.dll / PortMobile.dll / PortWindowing.dll 复制到游戏目录；装新 APK 后点一下即可（重启游戏生效，不动模组与存档）", 11, C_MUTED, false));
        View reimp = btnBox("重新导入游戏", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                reimportGame();
            }
        });
        LinearLayout.LayoutParams reimpp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        reimpp.topMargin = dp(8);
        launcherCard.addView(reimp, reimpp);
        refreshLauncherDp();
        return launcherCard;
    }

    private void reimportGame()
    {
        try
        {
            Intent i = new Intent(this, ReimportActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }
        catch (Throwable t)
        {
            toast("打不开「重新导入游戏」：" + t);
        }
    }

    private void updatePayloadDlls()
    {
        toast("正在更新移植层 DLL…");
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                int n = 0;
                String err = null;
                try
                {
                    java.io.InputStream in = getAssets().open("payload.zip");
                    java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(in);
                    java.util.zip.ZipEntry e;
                    while ((e = zin.getNextEntry()) != null)
                    {
                        String name = e.getName();
                        if (name.equals("game/PortHooks.dll") || name.equals("game/PortMobile.dll") || name.equals("game/PortWindowing.dll") || name.equals("game/0PrepatcherAPI.dll"))
                        {
                            File out = new File(game, name.substring(5));
                            File par = out.getParentFile();
                            if (par != null)
                            {
                                par.mkdirs();
                            }
                            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
                            byte[] buf = new byte[8192];
                            int r;
                            while ((r = zin.read(buf)) > 0)
                            {
                                fo.write(buf, 0, r);
                            }
                            fo.close();
                            n++;
                        }
                    }
                    zin.close();
                }
                catch (Exception ex)
                {
                    err = ex.getMessage();
                }
                final int nf = n;
                final String ef = err;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            if (ef != null)
                            {
                                toast("更新失败：" + ef);
                                return;
                            }
                            loadAsync();
                            toast("已更新 " + nf + " 个移植层 DLL（重启游戏生效）");
                        }
                        catch (Throwable ignored)
                        {
                        }
                    }
                });
            }
        }, "payload-dll-update").start();
    }

    private View toolUi()
    {
        LinearLayout uiCard = card();
        uiCard.addView(tv("界面缩放（游戏 UI）", 13, C_GOLD, true));
        uiCard.addView(tv("写进 game/mobile.txt 的 uiScale，下次启动游戏生效；也可以进游戏 选项→界面 里调。下面预览会跟着变。", 11, C_MUTED, false));
        uiPreview = new HudPreviewView(this);
        LinearLayout.LayoutParams upp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        upp.topMargin = dp(6);
        upp.bottomMargin = dp(4);
        uiCard.addView(uiPreview, upp);
        LinearLayout uiRow = row();
        uiRow.setPadding(0, dp(6), 0, 0);
        uiScaleChips = new TextView[5];
        final float[] uiScales = { 1.25f, 1.40f, 1.60f, 1.85f, 2.00f };
        for (int i = 0; i < 5; i++)
        {
            final float v = uiScales[i];
            uiScaleChips[i] = chip(padFmt(v) + "x", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setUiScale(v);
                }
            });
            uiRow.addView(uiScaleChips[i], btnSmallWeight());
        }
        uiCard.addView(uiRow);
        LinearLayout uiCtl = row();
        uiCtl.setPadding(0, dp(6), 0, 0);
        uiScaleMinus = btnSmall("－", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setUiScale(uiScaleVal - 0.05f);
            }
        });
        uiCtl.addView(uiScaleMinus, new LinearLayout.LayoutParams(dp(34), dp(34)));
        uiScaleNum = new EditText(this);
        uiScaleNum.setSingleLine(true);
        uiScaleNum.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        uiScaleNum.setTextSize(12);
        uiScaleNum.setTextColor(C_TEXT);
        uiScaleNum.setGravity(Gravity.CENTER);
        uiScaleNum.setPadding(dp(2), dp(4), dp(2), dp(4));
        uiScaleNum.setBackground(frame(C_CARD2, C_LINE, 4, false));
        uiScaleNum.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int cc)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int cc)
            {
                if (uiSettingUp)
                {
                    return;
                }
                try
                {
                    setUiScale(Float.parseFloat(s.toString().trim()));
                }
                catch (Exception ignored)
                {
                }
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        LinearLayout.LayoutParams unp = new LinearLayout.LayoutParams(dp(58), dp(34));
        unp.leftMargin = dp(3);
        unp.rightMargin = dp(3);
        uiCtl.addView(uiScaleNum, unp);
        uiScalePlus = btnSmall("＋", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setUiScale(uiScaleVal + 0.05f);
            }
        });
        uiCtl.addView(uiScalePlus, new LinearLayout.LayoutParams(dp(34), dp(34)));
        uiScaleBar = new SeekBar(this);
        uiScaleBar.setMax(32);
        uiScaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser)
            {
                if (!fromUser || uiSettingUp)
                {
                    return;
                }
                setUiScale(0.80f + progress * 0.05f);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s)
            {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s)
            {
            }
        });
        uiCtl.addView(uiScaleBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        uiCtl.addView(tv("x", 12, C_MUTED, false));
        uiCard.addView(uiCtl);
        uiScaleNow = tv("", 11, C_MUTED, false);
        uiCard.addView(uiScaleNow);
        refreshUiScaleUi();
        return uiCard;
    }

    private View toolHud()
    {
        LinearLayout hudCard = card();
        hudCard.addView(tv("HUD 分区缩放", 13, C_GOLD, true));
        hudCard.addView(tv("分别缩放右下角角标 / 底部主菜单栏 / 左上资源列表 / 建筑菜单（50%–150%），写 game/portui.txt，重启游戏生效（预览实时显示）", 11, C_MUTED, false));
        hudPreview = new HudPreviewView(this);
        LinearLayout.LayoutParams hpp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hpp.topMargin = dp(6);
        hpp.bottomMargin = dp(4);
        hudCard.addView(hudPreview, hpp);
        LinearLayout hpres = row();
        hpres.setPadding(0, dp(4), dp(4), 0);
        hpres.addView(chip("推荐触控", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setHudAll(1.15f, 1.20f, 0.90f, 1.15f, true);
            }
        }), btnSmallWeight());
        hpres.addView(chip("适中舒适", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setHudAll(1.05f, 1.10f, 0.95f, 1.05f, true);
            }
        }), btnSmallWeight());
        hpres.addView(chip("原版 100%", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setHudAll(1f, 1f, 1f, 1f, true);
            }
        }), btnSmallWeight());
        if (hpres.getParent() == null)
        {
            hudCard.addView(hpres);
        }
        LinearLayout upres = row();
        upres.setPadding(0, dp(2), 0, 0);
        final float[] hudUiScales = { 1.25f, 1.40f, 1.60f, 1.85f, 2.00f };
        for (int ui = 0; ui < hudUiScales.length; ui++)
        {
            final float uv = hudUiScales[ui];
            upres.addView(chip(padFmt(uv) + "x", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    setUiScale(uv);
                }
            }), btnSmallWeight());
        }
        hudCard.addView(upres);
        LinearLayout hpres2 = row();
        hpres2.setPadding(0, dp(4), dp(4), 0);
        hpres2.addView(chip("恢复默认", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setHudAll(1f, 1f, 1f, 1f, false);
                toast("HUD 已恢复默认（重启游戏生效）");
            }
        }), btnSmallWeight());
        hudCard.addView(hpres2);
        hudBars = new SeekBar[4];
        hudVals = new TextView[4];
        hudNums = new EditText[4];
        final String[] hudKeys = { "hudGlobal", "hudMain", "hudRes", "hudArch" };
        String[] hudNames = { "右下角角标", "底部主菜单栏", "左上资源列表", "建筑菜单" };
        for (int i = 0; i < 4; i++)
        {
            final String key = hudKeys[i];
            final int idx = i;
            LinearLayout r = row();
            r.setPadding(0, dp(6), 0, 0);
            r.addView(tv(hudNames[i], 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT));
            final int curPct = Math.max(50, Math.min(150, Math.round(portUiValue(key, 1f) * 100f)));
            TextView minus = btnSmall("－", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    setHudValue(key, Math.round(portUiValue(key, 1f) * 100f) - 5, idx, false);
                }
            });
            r.addView(minus, new LinearLayout.LayoutParams(dp(32), dp(32)));
            hudNums[i] = new EditText(this);
            hudNums[i].setSingleLine(true);
            hudNums[i].setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            hudNums[i].setTextSize(12);
            hudNums[i].setTextColor(C_TEXT);
            hudNums[i].setGravity(Gravity.CENTER);
            hudNums[i].setPadding(dp(2), dp(4), dp(2), dp(4));
            hudNums[i].setBackground(frame(C_CARD2, C_LINE, 4, false));
            hudNums[i].setText(String.valueOf(curPct));
            hudNums[i].addTextChangedListener(new TextWatcher()
            {
                @Override
                public void beforeTextChanged(CharSequence s, int a, int b, int cc)
                {
                }

                @Override
                public void afterTextChanged(Editable s)
                {
                }

                @Override
                public void onTextChanged(CharSequence s, int a, int b, int cc)
                {
                    if (uiSettingUp)
                    {
                        return;
                    }
                    try
                    {
                        setHudValue(key, Integer.parseInt(s.toString().trim()), idx, true);
                    }
                    catch (Exception ignored)
                    {
                    }
                }
            });
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(48), dp(32));
            np.leftMargin = dp(2);
            np.rightMargin = dp(2);
            r.addView(hudNums[i], np);
            TextView plus = btnSmall("＋", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    setHudValue(key, Math.round(portUiValue(key, 1f) * 100f) + 5, idx, false);
                }
            });
            r.addView(plus, new LinearLayout.LayoutParams(dp(32), dp(32)));
            hudBars[i] = new SeekBar(this);
            hudBars[i].setMax(100);
            hudBars[i].setProgress(curPct - 50);
            hudBars[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
            {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser)
                {
                    if (!fromUser || uiSettingUp)
                    {
                        return;
                    }
                    setHudValue(key, 50 + progress, idx, false);
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar)
                {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar)
                {
                }
            });
            r.addView(hudBars[i], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            hudVals[i] = tv(curPct + "%", 12, C_MUTED, false);
            r.addView(hudVals[i], new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
            hudCard.addView(r);
        }
        hudSyncBox = new CheckBox(this);
        hudSyncBox.setText("右下角角标与信息同步缩放");
        hudSyncBox.setTextColor(C_TEXT);
        hudSyncBox.setTextSize(12);
        hudSyncBox.setChecked(portUiValue("hudSync", 0f) > 0.5f);
        hudSyncBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                setPortUiValue("hudSync", on ? "1" : "0");
                updatePreview();
            }
        });
        hudCard.addView(hudSyncBox);
        return hudCard;
    }

    private View toolSnap()
    {
        LinearLayout snap = card();
        snap.addView(tv("快照（模组排序）", 13, C_GOLD, true));
        snap.addView(toolRow("保存快照", "把当前排序存一份，可命名", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                saveSnapshot();
            }
        }));
        snap.addView(toolRow("恢复快照", "点一个快照：写入游戏 / 载入草稿 / 重命名 / 删除", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                snapListBack = false;
                listSnapshots();
            }
        }));
        snap.addView(toolRow("读取游戏内排序", "把 ModsConfig.xml 里现在的排序读进草稿", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                loadAsync();
            }
        }));
        snap.addView(toolRow("保存到游戏内", "把当前排序写进 ModsConfig.xml（不启动游戏）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                saveOrderToGame();
            }
        }));
        return snap;
    }

    private View toolCfg()
    {
        LinearLayout cfg = card();
        cfg.addView(tv("配置", 13, C_GOLD, true));
        cfg.addView(toolRow("恢复上次配置", "回到启动器第一次改动前的 ModsConfig", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                restore();
            }
        }));
        cfg.addView(toolRow("重新读取", "重新读 ModsConfig 与 Mods 文件夹", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                loadAsync();
            }
        }));
        return cfg;
    }

    private View toolRml()
    {
        LinearLayout rmlCard = card();
        rmlCard.addView(tv("模组排序文件（RML）", 13, C_GOLD, true));
        rmlCard.addView(toolRow("导出当前排序（.rml）", "存成 .rml 文件，或直接存到 ModLists（游戏内能载入）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                exportRml();
            }
        }));
        rmlCard.addView(toolRow("导入 .rml 到草稿", "把排序文件读进草稿（不会直接生效）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                importRml();
            }
        }));
        return rmlCard;
    }

    private View toolLog()
    {
        LinearLayout log = card();
        log.addView(tv("日志", 13, C_GOLD, true));
        log.addView(toolRow("查看日志与崩溃", "最近崩溃 + Port17.log 尾部", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showLogs();
            }
        }));
        log.addView(toolRow("分享日志", "把版本、问题与日志尾部发给别人", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                shareLogs();
            }
        }));
        return log;
    }

    private View toolModdata()
    {
        LinearLayout mdCard = card();
        mdCard.addView(tv("模组数据（Character Editor / 配置等）", 13, C_GOLD, true));
        mdCard.addView(toolRow("导出模组数据（zip）", "CharacterEditor 人物、Xenotypes、Config/Mod_* 等", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                exportModData();
            }
        }));
        mdCard.addView(toolRow("导入模组数据（zip）", "只认上面的目录，写回（同名覆盖）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                importModData();
            }
        }));
        return mdCard;
    }

    private View toolSorthelp()
    {
        LinearLayout sort = card();
        sort.addView(toolRow("排序说明", "智能排序只做三件事", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                sortHelp();
            }
        }));
        return sort;
    }

    private View toolSave()
    {
        LinearLayout svCard = card();
        svCard.addView(tv("存档", 13, C_GOLD, true));
        svCard.addView(toolRow("导出全部存档（zip）", "把 Saves/ 里所有 .rws 打成一个 zip", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                exportSaves();
            }
        }));
        svCard.addView(toolRow("导出单个存档…", "选一个存档导出成 .rws 文件", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                exportSingleSave();
            }
        }));
        svCard.addView(toolRow("导入存档（zip / .rws）", "解到 Saves/；同名自动加 (2) 不覆盖", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                importSaves();
            }
        }));
        return svCard;
    }

    private View toolMig()
    {
        LinearLayout mig = card();
        mig.addView(tv("数据迁移 / 备份", 13, C_GOLD, true));
        mig.addView(tv("导出：模组 + 存档 + 配置 + 按键（不含游戏本体）。导入：自动识别 port17 / RimeGua / RimDroid 的备份结构。", 11, C_MUTED, false));
        LinearLayout migRow = row();
        migRow.setPadding(0, dp(8), 0, 0);
        migRow.addView(btnBox("导出备份 zip", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                migrateExport();
            }
        }), btnWeight());
        migRow.addView(btnBox("导入备份 zip", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                migrateImport();
            }
        }), btnWeight());
        mig.addView(migRow);
        migStatus = tv("", 11, C_MUTED, false);
        LinearLayout.LayoutParams msp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msp.topMargin = dp(4);
        mig.addView(migStatus, msp);
        return mig;
    }

    private View toolDirs()
    {
        LinearLayout dirs = card();
        dirs.addView(tv("数据目录（点一下复制路径）", 13, C_GOLD, true));
        dirRow(dirs, "files 根目录", ext);
        dirRow(dirs, "游戏目录", game);
        dirRow(dirs, "Mods", new File(game, "Mods"));
        dirRow(dirs, "存档 Saves", new File(ludeon, "Saves"));
        dirRow(dirs, "配置 Config", new File(ludeon, "Config"));
        dirRow(dirs, "日志 Logs", new File(ludeon, "Logs"));
        dirRow(dirs, "快照 snapshots", snapshots);
        dirRow(dirs, "AI 记录 ai-records", new File(game, "ai-records"));
        dirRow(dirs, "按键边框", borderDir());
        dirRow(dirs, "鼠标贴纸", cursorDir());
        return dirs;
    }

    private Runnable settingsAct(final int code)
    {
        return new Runnable()
        {
            @Override
            public void run()
            {
                settingsRun(code);
            }
        };
    }

    private void settingsRun(int code)
    {
        switch (code)
        {
            case 1:
                switchTab(2);
                break;
            case 2:
                switchTab(3);
                break;
            case 3:
                rulesCenter();
                break;
            case 4:
                smartSort();
                break;
            case 5:
                snapshotChoice();
                break;
            case 6:
                importMenu();
                break;
            case 7:
                checkWorkshopUpdates();
                break;
            case 8:
                showCredits();
                break;
            case 9:
                showLogs();
                break;
            case 10:
                shareLogs();
                break;
            case 11:
                reimportGame();
                break;
            case 12:
                updatePayloadDlls();
                break;
            case 13:
                openWorkshopDialog();
                break;
            case 14:
                trOpenTerms();
                break;
            case 15:
                aiRecordsDialog(false);
                break;
            case 16:
                checkMissingPrereqs();
                break;
            case 17:
                modBackupDialog();
                break;
            case 18:
                themeDialog();
                break;
            default:
                break;
        }
    }

    private void addSettingsRow(LinearLayout parent, String label, String sub, final Runnable action)
    {
        LinearLayout row = row();
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(tv(label, 13, C_TEXT, false));
        if (sub != null && sub.length() > 0)
        {
            col.addView(tv(sub, 11, C_MUTED, false));
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv("›", 18, C_MUTED, false));
        row.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                try
                {
                    if (settingsDialog != null)
                    {
                        settingsDialog.dismiss();
                    }
                }
                catch (Throwable ignored)
                {
                }
                if (action != null)
                {
                    action.run();
                }
            }
        });
        parent.addView(row);
        parent.addView(divider());
    }

    private void addSettingsGroup(LinearLayout parent, String title, String[] labels, String[] subs, Runnable[] actions, boolean expanded)
    {
        final LinearLayout child = new LinearLayout(this);
        child.setOrientation(LinearLayout.VERTICAL);
        child.setVisibility(expanded ? View.VISIBLE : View.GONE);
        for (int i = 0; i < labels.length; i++)
        {
            addSettingsRow(child, labels[i], subs != null && i < subs.length ? subs[i] : "", actions != null && i < actions.length ? actions[i] : null);
        }
        if ("模组与排序".equals(title))
        {
            addDragHoldSetting(child);
            addBigIconsSetting(child);
        }
        final TextView head = tv((expanded ? "▾ " : "▸ ") + title, 13, C_GOLD, true);
        head.setPadding(0, dp(10), 0, dp(4));
        head.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                boolean open = child.getVisibility() != View.VISIBLE;
                child.setVisibility(open ? View.VISIBLE : View.GONE);
                head.setText((open ? "▾ " : "▸ ") + head.getText().toString().substring(2));
            }
        });
        parent.addView(head);
        parent.addView(child);
    }

    private void checkMissingPrereqs()
    {
        final java.util.LinkedHashSet<String> missing = new java.util.LinkedHashSet<String>();
        final java.util.LinkedHashSet<String> disabled = new java.util.LinkedHashSet<String>();
        for (int i = 0; i < order.size(); i++)
        {
            Mod m = byId(order.get(i));
            if (m == null)
            {
                continue;
            }
            for (String dep : m.deps)
            {
                if (dep == null || dep.equals(m.id) || isCore(dep))
                {
                    continue;
                }
                Mod d = byId(dep);
                if (d == null)
                {
                    missing.add(dep);
                }
                else if (!order.contains(dep))
                {
                    disabled.add(dep);
                }
            }
        }
        StringBuilder b = new StringBuilder();
        if (missing.isEmpty() && disabled.isEmpty())
        {
            b.append("已启用模组的前置都齐了（本地已装且已启用）。");
        }
        if (!missing.isEmpty())
        {
            b.append("本地未安装（").append(missing.size()).append("）：\n");
            int n = 0;
            for (String id : missing)
            {
                if (n++ >= 40)
                {
                    b.append("…还有更多\n");
                    break;
                }
                b.append("  · ").append(id).append("\n");
            }
            b.append("\n");
        }
        if (!disabled.isEmpty())
        {
            b.append("已安装但未启用（").append(disabled.size()).append("）：\n");
            int n = 0;
            for (String id : disabled)
            {
                if (n++ >= 40)
                {
                    b.append("…还有更多\n");
                    break;
                }
                b.append("  · ").append(id).append("\n");
            }
            b.append("\n");
        }
        b.append("\n「未安装」的需要去工坊/导入补上；「已装未启用」的可以一键启用。");
        AlertDialog.Builder ab = new AlertDialog.Builder(this)
            .setTitle("检查缺失前置")
            .setMessage(b.toString())
            .setPositiveButton(missing.isEmpty() ? "好" : "在工坊搜索", missing.isEmpty() ? null : new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    try
                    {
                        openWorkshopDialog();
                        toast("请在工坊搜索框输入缺失的模组名 / packageId");
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
            });
        if (!disabled.isEmpty())
        {
            ab.setNegativeButton("启用已装前置", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    for (String id : disabled)
                    {
                        if (!order.contains(id))
                        {
                            order.add(id);
                        }
                    }
                    dirty = true;
                    precheck();
                    refreshLists();
                    refreshHome();
                    toast("已启用 " + disabled.size() + " 个已装前置");
                }
            });
        }
        ab.show();
    }

    private void addLauncherRealSettings(LinearLayout parent)
    {
        parent.addView(tv("启动器界面（真实设置，改了会重新载入）", 13, C_GOLD, true));
        final float[] dpVals = new float[] { 0.85f, 0.92f, 1.00f, 1.10f, 1.20f };
        LinearLayout lrow = row();
        lrow.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < dpVals.length; i++)
        {
            final float v = dpVals[i];
            TextView c = chip(Math.round(v * 100) + "%", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setLauncherDp(v);
                }
            });
            styleChip(c, Math.abs(v - uiDp) < 0.005f);
            lrow.addView(c, btnSmallWeight());
        }
        parent.addView(lrow);
        LinearLayout orow = row();
        orow.setPadding(0, dp(4), 0, 0);
        TextView portrait = chip("竖屏", new View.OnClickListener()
        {
            @Override
            public void onClick(View view)
            {
                setLauncherOrient(false);
            }
        });
        styleChip(portrait, !uiOrientLandscape);
        TextView landscape = chip("横屏", new View.OnClickListener()
        {
            @Override
            public void onClick(View view)
            {
                setLauncherOrient(true);
            }
        });
        styleChip(landscape, uiOrientLandscape);
        orow.addView(portrait, btnSmallWeight());
        orow.addView(landscape, btnSmallWeight());
        parent.addView(orow);
        final CheckBox winBox = new CheckBox(this);
        winBox.setText("1.7.5028+ 全屏窗口适配（PortWindowing）");
        winBox.setTextColor(C_TEXT);
        winBox.setTextSize(12);
        winBox.setChecked(getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("winAdapt", true));
        winBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("winAdapt", on).putBoolean("winAdaptAskDone", true).apply();
                applyWindowAdapt();
                toast(on ? "已启用窗口适配（PortWindowing）" : "已关闭窗口适配（PortWindowing）");
            }
        });
        parent.addView(winBox);
        parent.addView(tv("启动器界面大小 / 方向点选后立即重新载入；窗口适配改完下次启动游戏生效。", 11, C_MUTED, false));
        parent.addView(divider());
    }

    private void addBigIconsSetting(LinearLayout parent)
    {
        final CheckBox cb = new CheckBox(this);
        cb.setText("模组页使用大图标（小图 / 大图）");
        cb.setTextColor(C_TEXT);
        cb.setTextSize(12);
        cb.setChecked(bigIcons);
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                bigIcons = on;
                getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("bigIcons", on).apply();
                if (iconBtn != null)
                {
                    iconBtn.setText(on ? "图标：大图" : "图标：小图");
                }
                if (modAdapter != null)
                {
                    modAdapter.notifyDataSetChanged();
                }
                if (modAdapter2 != null)
                {
                    modAdapter2.notifyDataSetChanged();
                }
                toast(on ? "模组图标：大图" : "模组图标：小图");
            }
        });
        parent.addView(cb);
    }

    private String readMobileValue(String key, String def)
    {
        try
        {
            File f = new File(game, "mobile.txt");
            if (!f.isFile())
            {
                return def;
            }
            String[] lines = read(f).split("\n");
            for (int i = 0; i < lines.length; i++)
            {
                String s = lines[i].trim();
                if (s.startsWith(key + "="))
                {
                    return s.substring(key.length() + 1).trim();
                }
            }
        }
        catch (Throwable ignored)
        {
        }
        return def;
    }

    private void setMobileValue(String key, String value)
    {
        try
        {
            File f = new File(game, "mobile.txt");
            StringBuilder b = new StringBuilder();
            boolean had = false;
            if (f.isFile())
            {
                String[] lines = read(f).split("\n");
                for (int i = 0; i < lines.length; i++)
                {
                    String s = lines[i].trim();
                    if (s.length() == 0)
                    {
                        continue;
                    }
                    if (s.startsWith(key + "="))
                    {
                        b.append(key).append("=").append(value).append("\n");
                        had = true;
                    }
                    else
                    {
                        b.append(s).append("\n");
                    }
                }
            }
            if (!had)
            {
                b.append(key).append("=").append(value).append("\n");
            }
            if (write(f, b.toString()))
            {
                toast("已写入 mobile.txt：" + key + "=" + value + "（下次启动游戏生效）");
            }
            else
            {
                toast("写 mobile.txt 失败");
            }
        }
        catch (Throwable e)
        {
            toast("写入失败：" + e.getMessage());
        }
    }

    private LinearLayout addCollapsibleSettings(LinearLayout parent, final String title)
    {
        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setVisibility(View.GONE);
        final TextView head = btnBox(title + " ▾", null);
        head.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                boolean show = content.getVisibility() != View.VISIBLE;
                content.setVisibility(show ? View.VISIBLE : View.GONE);
                head.setText(title + (show ? " ▴" : " ▾"));
            }
        });
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        hp.topMargin = dp(6);
        parent.addView(head, hp);
        parent.addView(content);
        return content;
    }

    private void addHudRegionRealSettings(LinearLayout parent)
    {
        final String[] keys = new String[] { "hudMain", "hudRes", "hudArch" };
        final String[] labels = new String[] { "HUD 主界面缩放（hudMain）", "HUD 资源/信息缩放（hudRes）", "HUD 建筑/指令缩放（hudArch）" };
        final float[] vals = new float[] { 0.80f, 0.90f, 1.00f, 1.10f, 1.20f, 1.30f };
        for (int qi = 0; qi < keys.length; qi++)
        {
            final String key = keys[qi];
            parent.addView(tv(labels[qi], 13, C_GOLD, true));
            final TextView[] cs = new TextView[vals.length];
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, 0);
            for (int i = 0; i < vals.length; i++)
            {
                final float v = vals[i];
                cs[i] = chip(padFmt(v) + "x", new View.OnClickListener()
                {
                    @Override
                    public void onClick(View view)
                    {
                        setPortUiValue(key, padFmt(v));
                        float cur = portUiValue(key, 1f);
                        for (int k = 0; k < vals.length; k++)
                        {
                            styleChip(cs[k], Math.abs(vals[k] - cur) < 0.011f);
                        }
                        toast(key + "：" + padFmt(v) + "x（下次启动游戏生效）");
                    }
                });
                r.addView(cs[i], btnSmallWeight());
            }
            parent.addView(r);
            float cur = portUiValue(key, 1f);
            for (int k = 0; k < vals.length; k++)
            {
                styleChip(cs[k], Math.abs(vals[k] - cur) < 0.011f);
            }
        }
        parent.addView(tv("对应工具页「HUD 分区缩放」里的三项；全局缩放见上。", 11, C_MUTED, false));
        parent.addView(divider());
    }

    private void addPerfMobileSettings(LinearLayout parent)
    {
        parent.addView(tv("帧率上限（mobile.txt frameRate，下次启动游戏生效）", 13, C_GOLD, true));
        final int[] rates = new int[] { 30, 60, 90, 120 };
        final TextView[] rc = new TextView[rates.length];
        int curRate = 60;
        try
        {
            curRate = Integer.parseInt(readMobileValue("frameRate", "60"));
        }
        catch (Throwable ignored)
        {
        }
        LinearLayout r = row();
        r.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < rates.length; i++)
        {
            final int v = rates[i];
            rc[i] = chip(v + " 帧", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setMobileValue("frameRate", String.valueOf(v));
                    int cur = 60;
                    try
                    {
                        cur = Integer.parseInt(readMobileValue("frameRate", "60"));
                    }
                    catch (Throwable ignored)
                    {
                    }
                    for (int k = 0; k < rates.length; k++)
                    {
                        styleChip(rc[k], rates[k] == cur);
                    }
                }
            });
            r.addView(rc[i], btnSmallWeight());
            styleChip(rc[i], rates[i] == curRate);
        }
        parent.addView(r);
        parent.addView(tv("性能取舍（mobile.txt schedule）：默认 / 保帧率 / 保速度", 13, C_GOLD, true));
        final int[] sched = new int[] { 0, 1, 2 };
        final String[] names = new String[] { "默认", "保帧率", "保速度" };
        final TextView[] sc = new TextView[sched.length];
        int curSched = 0;
        try
        {
            curSched = Integer.parseInt(readMobileValue("schedule", "0"));
        }
        catch (Throwable ignored)
        {
        }
        LinearLayout sr = row();
        sr.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < sched.length; i++)
        {
            final int v = sched[i];
            sc[i] = chip(names[i], new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setMobileValue("schedule", String.valueOf(v));
                    int cur = 0;
                    try
                    {
                        cur = Integer.parseInt(readMobileValue("schedule", "0"));
                    }
                    catch (Throwable ignored)
                    {
                    }
                    for (int k = 0; k < sched.length; k++)
                    {
                        styleChip(sc[k], sched[k] == cur);
                    }
                }
            });
            sr.addView(sc[i], btnSmallWeight());
            styleChip(sc[i], sched[i] == curSched);
        }
        parent.addView(sr);
        parent.addView(tv("对应游戏内「选项→图形」里的帧率限制与性能取舍；这里改完写入 mobile.txt，下次启动生效。", 11, C_MUTED, false));
        parent.addView(divider());
    }

    private void addHudGlobalRealSetting(LinearLayout parent)
    {
        parent.addView(tv("HUD 全局缩放（游戏内文字/图标，写 port 配置，下次启动生效）", 13, C_GOLD, true));
        final float[] vals = new float[] { 0.80f, 0.90f, 1.00f, 1.10f, 1.20f, 1.30f };
        final TextView[] cs = new TextView[vals.length];
        LinearLayout r = row();
        r.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < vals.length; i++)
        {
            final float v = vals[i];
            cs[i] = chip(padFmt(v) + "x", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setPortUiValue("hudGlobal", padFmt(v));
                    float cur = portUiValue("hudGlobal", 1f);
                    for (int k = 0; k < vals.length; k++)
                    {
                        styleChip(cs[k], Math.abs(vals[k] - cur) < 0.011f);
                    }
                    toast("HUD 全局缩放：" + padFmt(v) + "x（下次启动游戏生效）");
                }
            });
            r.addView(cs[i], btnSmallWeight());
        }
        parent.addView(r);
        float cur = portUiValue("hudGlobal", 1f);
        for (int k = 0; k < vals.length; k++)
        {
            styleChip(cs[k], Math.abs(vals[k] - cur) < 0.011f);
        }
        parent.addView(tv("对应工具页「HUD 分区缩放」里的全局项；更细的分区可去工具页调。", 11, C_MUTED, false));
        parent.addView(divider());
    }

    private void addUiScaleRealSetting(LinearLayout parent)
    {
        parent.addView(tv("游戏界面缩放（写入 game/mobile.txt，下次启动游戏生效）", 13, C_GOLD, true));
        final float[] scales = new float[] { 1.25f, 1.40f, 1.60f, 1.85f, 2.00f };
        final TextView[] cs = new TextView[scales.length];
        LinearLayout r = row();
        r.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < scales.length; i++)
        {
            final float v = scales[i];
            cs[i] = chip(padFmt(v) + "x", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    setUiScale(v);
                    float cur = readUiScale();
                    for (int k = 0; k < scales.length; k++)
                    {
                        styleChip(cs[k], Math.abs(scales[k] - cur) < 0.01f);
                    }
                    toast("游戏界面缩放：" + padFmt(v) + "x（下次启动游戏生效）");
                }
            });
            r.addView(cs[i], btnSmallWeight());
        }
        parent.addView(r);
        float cur = readUiScale();
        for (int k = 0; k < scales.length; k++)
        {
            styleChip(cs[k], Math.abs(scales[k] - cur) < 0.01f);
        }
        parent.addView(tv("对应工具页的「界面缩放（游戏 UI）」；更多细调可去工具页。", 11, C_MUTED, false));
        parent.addView(divider());
    }

    private void addDragHoldSetting(LinearLayout parent)
    {
        final int[] vals = new int[] { 0, 100, 200, 330 };
        final String[] names = new String[] { "立即", "0.1 秒（默认）", "0.2 秒", "0.33 秒" };
        LinearLayout row = row();
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(tv("拖动启动延迟（拖动 CD）", 13, C_TEXT, false));
        final TextView val = tv("", 11, C_GOLD, false);
        col.addView(val);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv("›", 18, C_MUTED, false));
        final Runnable refresh = new Runnable()
        {
            @Override
            public void run()
            {
                int cur = 0;
                for (int i = 0; i < vals.length; i++)
                {
                    if (vals[i] == dragHoldMs)
                    {
                        cur = i;
                    }
                }
                val.setText("当前：" + names[cur] + "（点一下切换）");
            }
        };
        refresh.run();
        row.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                int cur = 0;
                for (int i = 0; i < vals.length; i++)
                {
                    if (vals[i] == dragHoldMs)
                    {
                        cur = i;
                    }
                }
                int next = (cur + 1) % vals.length;
                dragHoldMs = vals[next];
                getSharedPreferences("launcher", MODE_PRIVATE).edit().putInt("dragHoldMs", dragHoldMs).apply();
                refresh.run();
                toast("拖动启动延迟：" + names[next]);
            }
        });
        parent.addView(row);
        parent.addView(divider());
    }

    private void showPageSettings()
    {
        final int tab = tabIndex;
        if (homeNoGame)
        {
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(16), dp(8), dp(16), dp(4));
            body.addView(tv("尚未添加游戏：游戏相关设置暂不可用，避免误操作。", 11, C_MUTED, false));
            addLauncherRealSettings(body);
            addSettingsRow(body, "添加游戏", "导入你自己的 RimWorld 1.7", new Runnable()
            {
                @Override
                public void run()
                {
                    startAddGameImport();
                }
            });
            addSettingsRow(body, "主题（美化包背景）", "启动器主题可用", new Runnable()
            {
                @Override
                public void run()
                {
                    themeDialog();
                }
            });
            addSettingsRow(body, "关于与开源许可", "项目来源、第三方组件与声明", new Runnable()
            {
                @Override
                public void run()
                {
                    showCredits();
                }
            });
            ScrollView sv = new ScrollView(this);
            sv.addView(body);
            settingsDialog = new AlertDialog.Builder(this)
                .setTitle("设置")
                .setView(sv)
                .setPositiveButton("关闭", null)
                .show();
            return;
        }
        if (tab == 4)
        {
            toast("虚拟按键设置请在虚拟按键页调整");
            return;
        }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(8), dp(16), dp(4));
        String title;
        if (tab == 0)
        {
            title = "设置（全部）";
            body.addView(tv("主页显示全部主要设置，点分组标题展开 / 收起。各页面的「设置」只显示本页设置。", 11, C_MUTED, false));
            LinearLayout uiBox = addCollapsibleSettings(body, "全部 UI：启动器界面 / 游戏 UI / HUD 分区");
            addLauncherRealSettings(uiBox);
            addUiScaleRealSetting(uiBox);
            addHudGlobalRealSetting(uiBox);
            addHudRegionRealSettings(uiBox);
            LinearLayout perfBox = addCollapsibleSettings(body, "性能：帧率上限 / 性能取舍");
            addPerfMobileSettings(perfBox);
            addSettingsGroup(body, "外观与界面",
                new String[] { "启动器界面大小、方向与窗口适配", "游戏 UI 缩放与 HUD 分区", "关于与开源许可", "主题（美化包背景）" },
                new String[] { "工具页里调整", "工具页里调整", "项目来源、第三方组件与声明", "导入主题 ZIP / 选择背景" },
                new Runnable[] { settingsAct(1), settingsAct(1), settingsAct(8), settingsAct(18) }, false);
            addSettingsGroup(body, "模组与排序",
                new String[] { "排序规则中心", "排序菜单（默认 / 智能 / AI）", "快照", "导入模组", "检查工坊更新", "检查缺失前置", "模组备份 / 回滚" },
                new String[] { "官方顺序、依赖、社区规则", "常规排序、默认排序、AI 排序", "保存 / 恢复启用顺序", "ZIP 或文件夹", "", "列出本地未装 / 已装未启用的前置", "工坊更新前会自动备份" },
                new Runnable[] { settingsAct(3), settingsAct(4), settingsAct(5), settingsAct(6), settingsAct(7), settingsAct(16), settingsAct(17) }, false);
            addSettingsGroup(body, "工坊与下载",
                new String[] { "创意工坊", "检查工坊更新", "工坊设置（代理 / 简介 AI 翻译）" },
                new String[] { "浏览、搜索、登录与下载队列", "", "在创意工坊页面里" },
                new Runnable[] { settingsAct(13), settingsAct(7), settingsAct(13) }, false);
            addSettingsGroup(body, "AI 与翻译",
                new String[] { "AI 汉化与接口设置", "查看 AI 记录" },
                new String[] { "智能汉化 / 译文编辑 / 红字排错 / AI 排序", "" },
                new Runnable[] { settingsAct(2), settingsAct(15) }, false);
            addSettingsGroup(body, "存档与恢复",
                new String[] { "快照", "备份 / 迁移（工具页）", "重新导入游戏", "更新移植层 DLL" },
                new String[] { "", "", "打开导入游戏界面", "来自 APK" },
                new Runnable[] { settingsAct(5), settingsAct(1), settingsAct(11), settingsAct(12) }, false);
            addSettingsGroup(body, "日志与工具",
                new String[] { "查看日志与崩溃", "分享 / 导出日志（已脱敏）", "工具页" },
                new String[] { "", "API Key、token 会打码", "全部工具设置" },
                new Runnable[] { settingsAct(9), settingsAct(10), settingsAct(1) }, false);
        }
        else if (tab == 1)
        {
            title = "模组设置";
            body.addView(tv("本页只显示模组相关设置；主页的「设置」才显示全部。", 11, C_MUTED, false));
            addSettingsGroup(body, "模组与排序",
                new String[] { "排序规则中心", "排序菜单（默认 / 智能 / AI）", "快照", "导入模组", "检查工坊更新", "检查缺失前置", "模组备份 / 回滚" },
                new String[] { "官方顺序、依赖、社区规则", "", "", "ZIP 或文件夹", "", "列出本地未装 / 已装未启用的前置", "工坊更新前会自动备份" },
                new Runnable[] { settingsAct(3), settingsAct(4), settingsAct(5), settingsAct(6), settingsAct(7), settingsAct(16), settingsAct(17) }, true);
        }
        else if (tab == 2)
        {
            title = "工具设置";
            body.addView(tv("本页只显示工具相关设置；工具页卡片就是全部工具设置；主页的「设置」才显示全部。", 11, C_MUTED, false));
            LinearLayout uiBox = addCollapsibleSettings(body, "全部 UI：启动器界面 / 游戏 UI / HUD 分区");
            addLauncherRealSettings(uiBox);
            addUiScaleRealSetting(uiBox);
            addHudGlobalRealSetting(uiBox);
            addHudRegionRealSettings(uiBox);
            LinearLayout perfBox = addCollapsibleSettings(body, "性能：帧率上限 / 性能取舍");
            addPerfMobileSettings(perfBox);
            addSettingsGroup(body, "常用工具",
                new String[] { "启动器界面 / 窗口适配", "快照", "查看日志与崩溃", "备份 / 迁移", "主题（美化包背景）" },
                new String[] { "工具页「外观」分类", "", "", "工具页", "导入主题 ZIP / 选择背景" },
                new Runnable[] { settingsAct(1), settingsAct(5), settingsAct(9), settingsAct(1), settingsAct(18) }, true);
        }
        else
        {
            title = "AI 设置";
            body.addView(tv("本页只显示 AI 相关设置；主页的「设置」才显示全部。", 11, C_MUTED, false));
            addSettingsGroup(body, "AI",
                new String[] { "AI 接口、模型与预设", "术语词典", "AI 记录" },
                new String[] { "本页第一张卡里", "固定译名，翻译时作为提示", "" },
                new Runnable[] { settingsAct(2), settingsAct(14), settingsAct(15) }, true);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        settingsDialog = new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(sv)
            .setPositiveButton("关闭", null)
            .show();
    }

    private void showCredits()
    {
        String text = "Port17: RimDuck（Port17 Next，基于 Port17 的启动器改版）\n\n"
            + "【作者与分工】\n"
            + "· 本项目由作者与 DeepSeek 共同完成：全部代码工作由 DeepSeek 负责，全部实机测试由作者负责。\n\n"
            + "【上游与来源】\n"
            + "· 基于 samilry/rimworld-android-port（Port17，MIT）的 Fork；移植层、宿主与部分设计来自该开源项目。\n"
            + "· 虚拟按键移植自 VirtualPad 1.3.0（MIT）。\n\n"
            + "【借鉴思路（未复制代码）】\n"
            + "· RimSort & Community-Rules-Database —— 排序规则、RML 排序格式；RimArcho —— 排序语料思路。\n"
            + "· RimCrow（MIT）—— 模组管理交互、DDS 贴图优化思路。\n"
            + "· One / RimWorld-Auto-AI-Translation-Core —— AI 汉化的思路（词条扫描、批量翻译、术语词典）。\n"
            + "· RimeGua（MIT，现已开源）—— 交互/缩放/快照参考，并移植其 1.7.5041 ASTC 图集缓存修复（Astc.cs/AstcCache.cs）。\n"
            + "· Apricityx/WorkshopAndroidDownloader（Apache-2.0）—— 工坊 steam-protocol/workshop-core 下载内核（Kotlin）。\n\n"
            + "【随附的开源组件（许可全文见 apk 内 assets/licenses 与源码仓库）】\n"
            + "· Harmony（MIT）、Mono.Cecil（MIT）、MonoMod（MIT）、.NET 运行时（MIT）、Prepatcher API 0PrepatcherAPI（Zetrith/Prepatcher，MIT）\n"
            + "· Kotlin / kotlinx.coroutines / kotlinx.serialization（Apache-2.0）、OkHttp / Okio（Apache-2.0）\n"
            + "· protobuf-javalite（BSD-3-Clause）、protobuf-net（Apache-2.0）、SteamKit2（LGPL-2.1）、QRCoder（MIT）、ZstdSharp、System.IO.Hashing（MIT）、xz/zstd 等\n"
            + "· SQLite 原生库 libe_sqlite3（SQLite，Public Domain；SQLitePCLRaw 打包）\n"
            + "· 图形相关：Slang、LLVM、SPIRV-Tools/Headers、Vulkan-Headers、VMA、klib/glslang、FreeType、NotoEmoji、imgui、stb、Ktx、astc-encoder 等\n"
            + "· 以上组件均按其各自许可证使用；LGPL 组件（如 SteamKit2）的许可与源码信息见 assets/licenses/LGPL-2.1.txt 与 SteamKit2-license.txt。\n"
            + "· 详细清单与许可证文本：assets/licenses/（APK 内）与仓库内 licenses/ 说明。\n\n"
            + "【声明】\n"
            + "· RimWorld 是 Ludeon Studios 的商标/版权作品；Valve、Steam、Steam 创意工坊为 Valve Corporation 的商标/服务。\n"
            + "· 本项目为爱好者制作的**非官方**移植与启动器，与 Ludeon Studios、Valve 均无关联或授权关系；\n"
            + "· 本 APK **不包含**游戏本体、DLC、游戏素材或任何第三方付费模组内容；玩家必须使用自己合法拥有的游戏文件自行导入。\n"
            + "· 请勿分发游戏本体或未经授权的模组包；鼓励从 Steam 创意工坊或模组作者许可的渠道获取模组。";
        new AlertDialog.Builder(this)
            .setTitle("关于与致谢")
            .setMessage(text)
            .setPositiveButton("好", null)
            .show();
    }

    private void startAddGameImport()
    {
        try
        {
            startActivityForResult(new Intent(this, GameImportActivity.class), REQ_IMPORT_GAME);
        }
        catch (Throwable e)
        {
            toast("打不开导入界面：" + e.getMessage());
        }
    }

    private View buildDirectory()
    {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(12), dp(14), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(tv("数据目录", 16, C_TEXT, true));

        LinearLayout c = card();
        dirRow(c, "files 根目录", ext);
        dirRow(c, "游戏目录", game);
        dirRow(c, "Mods", new File(game, "Mods"));
        dirRow(c, "存档 Saves", new File(ludeon, "Saves"));
        dirRow(c, "配置 Config", new File(ludeon, "Config"));
        dirRow(c, "日志 Logs", new File(ludeon, "Logs"));
        dirRow(c, "快照 snapshots", snapshots);
        dirRow(c, "按键边框", borderDir());
        dirRow(c, "鼠标贴纸", cursorDir());
        body.addView(c);
        body.addView(tv("点一下把路径复制到剪贴板。", 11, C_MUTED, false));
        return scroll;
    }

    private View buildNav(boolean vertical)
    {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        nav.setBackground(round(C_CARD, C_LINE, 0));
        nav.setPadding(dp(vertical ? 4 : 8), dp(vertical ? 4 : 6), dp(vertical ? 4 : 8), dp(vertical ? 4 : 6));
        String[] names = { "主页", "模组", "工具", "AI" };
        if (vertical)
        {
            TextView title = tv("P17", 11, C_GOLD, true);
            title.setGravity(Gravity.CENTER);
            title.setPadding(0, dp(6), 0, dp(6));
            nav.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        for (int i = 0; i < names.length; i++)
        {
            final int index = i;
            TextView t = tv(names[i], vertical ? 13 : 14, C_MUTED, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(vertical ? dp(2) : 0, dp(vertical ? 14 : 10), vertical ? dp(2) : 0, dp(vertical ? 14 : 10));
            t.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    switchTab(index);
                }
            });
            navItems[i] = t;
            if (vertical)
            {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(4);
                nav.addView(t, lp);
            }
            else
            {
                nav.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
        }
        return nav;
    }

    private void switchTab(int i)
    {
        if (i < 0 || i >= pages.length || (i == 3 && pages[3] == null))
        {
            // old state files may still say tab 3 (the removed 目录 page): go to 工具
            i = i == 3 ? 2 : 0;
        }
        if (homeNoGame && i != 0)
        {
            toast("请先添加游戏（主页「添加游戏」）");
            return;
        }
        tabIndex = i;
        for (int k = 0; k < pages.length; k++)
        {
            if (pages[k] != null)
            {
                pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            }
        }
        if (navBar != null)
        {
            navBar.setVisibility(i == 4 ? View.GONE : View.VISIBLE);
        }
        if (padOverlay != null)
        {
            padOverlay.setVisibility(i == 4 ? View.VISIBLE : View.GONE);
        }
        if (padFloat != null && i != 4)
        {
            padFloat.setVisibility(View.GONE);
        }
        if (uiReady)
        {
            setRequestedOrientation(i == 4 ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                : (uiOrientLandscape ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
        }
        if (i == 4)
        {
            if (!padLoaded)
            {
                padLoad();
            }
            padRefreshSelection();
        }
        for (int k = 0; k < navItems.length; k++)
        {
            boolean on = k == i;
            navItems[k].setTextColor(on ? C_GOLD : C_MUTED);
            navItems[k].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            navItems[k].setBackground(on ? round(C_GOLD_BG, C_GOLD_HI, 6) : null);
        }
        if (i == 0)
        {
            refreshHome();
        }
    }

    // ---- home: what the cards show ----

    private void refreshHome()
    {
        if (homeSub == null)
        {
            return;
        }
        if (homeNoGame)
        {
            homeSub.setText("尚未添加游戏 · 请先导入你自己的 RimWorld 1.7");
            return;
        }
        if (!ready)
        {
            homeSub.setText("读取中…");
            return;
        }
        StringBuilder b = new StringBuilder();
        b.append(gameVersion()).append(" · ").append(mods.size()).append(" 个模组 · 启用 ").append(order.size());
        if (dirty)
        {
            b.append(" · 草稿未保存");
        }
        homeSub.setText(b.toString());
        refreshVersionNote();

        if (am == null)
        {
            am = (ActivityManager)getSystemService(ACTIVITY_SERVICE);
        }
        if (am != null)
        {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            memAvail = mi.availMem;
            memTotal = mi.totalMem;
        }

        if (statVal[0] != null)
        {
            statVal[0].setText(order.size() + " 个");
            statSub[0].setText("本地 " + mods.size() + " 个");
            statVal[1].setText(saveCount + " 份");
            statSub[1].setText(saveBytes > 0 ? sizeText(saveBytes) : "还没有存档");
            statVal[2].setText(sizeText(memAvail));
            statVal[2].setTextColor(C_GREEN);
            statSub[2].setText("共 " + sizeText(memTotal));
            if (memTotal > 0)
            {
                float usedMem = 1f - (float)memAvail / (float)memTotal;
                if (memBar != null)
                {
                    memBar.setFraction(usedMem);
                }
                statVal[2].setTextColor(memColor(usedMem));
                statSub[2].setText("已用 " + Math.round(usedMem * 100f) + "% · 共 " + sizeText(memTotal));
            }
            if (issues.isEmpty())
            {
                statVal[3].setText("正常");
                statVal[3].setTextColor(C_GREEN);
            }
            else
            {
                statVal[3].setText(issues.size() + " 个问题");
                statVal[3].setTextColor(C_WARN);
            }
            statSub[3].setText("启动前检查");
        }
        File log = new File(ludeon, "Logs/Port17.log");
        lastLaunch.setText(log.isFile()
            ? "上次启动 " + new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(log.lastModified()))
            : "还没有启动记录");

        if (perfSub != null)
        {
            if (perfMods.isEmpty())
            {
                perfState.setText("性能优化模组");
                perfSub.setText("没装：把 Performance Fish / Prepatcher / Fishery / RocketMan / Faster Game Loading 放进 Mods/ 后这里会出现开关");
                perfToggle.setVisibility(View.GONE);
            }
            else
            {
                boolean on = perfEnabled();
                perfState.setText("性能优化模组 · " + (on ? "已启用" : "已关闭"));
                perfSub.setText(perfNames() + "（" + perfMods.size() + " 个）");
                perfToggle.setVisibility(View.VISIBLE);
                perfToggle.setText(on ? "关闭" : "开启");
                perfToggle.setTextColor(on ? C_GOLD : C_MUTED);
            }
        }
        if (checkState != null)
        {
            checkState.setText(issues.isEmpty() ? "正常" : issues.size() + " 个问题");
            checkState.setTextColor(issues.isEmpty() ? C_GREEN : C_WARN);
        }
    }

    private boolean perfEnabled()
    {
        for (Mod m : perfMods)
        {
            if (order.contains(m.id))
            {
                return true;
            }
        }
        return false;
    }

    private String perfNames()
    {
        StringBuilder b = new StringBuilder();
        for (Mod m : perfMods)
        {
            if (b.length() > 0)
            {
                b.append("、");
            }
            b.append(m.name);
        }
        return b.toString();
    }

    private void togglePerfMods()
    {
        if (perfMods.isEmpty())
        {
            return;
        }
        boolean on = perfEnabled();
        for (Mod m : perfMods)
        {
            if (on)
            {
                order.remove(m.id);
            }
            else if (!isCore(m.id) && !order.contains(m.id))
            {
                String s2 = (m.id + " " + m.name).toLowerCase(Locale.US);
                boolean beforeCore = s2.contains("prepatcher") || s2.contains("fastergameloading") || s2.contains("faster game loading");
                if (beforeCore)
                {
                    // 这些要排在 Core 前面（它们的 About.xml 写了 loadBefore Core）
                    int ci = order.indexOf(OFFICIAL);
                    if (ci < 0)
                    {
                        ci = 0;
                    }
                    order.add(ci, m.id);
                }
                else
                {
                    order.add(m.id);
                }
            }
        }
        dirty = true;
        precheck();
        refreshLists();
        toast(on ? "性能模组已关闭（草稿，保存后生效）" : "性能模组已启用（草稿，保存后生效）");
    }

    private boolean isPerfMod(Mod mod)
    {
        String s = (mod.id + " " + mod.name).toLowerCase(Locale.US);
        return s.contains("performancefish") || s.contains("performance fish")
            || s.contains("prepatcher") || s.contains("fishery") || s.contains("rocketman")
            || s.contains("fastergameloading") || s.contains("faster game loading");
    }

    private int perfRank(Mod mod)
    {
        String s = (mod.id + " " + mod.name).toLowerCase(Locale.US);
        if (s.contains("prepatcher"))
        {
            return 0;
        }
        if (s.contains("fishery"))
        {
            return 1;
        }
        if (s.contains("performancefish") || s.contains("performance fish"))
        {
            return 2;
        }
        if (s.contains("fastergameloading") || s.contains("faster game loading"))
        {
            return 3;
        }
        if (s.contains("rocketman"))
        {
            return 4;
        }
        return 5;
    }

    private long[] saveInfo()
    {
        File[] files = new File(ludeon, "Saves").listFiles();
        long count = 0;
        long bytes = 0;
        if (files != null)
        {
            for (File f : files)
            {
                if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".rws"))
                {
                    count++;
                    bytes += f.length();
                }
            }
        }
        return new long[] { count, bytes };
    }

    private String sizeText(long bytes)
    {
        if (bytes >= 1073741824L)
        {
            return String.format(Locale.US, "%.1f GB", bytes / 1073741824.0);
        }
        if (bytes >= 1048576L)
        {
            return String.format(Locale.US, "%.0f MB", bytes / 1048576.0);
        }
        if (bytes >= 1024L)
        {
            return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        }
        return bytes + " B";
    }

    private void showIssues()
    {
        diagnoseDialog();
    }

    private String pad3(int n)
    {
        return n < 10 ? "00" + n : (n < 100 ? "0" + n : "" + n);
    }

    // 依赖与排序诊断：错误（缺文件夹 / 缺依赖）+ 弱建议（未声明支持 1.7），带「智能排序」一行。
    private void diagnoseDialog()
    {
        List<String> errors = new ArrayList<String>();
        List<String> weak = new ArrayList<String>();
        Map<String, Integer> rankOf = new HashMap<String, Integer>();
        for (int i = 0; i < order.size(); i++)
        {
            rankOf.put(order.get(i), i + 1);
        }
        Set<String> on = new HashSet<String>(order);
        for (Mod mod : mods)
        {
            boolean enabled = on.contains(mod.id);
            Integer rank = rankOf.get(mod.id);
            String num = rank == null ? "" : "#" + pad3(rank) + " ";
            if (enabled)
            {
                if (!mod.present)
                {
                    errors.add(num + mod.name + " — 缺文件夹");
                }
                for (String dep : mod.deps)
                {
                    if (!on.contains(dep))
                    {
                        errors.add(num + mod.name + " — 缺依赖 " + dep);
                    }
                }
            }
            if (mod.supported.length() > 0 && !mod.supported.contains("1.7"))
            {
                weak.add(num + mod.name + " — 未声明支持 1.7（如实际可运行可忽略）");
            }
        }
        StringBuilder b = new StringBuilder();
        b.append("错误 ").append(errors.size()).append(" 条 · 弱建议/兼容参考 ").append(weak.size()).append(" 条\n\n");
        if (errors.isEmpty())
        {
            b.append("【错误】无\n\n");
        }
        else
        {
            b.append("【错误】\n");
            for (String s : errors)
            {
                b.append("· ").append(s).append("\n");
            }
            b.append("\n");
        }
        if (!weak.isEmpty())
        {
            b.append("【弱建议 / 兼容参考（通常无害）】\n");
            int n = Math.min(weak.size(), 60);
            for (int i = 0; i < n; i++)
            {
                b.append("· ").append(weak.get(i)).append("\n");
            }
            if (weak.size() > n)
            {
                b.append("… 还有 ").append(weak.size() - n).append(" 条");
            }
        }
        TextView text = tv(b.toString(), 13, C_TEXT, false);
        text.setLineSpacing(dp(2), 1f);
        text.setPadding(dp(16), dp(12), dp(16), dp(12));
        ScrollView sv = new ScrollView(this);
        sv.addView(text);
        new AlertDialog.Builder(this)
            .setTitle("依赖与排序诊断")
            .setView(sv)
            .setPositiveButton("智能排序", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    smartSort();
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void sortHelp()
    {
        new AlertDialog.Builder(this)
            .setMessage("「智能排序」只做三件事：\n\n1. 官方内容在前（Core → 各 DLC），Harmony 紧随；\n2. 按模组自己声明的 loadAfter / loadBefore 调整前后；\n3. 按 modDependencies 把依赖排到使用它的模组之前。\n\n不联网、不用社区规则库；排完请检查一遍再保存。\n\n手动排序：长按 ☰ 拖到目标位置松开；或点一个 #序号 拎起，再点另一个序号放下。")
            .setPositiveButton("好", null)
            .show();
    }

    private void copy(String text)
    {
        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null)
        {
            cm.setPrimaryClip(ClipData.newPlainText("path", text));
        }
        toast("已复制：" + text);
    }

    // ---- small view helpers (no res/: everything is drawn from code) ----

    private LinearLayout card()
    {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(frame(C_CARD, C_LINE, 4, false));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(12);
        c.setLayoutParams(p);
        return c;
    }

    private LinearLayout row()
    {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private View divider()
    {
        View v = new View(this);
        v.setBackgroundColor(C_LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        p.topMargin = dp(8);
        p.bottomMargin = dp(8);
        v.setLayoutParams(p);
        return v;
    }

    private View spacer()
    {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    private TextView tv(String text, float size, int color, boolean bold)
    {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size * uiDp * (landCompact ? LAND_SCALE : 1f));
        t.setTextColor(color);
        if (bold)
        {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private TextView btnPrimary(String text, View.OnClickListener click)
    {
        TextView b = tv(text, 14, 0xFFFFF4DE, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setBackground(bevel(C_GOLD_BG, C_GOLD_HI, C_GOLD_LO, 4));
        b.setOnClickListener(click);
        return b;
    }

    private TextView btnBox(String text, View.OnClickListener click)
    {
        TextView b = tv(text, 14, C_TEXT, false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setBackground(option(false));
        b.setOnClickListener(click);
        return b;
    }

    private TextView btnSmall(String text, View.OnClickListener click)
    {
        TextView b = tv(text, 12, C_TEXT, false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(4), dp(6), dp(4), dp(6));
        b.setBackground(option(false));
        b.setOnClickListener(click);
        return b;
    }

    private LinearLayout.LayoutParams btnSmallWeight()
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(landCompact ? 26 : 34), 1f);
        p.setMargins(dp(3), 0, dp(3), 0);
        return p;
    }

    private TextView btnTab(String text, boolean on, View.OnClickListener click)
    {
        TextView b = tv(text, 14, C_TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        b.setOnClickListener(click);
        styleTab(b, on);
        return b;
    }

    private void styleTab(TextView b, boolean on)
    {
        if (b == null)
        {
            return;
        }
        b.setBackground(on ? bevel(C_GOLD_BG, C_GOLD_HI, C_GOLD_LO, 4) : option(false));
        b.setTextColor(on ? 0xFFFFF4DE : C_TEXT);
        b.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private TextView chip(String text, View.OnClickListener click)
    {
        TextView c = tv(text, 12, C_MUTED, false);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(6), dp(6), dp(6), dp(6));
        c.setOnClickListener(click);
        styleChip(c, false);
        return c;
    }

    private void styleChip(TextView c, boolean on)
    {
        if (c == null)
        {
            return;
        }
        c.setBackground(on ? bevel(C_GOLD_BG, C_GOLD_HI, C_GOLD_LO, 4) : option(false));
        c.setTextColor(on ? 0xFFFFF4DE : C_MUTED);
        c.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private TextView pillText(String text, int fill, int textColor, int line, int radiusDp)
    {
        TextView t = tv(text, 12, textColor, true);
        t.setPadding(dp(9), dp(4), dp(9), dp(4));
        if (fill == C_CARD2)
        {
            t.setBackground(option(false));
        }
        else
        {
            t.setBackground(round(fill, line, radiusDp));
        }
        return t;
    }

    private LinearLayout statCard(int i, String title)
    {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(frame(C_CARD, C_LINE, 4, false));
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        c.addView(tv(title, 12, C_MUTED, false));
        statVal[i] = tv("—", 22, C_TEXT, true);
        c.addView(statVal[i]);
        statSub[i] = tv("", 11, C_MUTED, false);
        c.addView(statSub[i]);
        return c;
    }

    private LinearLayout.LayoutParams colWeight()
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(104), 1f);
        p.setMargins(dp(5), dp(5), dp(5), 0);
        return p;
    }

    private LinearLayout.LayoutParams btnWeight()
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1f);
        p.setMargins(dp(4), 0, dp(4), 0);
        return p;
    }

    private View toolRow(String title, String sub, View.OnClickListener click)
    {
        LinearLayout r = row();
        r.setPadding(dp(6), dp(9), dp(6), dp(9));
        r.setBackground(press(C_CARD, 0, 4));
        r.setOnClickListener(click);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(tv(title, 14, C_TEXT, false));
        if (sub != null && sub.length() > 0)
        {
            col.addView(tv(sub, 11, C_MUTED, false));
        }
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(tv("›", 18, C_MUTED, false));
        return r;
    }

    private LinearLayout clickableRow(TextView title, TextView sub, View.OnClickListener click)
    {
        LinearLayout r = row();
        r.setPadding(dp(4), dp(9), dp(4), dp(9));
        r.setBackground(press(C_CARD, 0, 4));
        r.setOnClickListener(click);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(title);
        col.addView(sub);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(tv("›", 18, C_MUTED, false));
        return r;
    }

    private void dirRow(LinearLayout card, String title, final File dir)
    {
        final String path = dir.getAbsolutePath();
        card.addView(toolRow(title, path, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                copy(path);
            }
        }));
    }

    // Opens a folder: the system Files app could only read our provider, other file managers (MT / NP / ...) take a
    // file path, so both kinds are offered, plus copying the path.
    private void openDir(final File dir)
    {
        final List<String> labels = new ArrayList<String>();
        final List<Intent> intents = new ArrayList<Intent>();
        try
        {
            Intent sys = FilesProvider.folderIntent(this, dir);
            if (sys != null)
            {
                labels.add("系统文件");
                intents.add(sys);
            }
        }
        catch (Throwable ignored)
        {
        }
        PackageManager pm = getPackageManager();
        Uri furi = Uri.fromFile(dir);
        String[] types = { "vnd.android.document/directory", "resource/folder" };
        Set<String> seen = new HashSet<String>();
        for (String type : types)
        {
            List<ResolveInfo> rs = null;
            try
            {
                rs = pm.queryIntentActivities(new Intent(Intent.ACTION_VIEW).setDataAndType(furi, type), 0);
            }
            catch (Throwable problem)
            {
                rs = null;
            }
            if (rs == null)
            {
                continue;
            }
            for (ResolveInfo ri : rs)
            {
                if (ri.activityInfo == null)
                {
                    continue;
                }
                String key = ri.activityInfo.packageName + "/" + ri.activityInfo.name;
                if (key.startsWith(getPackageName() + "/") || seen.contains(key))
                {
                    continue;
                }
                seen.add(key);
                labels.add(ri.loadLabel(pm) + "");
                Intent it = new Intent(Intent.ACTION_VIEW).setDataAndType(furi, type);
                it.setClassName(ri.activityInfo.packageName, ri.activityInfo.name);
                intents.add(it);
            }
        }
        labels.add("复制路径");
        new AlertDialog.Builder(this)
            .setTitle(dir.getName())
            .setItems(labels.toArray(new String[labels.size()]), new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    if (which >= intents.size())
                    {
                        copy(dir.getAbsolutePath());
                        return;
                    }
                    try
                    {
                        startActivity(intents.get(which));
                    }
                    catch (Exception e)
                    {
                        toast("打不开：" + e.getMessage());
                    }
                }
            })
            .show();
    }

    private GradientDrawable round(int fill, int stroke, int radiusDp)
    {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0)
        {
            g.setStroke(Math.max(1, dp(1)), stroke);
        }
        return g;
    }

    private StateListDrawable press(int fill, int stroke, int radiusDp)
    {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[] { android.R.attr.state_pressed }, round(lift(fill), stroke, radiusDp));
        sd.addState(new int[0], round(fill, stroke, radiusDp));
        return sd;
    }

    private int lift(int c)
    {
        return Color.argb(Color.alpha(c), Math.min(255, Color.red(c) + 20), Math.min(255, Color.green(c) + 17), Math.min(255, Color.blue(c) + 12));
    }

    // ---- 泰南风 3D widgets: bevel buttons (light top/right, dark left/bottom) and framed option boxes ----

    private StateListDrawable bevel(int fill, int hi, int lo, int radiusDp)
    {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[] { android.R.attr.state_pressed }, new Bevel(lift(lo), lo, fill, radiusDp));
        sd.addState(new int[0], new Bevel(fill, hi, lo, radiusDp));
        return sd;
    }

    private StateListDrawable option(boolean selected)
    {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[] { android.R.attr.state_pressed }, new Frame(lift(C_OPT_FILL), C_OPT_LINE, 4, true));
        sd.addState(new int[0], new Frame(C_OPT_FILL, C_OPT_LINE, 4, true));
        return sd;
    }

    private Drawable frame(int fill, int line, int radiusDp, boolean thickBottom)
    {
        return new Frame(fill, line, radiusDp, thickBottom);
    }

    private final class Bevel extends Drawable
    {
        final int fill, hi, lo;
        final float r;

        Bevel(int fill, int hi, int lo, int radiusDp)
        {
            this.fill = fill;
            this.hi = hi;
            this.lo = lo;
            this.r = dp(radiusDp);
        }

        @Override
        public void draw(Canvas canvas)
        {
            RectF b = new RectF(getBounds());
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(fill);
            canvas.drawRoundRect(b, r, r, p);
            float e = Math.max(2f, dp(2));
            Path clip = new Path();
            clip.addRoundRect(b, r, r, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            p.setColor(hi);
            canvas.drawRect(b.left, b.top, b.right, b.top + e, p);
            canvas.drawRect(b.right - e, b.top, b.right, b.bottom, p);
            p.setColor(lo);
            canvas.drawRect(b.left, b.top, b.left + e, b.bottom, p);
            canvas.drawRect(b.left, b.bottom - e, b.right, b.bottom, p);
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha)
        {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter)
        {
        }

        @Override
        public int getOpacity()
        {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private final class Frame extends Drawable
    {
        final int fill, line;
        final float r;
        final boolean thick;

        Frame(int fill, int line, int radiusDp, boolean thick)
        {
            this.fill = fill;
            this.line = line;
            this.r = dp(radiusDp);
            this.thick = thick;
        }

        @Override
        public void draw(Canvas canvas)
        {
            RectF b = new RectF(getBounds());
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(fill);
            canvas.drawRoundRect(b, r, r, p);
            float e = Math.max(1f, dp(1));
            float eb = thick ? e * 2f : e;
            Path clip = new Path();
            clip.addRoundRect(b, r, r, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            p.setColor(line);
            canvas.drawRect(b.left, b.top, b.right, b.top + e, p);
            canvas.drawRect(b.left, b.top, b.left + e, b.bottom, p);
            canvas.drawRect(b.right - e, b.top, b.right, b.bottom, p);
            canvas.drawRect(b.left, b.bottom - eb, b.right, b.bottom, p);
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha)
        {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter)
        {
        }

        @Override
        public int getOpacity()
        {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    // ---- mod icons and About.xml text ----

    private final Map<String, Bitmap> iconCache = new HashMap<String, Bitmap>();

    private Bitmap iconOf(Mod mod)
    {
        File f = bigIcons && mod.bigIcon != null ? mod.bigIcon : mod.icon;
        if (f == null)
        {
            f = mod.bigIcon;
        }
        if (f == null)
        {
            return null;
        }
        String key = f.getAbsolutePath();
        if (iconCache.containsKey(key))
        {
            return iconCache.get(key);
        }
        Bitmap bmp = null;
        try
        {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(key, o);
            int sample = 1;
            while (o.outWidth / sample > 160 || o.outHeight / sample > 160)
            {
                sample *= 2;
            }
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            bmp = BitmapFactory.decodeFile(key, o);
        }
        catch (Throwable problem)
        {
            bmp = null;
        }
        iconCache.put(key, bmp);
        return bmp;
    }

    private String letterOf(Mod mod)
    {
        String s = mod.name == null ? "" : mod.name.trim();
        return s.length() == 0 ? "?" : s.substring(0, 1).toUpperCase(Locale.US);
    }

    private int colorFor(String id)
    {
        int[] cols = { 0xFF4C5B70, 0xFF5A6B4C, 0xFF6B5A3F, 0xFF5A4A6B, 0xFF4C6B6A, 0xFF6B4C55 };
        return cols[Math.abs(id.hashCode()) % cols.length];
    }

    private boolean hasDllIn(File d, int depth)
    {
        if (d == null || !d.isDirectory() || depth < 0)
        {
            return false;
        }
        File[] fs = d.listFiles();
        if (fs == null)
        {
            return false;
        }
        for (File f : fs)
        {
            if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".dll"))
            {
                return true;
            }
            if (f.isDirectory() && hasDllIn(f, depth - 1))
            {
                return true;
            }
        }
        return false;
    }

    private String plain(String xml)
    {
        String s = xml.replaceAll("(?s)<!--.*?-->", " ");
        s = s.replaceAll("<br[^>]*>", "\n").replaceAll("</p>", "\n");
        s = s.replaceAll("<[^>]+>", "");
        s = s.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'");
        return s.trim();
    }

    // 泰南风：跟「立即启动」同款的金色渐变按钮（btnPrimary），只是小一号
    private TextView btnBright(String text, View.OnClickListener click)
    {
        TextView b = tv(text, 13, 0xFFFFF4DE, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), dp(5), dp(14), dp(5));
        b.setBackground(bevel(C_GOLD_BG, C_GOLD_HI, C_GOLD_LO, 4));
        b.setOnClickListener(click);
        return b;
    }

    private int dp(int value)
    {
        return (int)(value * getResources().getDisplayMetrics().density * uiDp * (landCompact ? LAND_SCALE : 1f) + 0.5f);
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
                final long[] saves = saveInfo();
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
                        saveCount = (int)saves[0];
                        saveBytes = saves[1];
                        if (pendingFilter != null)
                        {
                            filter = pendingFilter;
                        }
                        modTab = pendingModTab;
                        modFilter = pendingModFilter;
                        if (pendingOrder != null && pendingOrder.size() > 0)
                        {
                            java.util.Map<String, String> knownLow = new java.util.HashMap<String, String>();
                            for (Mod m : mods)
                            {
                                knownLow.put(m.id.toLowerCase(Locale.US), m.id);
                            }
                            List<String> clean = new ArrayList<String>();
                            Set<String> seenIds = new HashSet<String>();
                            for (int pi = 0; pi < pendingOrder.size(); pi++)
                            {
                                String raw = pendingOrder.get(pi);
                                if (raw == null)
                                {
                                    continue;
                                }
                                String id = knownLow.get(raw.trim().toLowerCase(Locale.US));
                                if (id != null && seenIds.add(id))
                                {
                                    clean.add(id);
                                }
                            }
                            if (!clean.isEmpty())
                            {
                                order.clear();
                                order.addAll(clean);
                                dirty = pendingDirty;
                            }
                            pendingOrder = null;
                        }
                        if (keepOrderOnLoad != null && keepOrderOnLoad.size() > 0)
                        {
                            java.util.Map<String, String> knownLow2 = new java.util.HashMap<String, String>();
                            for (Mod m : mods)
                            {
                                knownLow2.put(m.id.toLowerCase(Locale.US), m.id);
                            }
                            List<String> clean2 = new ArrayList<String>();
                            Set<String> seen2 = new HashSet<String>();
                            for (int ki = 0; ki < keepOrderOnLoad.size(); ki++)
                            {
                                String raw = keepOrderOnLoad.get(ki);
                                if (raw == null)
                                {
                                    continue;
                                }
                                String id = knownLow2.get(raw.trim().toLowerCase(Locale.US));
                                if (id != null && seen2.add(id))
                                {
                                    clean2.add(id);
                                }
                            }
                            if (!clean2.isEmpty())
                            {
                                order.clear();
                                order.addAll(clean2);
                                dirty = keepDirtyOnLoad;
                            }
                            keepOrderOnLoad = null;
                            keepDirtyOnLoad = false;
                        }
                        padLoad();
                        perfMods.clear();
                        for (Mod m : mods)
                        {
                            if (isPerfMod(m))
                            {
                                perfMods.add(m);
                            }
                        }
                        Collections.sort(perfMods, new Comparator<Mod>()
                        {
                            @Override
                            public int compare(Mod a, Mod b)
                            {
                                int ra = perfRank(a);
                                int rb = perfRank(b);
                                return ra != rb ? ra - rb : a.label().compareToIgnoreCase(b.label());
                            }
                        });
                        precheck();
                        refreshLists();
                        if (pendingTab >= 0)
                        {
                            switchTab(pendingTab);
                            if (pendingTab == 4)
                            {
                                padMode = pendingPadMode;
                                applyPadMode();
                                padSel = pendingPadSel;
                                padRefreshSelection();
                            }
                        }
                        pendingTab = -1;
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
                String ownId = ownPackageId(xml);
                if (ownId == null)
                {
                    continue;
                }
                Mod mod = new Mod();
                mod.id = ownId;
                Matcher name = NAME.matcher(xml);
                mod.name = name.find() ? name.group(1) : mod.id;
                Matcher author = AUTHOR.matcher(xml);
                mod.author = author.find() ? plain(author.group(1)).trim() : "";
                Matcher supported = SUPPORTED.matcher(xml);
                mod.supported = supported.find() ? supported.group(1).trim() : "";
                mod.dir = dir;
                File aboutDir = new File(dir, "About");
                File ic = findFile(aboutDir, "ModIcon.png");
                if (ic == null)
                {
                    ic = findFile(aboutDir, "icon.png");
                }
                if (ic == null)
                {
                    ic = findFile(aboutDir, "Preview.png");
                }
                mod.icon = ic;
                mod.bigIcon = findFile(aboutDir, "Preview.png");
                mod.hasDll = hasDllIn(new File(dir, "Assemblies"), 1);
                Matcher desc = DESC.matcher(xml);
                if (desc.find())
                {
                    mod.desc = plain(desc.group(1));
                }
                collect(xml, DEPS, mod.deps);
                collect(xml, AFTER, mod.after);
                collect(xml, BEFORE, mod.before);
                collect(xml, INCOMPAT, mod.incompatible);
                collect(xml, FORCE_AFTER, mod.forceAfter);
                collect(xml, FORCE_BEFORE, mod.forceBefore);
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
        // The game's own content sits in game/Data/<name>; Core and the DLCs only have About/Preview.png
        officialIcon(found.get(OFFICIAL), "Core");
        for (int i = 0; i < DLCS.length; i++)
        {
            officialIcon(found.get(DLCS[i]), dlcNames[i]);
        }
        return found;
    }

    private File findFile(File dir, String name)
    {
        if (dir == null || !dir.isDirectory())
        {
            return null;
        }
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return null;
        }
        for (File f : fs)
        {
            if (f.isFile() && f.getName().equalsIgnoreCase(name))
            {
                return f;
            }
        }
        return null;
    }

    private void officialIcon(Mod mod, String folder)
    {
        if (mod == null)
        {
            return;
        }
        File about = new File(new File(new File(game, "Data"), folder), "About");
        File ic = findFile(about, "ModIcon.png");
        if (ic == null)
        {
            ic = findFile(about, "Preview.png");
        }
        if (ic != null)
        {
            mod.icon = ic;
        }
        mod.bigIcon = findFile(about, "Preview.png");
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

    // 模组自己的 packageId：跳过依赖/加载顺序/简介等嵌套块里的 <packageId>（有些老模组自己没有 packageId）
    private static String ownPackageId(String xml)
    {
        if (xml == null)
        {
            return null;
        }
        String s = xml;
        String[] blocks = { "modDependencies", "loadAfter", "loadBefore", "forceLoadAfter", "forceLoadBefore", "incompatibleWith", "suggests", "description", "modDependenciesByVersion", "loadAfterByVersion", "loadBeforeByVersion", "modMetaData" };
        for (int i = 0; i < blocks.length; i++)
        {
            s = s.replaceAll("(?s)<" + blocks[i] + ">.*?</" + blocks[i] + ">", "");
            s = s.replaceAll("(?s)<" + blocks[i] + ">.*?</" + blocks[i] + "\\s*>", "");
        }
        Matcher m = PACKAGE.matcher(s);
        return m.find() ? m.group(1) : null;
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

    private int orderIndexCi(String id)
    {
        if (id == null)
        {
            return -1;
        }
        for (int i = 0; i < order.size(); i++)
        {
            if (order.get(i).equalsIgnoreCase(id))
            {
                return i;
            }
        }
        return -1;
    }

    private static int idxCi(List<String> list, String id)
    {
        if (list == null || id == null)
        {
            return -1;
        }
        for (int i = 0; i < list.size(); i++)
        {
            if (list.get(i).equalsIgnoreCase(id))
            {
                return i;
            }
        }
        return -1;
    }

    private static int officialCanon(String id)
    {
        if (id == null)
        {
            return -1;
        }
        if (id.equals(OFFICIAL))
        {
            return 0;
        }
        for (int i = 0; i < DLCS.length; i++)
        {
            if (id.equals(DLCS[i]))
            {
                return i + 1;
            }
        }
        return -1;
    }

    private void refreshWorkshopNotice()
    {
        if (wsNotice == null)
        {
            return;
        }
        String line = "";
        try
        {
            File f = new File(game, "workshop-updates.txt");
            if (f.isFile())
            {
                String body = read(f).trim();
                if (body.length() > 0)
                {
                    int n = body.split("\n").length;
                    wsUpdateNames = body;
                    line = "Steam 创意工坊：" + n + " 个模组有更新（点此打开工坊）";
                }
            }
        }
        catch (Throwable ignored)
        {
        }
        if (line.length() == 0)
        {
            line = "Steam 创意工坊：打开工坊（会启动游戏）";
            wsUpdateNames = "";
        }
        wsNotice.setText(line);
        wsNotice.setVisibility(View.VISIBLE);
    }

    private void refreshLists()
    {
        refreshWorkshopNotice();
        if (!ready)
        {
            return;
        }
        if (moveId != null && (byId(moveId) == null || !order.contains(moveId)))
        {
            moveId = null;
        }
        applyMoveUi();
        if (delInactiveBtn != null)
        {
            delInactiveBtn.setVisibility(modTab == 1 ? View.VISIBLE : View.GONE);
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
        if (colActiveHead != null)
        {
            colActiveHead.setText("已启用 (" + activeView.size() + ")");
            colInactiveHead.setText("未启用 (" + inactiveView.size() + ")");
        }
        if (tabActive != null)
        {
            tabActive.setText("已启用 (" + activeView.size() + ")");
            tabInactive.setText("未启用 (" + inactiveView.size() + ")");
            styleTab(tabActive, modTab == 0);
            styleTab(tabInactive, modTab == 1);
            styleChip(chipAll, modFilter == 0);
            styleChip(chipBad, modFilter == 1);
            styleChip(chipDll, modFilter == 2);
        }
        if (summary != null)
        {
            summary.setText("已启用 " + order.size() + " / " + mods.size());
        }
        if (health != null)
        {
            if (issues.isEmpty())
            {
                health.setText("健康");
                health.setTextColor(C_GREEN);
            }
            else
            {
                health.setText(issues.size() + " 个问题");
                health.setTextColor(C_WARN);
            }
        }
        if (modAdapter != null)
        {
            modAdapter.notifyDataSetChanged();
        }
        if (modAdapter2 != null)
        {
            modAdapter2.notifyDataSetChanged();
        }
        updateStatus();
    }

    private boolean matches(Mod mod)
    {
        if (filter.length() > 0
            && !mod.name.toLowerCase(Locale.US).contains(filter)
            && !mod.id.toLowerCase(Locale.US).contains(filter))
        {
            return false;
        }
        if (modFilter == 1)
        {
            return problemOf(mod) != null;
        }
        if (modFilter == 2)
        {
            return mod.hasDll;
        }
        return true;
    }

    private String problemOf(Mod mod)
    {
        if (!mod.present)
        {
            return "缺文件夹";
        }
        if (mod.supported.length() > 0 && !mod.supported.contains("1.7"))
        {
            return "未声明支持 1.7";
        }
        Set<String> on = new HashSet<String>(order);
        for (String dep : mod.deps)
        {
            if (!on.contains(dep))
            {
                return "缺依赖 " + dep;
            }
        }
        return null;
    }

    private void updateStatus()
    {
        refreshHome();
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
        java.util.ArrayList<String> beforeOrder = new java.util.ArrayList<String>(order);
        if (active)
        {
            order.remove(mod.id);
        }
        else if (!order.contains(mod.id))
        {
            order.add(mod.id);
        }
        addModOrderStep("toggle", beforeOrder);
        dirty = true;
        precheck();
        refreshLists();
    }

    private boolean longPress(final boolean active, final int position)
    {
        final List<Mod> list = active ? activeView : inactiveView;
        if (position < 0 || position >= list.size())
        {
            return false;
        }
        final Mod mod = list.get(position);
        if (active)
        {
            startMove(mod);
            return true;
        }
        List<String> items = new ArrayList<String>();
        items.add("详情");
        if (active && !isCore(mod.id))
        {
            items.add("上移");
            items.add("下移");
            items.add("移到最前");
            items.add("移动…");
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
                    else if (what.equals("移动…"))
                    {
                        startMove(mod);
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

    // 移动模式的界面切换：顶部原按钮 ↔ 放最上面/放最下面…，并刷新列表行
    private void applyMoveUi()
    {
        boolean moving = moveId != null && modTab == 0;
        if (actionsRow != null)
        {
            actionsRow.setVisibility(moving ? View.GONE : View.VISIBLE);
        }
        if (moveTop != null)
        {
            moveTop.setVisibility(moving ? View.VISIBLE : View.GONE);
        }
        if (modAdapter != null)
        {
            modAdapter.notifyDataSetChanged();
        }
    }

    private void startMove(Mod mod)
    {
        moveId = mod == null ? null : mod.id;
        if (modTab != 0)
        {
            modTab = 0;
        }
        refreshLists();
        applyMoveUi();
        if (mod != null)
        {
            toast("已拎起 " + mod.name + "：点某行右侧「放上面 / 放下面」");
        }
    }

    private void movePlace(String targetId, boolean before)
    {
        if (moveId == null || targetId == null || moveId.equals(targetId))
        {
            return;
        }
        order.remove(moveId);
        int idx = order.indexOf(targetId);
        if (idx < 0)
        {
            order.add(moveId);
        }
        else
        {
            order.add(before ? idx : idx + 1, moveId);
        }
        dirty = true;
        moveId = null;
        precheck();
        refreshLists();
    }

    private void moveEdge(boolean top)
    {
        if (moveId == null)
        {
            return;
        }
        order.remove(moveId);
        if (top)
        {
            order.add(0, moveId);
        }
        else
        {
            order.add(order.size(), moveId);
        }
        dirty = true;
        precheck();
        refreshLists();
    }

    private void moveAfterOfficial()
    {
        if (moveId == null)
        {
            return;
        }
        order.remove(moveId);
        int idx = 0;
        for (int i = 0; i < order.size(); i++)
        {
            if (isOfficial(order.get(i)))
            {
                idx = i + 1;
            }
        }
        order.add(idx, moveId);
        dirty = true;
        precheck();
        refreshLists();
    }

    private void moveToNumber()
    {
        if (moveId == null)
        {
            return;
        }
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(14);
        input.setTextColor(C_TEXT);
        input.setHint("1 - " + order.size());
        new AlertDialog.Builder(this)
            .setTitle("移到第几位？")
            .setView(input)
            .setPositiveButton("移到", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (moveId == null)
                    {
                        return;
                    }
                    int n;
                    try
                    {
                        n = Integer.parseInt(input.getText().toString().trim());
                    }
                    catch (Exception e)
                    {
                        return;
                    }
                    order.remove(moveId);
                    int idx = Math.max(0, Math.min(order.size(), n - 1));
                    order.add(idx, moveId);
                    dirty = true;
                    precheck();
                    refreshLists();
                }
            })
            .setNegativeButton("取消", null)
            .show();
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
            order.add(Math.max(0, at - 1), mod.id);
        }
        else if (what.equals("下移"))
        {
            order.add(Math.min(order.size(), at + 1), mod.id);
        }
        else
        {
            order.add(0, mod.id);
        }
        dirty = true;
        refreshLists();
        int index = activeView.indexOf(mod);
        if (index >= 0)
        {
            if (modList != null)
            {
                modList.setSelection(index);
            }
        }
    }

    // ---- mod rows: tap = description, double tap = enable/disable, handle menu ----

    private void dragTapRow(Mod mod, boolean active, int position)
    {
        long now = System.currentTimeMillis();
        if (tapMod == mod && now - tapAt < 500)
        {
            tapMod = null;
            toggle(active, position);
            return;
        }
        tapMod = mod;
        tapAt = now;
    }

    private void tapRow(boolean active, int position)
    {
        final List<Mod> list = active ? activeView : inactiveView;
        if (position < 0 || position >= list.size())
        {
            return;
        }
        final Mod mod = list.get(position);
        long now = System.currentTimeMillis();
        if (tapMod == mod && now - tapAt < 450)
        {
            tapMod = null;
            toggle(active, position);
            return;
        }
        tapMod = mod;
        tapAt = now;
        ui.postDelayed(new Runnable()
        {
            @Override
            public void run()
            {
                if (tapMod == mod && System.currentTimeMillis() - tapAt >= 400)
                {
                    tapMod = null;
                    details(mod);
                }
            }
        }, 420);
    }

    private void moveMenu(final int position)
    {
        if (modTab != 0 || position < 0 || position >= activeView.size())
        {
            return;
        }
        final Mod mod = activeView.get(position);
        final String[] items = { "上移", "下移", "移到最前", "详情" };
        new AlertDialog.Builder(this)
            .setTitle(mod.name)
            .setItems(items, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    if (which == 3)
                    {
                        details(mod);
                    }
                    else
                    {
                        move(mod, items[which]);
                    }
                }
            })
            .show();
    }

    private void details(final Mod mod)
    {
        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(12), dp(16), dp(12));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Bitmap pic = null;
        if (mod.bigIcon != null)
        {
            pic = thumbOf(mod.bigIcon);
        }
        if (pic == null && mod.icon != null)
        {
            pic = thumbOf(mod.icon);
        }
        if (pic != null)
        {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageBitmap(pic);
            body.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        }
        body.addView(tv(mod.name, 19, C_TEXT, true));
        body.addView(tv(mod.id, 12, C_MUTED, false));
        if (mod.author.length() > 0)
        {
            body.addView(tv("作者：" + mod.author, 12, C_MUTED, false));
        }
        // 来自 Steam 创意工坊：文件夹名就是工坊物品 id（纯数字）
        String wsidStr = "";
        if (mod.dir != null)
        {
            String fn = mod.dir.getName();
            boolean digits = fn.length() >= 5;
            for (int i = 0; i < fn.length() && digits; i++)
            {
                if (fn.charAt(i) < '0' || fn.charAt(i) > '9')
                {
                    digits = false;
                }
            }
            if (digits)
            {
                wsidStr = fn;
            }
        }
        if (wsidStr.length() > 0)
        {
            final String wsid = wsidStr;
            LinearLayout wrow = row();
            wrow.setPadding(0, dp(6), 0, dp(2));
            wrow.addView(pillText("创意工坊 #" + wsid, C_CARD2, C_GOLD, C_LINE2, 12));
            TextView wopen = pillText("打开工坊页面", C_GOLD_BG, C_TEXT, C_GOLD_HI, 12);
            wopen.setPadding(dp(10), dp(5), dp(10), dp(5));
            wopen.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    try
                    {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://steamcommunity.com/sharedfiles/filedetails/?id=" + wsid)));
                    }
                    catch (Throwable e)
                    {
                        toast("打不开浏览器：" + e.getMessage());
                    }
                }
            });
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.leftMargin = dp(6);
            wrow.addView(wopen, wlp);
            body.addView(wrow);
        }

        // tags: version compatibility (1.7 green / 1.6 yellow / older red), state, DLL, missing folder
        LinearLayout tags = row();
        tags.setPadding(0, dp(6), 0, 0);
        addTag(tags, versionTag(mod));
        addTag(tags, pillText(order.contains(mod.id) ? "已启用" : "未启用", C_CARD2, order.contains(mod.id) ? C_GREEN : C_MUTED, C_LINE2, 12));
        if (mod.hasDll)
        {
            addTag(tags, pillText("含 DLL", C_CARD2, C_GOLD, C_LINE2, 12));
        }
        if (!mod.present)
        {
            addTag(tags, pillText("文件夹缺失", C_CARD2, C_BAD, C_LINE2, 12));
        }
        body.addView(tags);

        // prerequisites: a missing one is flagged with a red "!"
        if (!mod.deps.isEmpty())
        {
            body.addView(sectionTitle("前置模组"));
            for (String d : mod.deps)
            {
                Mod dep = byId(d);
                boolean missing = dep == null || !dep.present;
                boolean off = !missing && !order.contains(d);
                LinearLayout line = row();
                line.setPadding(0, dp(2), 0, dp(2));
                line.addView(tv(dep == null ? d : dep.name + "  ·  " + d, 13, missing ? C_BAD : (off ? C_WARN : C_TEXT), false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (missing)
                {
                    TriBadge b = new TriBadge(this);
                    b.setBadge(0xFFC0473E, "!");
                    line.addView(b, new LinearLayout.LayoutParams(dp(20), dp(20)));
                }
                else if (off)
                {
                    line.addView(tv("未启用", 11, C_WARN, false));
                }
                body.addView(line);
            }
        }

        // incompatible mods: an enabled one gets the yellow triangle "!"
        if (!mod.incompatible.isEmpty())
        {
            body.addView(sectionTitle("不兼容"));
            for (String d : mod.incompatible)
            {
                Mod other = byId(d);
                boolean on = order.contains(d);
                LinearLayout line = row();
                line.setPadding(0, dp(2), 0, dp(2));
                line.addView(tv(other == null ? d : other.name + "  ·  " + d, 13, on ? C_WARN : C_MUTED, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (on)
                {
                    TriBadge b = new TriBadge(this);
                    b.setBadge(0xFFD8A93F, "!");
                    line.addView(b, new LinearLayout.LayoutParams(dp(20), dp(20)));
                }
                else
                {
                    line.addView(tv(other == null ? "未安装" : "未启用", 11, C_MUTED, false));
                }
                body.addView(line);
            }
        }

        // description (the game's own dialog shows the About description as plain text)
        body.addView(sectionTitle("简介"));
        if (mod.desc.length() > 0)
        {
            TextView d = tv(mod.desc, 13, C_TEXT, false);
            d.setLineSpacing(dp(2), 1f);
            body.addView(d);
        }
        else
        {
            body.addView(tv("（没有简介）", 12, C_MUTED, false));
        }

        // load order fields + folder, like the game's mod info window
        body.addView(sectionTitle("信息"));
        addInfo(body, "需后加载", mod.after.isEmpty() ? "—" : join(mod.after));
        addInfo(body, "需先加载", mod.before.isEmpty() ? "—" : join(mod.before));
        if (!mod.forceAfter.isEmpty())
        {
            addInfo(body, "强制后加载", join(mod.forceAfter));
        }
        if (!mod.forceBefore.isEmpty())
        {
            addInfo(body, "强制先加载", join(mod.forceBefore));
        }
        addInfo(body, "目录", mod.dir == null ? "—" : mod.dir.getAbsolutePath());

        // actions: copy id / About.xml / folder
        LinearLayout br = row();
        br.setPadding(0, dp(12), 0, 0);
        br.addView(btnBox("复制 ID", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                copy(mod.id);
            }
        }), weightBtn());
        br.addView(btnBox("About.xml", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showAbout(mod);
            }
        }), weightBtn());
        br.addView(btnBox("目录", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (mod.dir != null)
                {
                    copy(mod.dir.getAbsolutePath());
                }
            }
        }), weightBtn());
        body.addView(br);

        new AlertDialog.Builder(this).setTitle("模组详情").setView(sv).setPositiveButton("关闭", null).show();
    }

    private LinearLayout.LayoutParams weightBtn()
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(38), 1f);
        p.setMargins(dp(2), 0, dp(2), 0);
        return p;
    }

    private void addTag(LinearLayout row, TextView t)
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.rightMargin = dp(5);
        p.topMargin = dp(3);
        row.addView(t, p);
    }

    private TextView sectionTitle(String text)
    {
        TextView t = tv(text, 13, C_GOLD, true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(10);
        t.setLayoutParams(p);
        return t;
    }

    private void addInfo(LinearLayout body, String k, String v)
    {
        LinearLayout line = row();
        line.setPadding(0, dp(2), 0, dp(2));
        line.addView(tv(k, 12, C_MUTED, false), new LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT));
        line.addView(tv(v, 12, C_TEXT, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(line);
    }

    private String oneLine(String s)
    {
        if (s == null)
        {
            return "";
        }
        StringBuilder b = new StringBuilder();
        boolean space = false;
        for (int i = 0; i < s.length(); i++)
        {
            char ch = s.charAt(i);
            if (ch == '\n' || ch == '\r' || ch == '\t' || ch == ' ')
            {
                space = b.length() > 0;
            }
            else
            {
                if (space)
                {
                    b.append(' ');
                    space = false;
                }
                b.append(ch);
            }
        }
        return b.toString();
    }

    private TextView versionTag(Mod mod)
    {
        if (isOfficial(mod.id))
        {
            return pillText("官方内容", C_CARD2, C_GREEN, C_LINE2, 12);
        }
        String sup = mod.supported == null ? "" : mod.supported;
        if (sup.trim().length() == 0)
        {
            return pillText("版本未标注", C_CARD2, C_WARN, C_LINE2, 12);
        }
        boolean v17 = sup.contains("1.7");
        boolean v16 = sup.contains("1.6");
        return pillText(supportedNumbers(sup), C_CARD2, v17 ? C_GREEN : (v16 ? C_WARN : C_BAD), C_LINE2, 12);
    }

    // "1.2 / 1.3 / ..."：去掉 About.xml 里的 <li> / </li> 标签
    private static String supportedNumbers(String sup)
    {
        if (sup == null)
        {
            return "";
        }
        String s = sup.replace("<li>", " ").replace("</li>", " ");
        StringBuilder b = new StringBuilder();
        for (String part : s.split("\\s+"))
        {
            if (part.length() == 0)
            {
                continue;
            }
            if (b.length() > 0)
            {
                b.append(" / ");
            }
            b.append(part);
        }
        return b.toString();
    }

    private void showAbout(Mod mod)
    {
        File about = mod.dir == null ? null : new File(mod.dir, "About/About.xml");
        if (about == null || !about.isFile())
        {
            if (mod.dir != null)
            {
                about = new File(mod.dir, "About/about.xml");
            }
        }
        String text = about != null && about.isFile() ? read(about) : "（没有找到 About.xml）";
        TextView t = tv(text, 11, C_TEXT, false);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        new AlertDialog.Builder(this).setTitle("About.xml").setView(sv).setPositiveButton("关闭", null).show();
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

    private AlertDialog sortMenu;
    private final boolean[] aiBusyTab = new boolean[4];

    private void setAiTabBusyUi(int g, boolean busy)
    {
        try
        {
            if (aiPages != null && g >= 0 && g < aiPages.length && aiPages[g] != null)
            {
                aiPages[g].setAlpha(busy ? 0.42f : 1f);
            }
        }
        catch (Throwable ignored)
        {
        }
    }
    private AlertDialog rcDlg;
    private AlertDialog snapChoiceDlg;
    private boolean aiRecBack;
    private boolean snapListBack;
    private AlertDialog importDlg;
    private static final int REQ_RULES_JSON = 7911;
    private org.json.JSONObject communityCache;
    private long communityCacheTime;

    private org.json.JSONObject communityRulesCached()
    {
        try
        {
            File f = new File(game, "communityRules.json");
            if (!f.isFile())
            {
                return null;
            }
            if (communityCache != null && communityCacheTime == f.lastModified())
            {
                return communityCache.optJSONObject("rules");
            }
            org.json.JSONObject j = new org.json.JSONObject(read(f));
            communityCache = j;
            communityCacheTime = f.lastModified();
            return j.optJSONObject("rules");
        }
        catch (Throwable e)
        {
            return null;
        }
    }
    private AlertDialog snapListDlg;

    // 智能排序入口：先弹窗选（规则中心 / 智能排序 / AI 排序）
    private void smartSort()
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(4));
        box.addView(btnPrimary("规则中心", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (sortMenu != null)
                {
                    sortMenu.dismiss();
                }
                rulesCenter();
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        LinearLayout.LayoutParams pDef = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        pDef.topMargin = dp(8);
        box.addView(btnBox("默认排序（原版式自动排序）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (sortMenu != null)
                {
                    sortMenu.dismiss();
                }
                doDefaultSort();
            }
        }), pDef);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p2.topMargin = dp(8);
        box.addView(btnBox("智能排序", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (sortMenu != null)
                {
                    sortMenu.dismiss();
                }
                doSmartSort();
            }
        }), p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p3.topMargin = dp(8);
        box.addView(btnBox("AI 排序", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (sortMenu != null)
                {
                    sortMenu.dismiss();
                }
                aiSortRequest();
            }
        }), p3);
        LinearLayout.LayoutParams p4 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p4.topMargin = dp(8);
        box.addView(btnBox("AI 记录…", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (sortMenu != null)
                {
                    sortMenu.dismiss();
                }
                aiRecordsDialog(true);
            }
        }), p4);
        sortMenu = new AlertDialog.Builder(this).setTitle("排序").setView(box).setNegativeButton("取消", null).show();
    }

    private List<String[]> customRules()
    {
        List<String[]> out = new ArrayList<String[]>();
        try
        {
            String s = getSharedPreferences("launcher", MODE_PRIVATE).getString("customSortRules", "");
            if (s != null && s.length() > 0)
            {
                for (String line : s.split("\n"))
                {
                    String[] parts = line.split("\t");
                    if (parts.length == 3)
                    {
                        out.add(new String[] { parts[0], parts[1], parts[2], "" });
                    }
                    else if (parts.length >= 4)
                    {
                        out.add(new String[] { parts[0], parts[1], parts[2], parts[3] });
                    }
                }
            }
        }
        catch (Exception ignored)
        {
        }
        return out;
    }

    private void saveCustomRules(List<String[]> rules)
    {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < rules.size(); i++)
        {
            if (i > 0)
            {
                b.append('\n');
            }
            String[] r = rules.get(i);
            b.append(r[0]).append('\t').append(r[1]).append('\t').append(r[2]).append('\t').append(r.length > 3 ? r[3] : "");
        }
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("customSortRules", b.toString()).apply();
    }

    private void aiRecordsDialog(boolean fromSort)
    {
        aiRecBack = fromSort;
        final java.io.File dir = new java.io.File(game, "ai-records");
        java.io.File[] fs = dir.listFiles();
        final List<java.io.File> list = new ArrayList<java.io.File>();
        if (fs != null)
        {
            for (java.io.File f : fs)
            {
                if (f.isFile() && f.getName().endsWith(".txt"))
                {
                    list.add(f);
                }
            }
        }
        if (list.isEmpty())
        {
            toast("还没有 AI 记录");
            return;
        }
        java.util.Collections.sort(list, new java.util.Comparator<java.io.File>()
        {
            @Override
            public int compare(java.io.File a, java.io.File b)
            {
                return b.getName().compareTo(a.getName());
            }
        });
        String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++)
        {
            names[i] = list.get(i).getName().replace(".txt", "");
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(4));
        ScrollView sv = new ScrollView(this);
        LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listBox, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < list.size(); i++)
        {
            final java.io.File rf = list.get(i);
            String nm = rf.getName().replace(".txt", "");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            lp.topMargin = dp(6);
            listBox.addView(btnBox(nm, new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    showAiRecord(rf);
                }
            }), lp);
        }
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(dp(360), dp(40) + list.size() * dp(52))));
        new AlertDialog.Builder(this)
            .setTitle("AI 记录（" + list.size() + " 条）")
            .setView(box)
            .setNegativeButton("关闭", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (aiRecBack)
                    {
                        smartSort();
                    }
                }
            })
            .show();
    }

    private void showAiRecord(final java.io.File f)
    {
        final String content = read(f);
        final boolean isSort = f.getName().contains("sort");
        String body = content.length() > 3000 ? content.substring(0, 3000) + "…" : content;
        new AlertDialog.Builder(this)
            .setTitle(f.getName().replace(".txt", ""))
            .setMessage(body)
            .setPositiveButton("关闭", null)
            .setNeutralButton("删除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    boolean ok = f.delete();
                    toast(ok ? "已删除" : "删除失败");
                    aiRecordsDialog(aiRecBack);
                }
            })
            .setNegativeButton(isSort ? "应用排序" : "复制", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (isSort)
                    {
                        try
                        {
                            aiApplySort(content);
                        }
                        catch (Throwable e)
                        {
                            toast("应用失败：" + e.getMessage());
                        }
                    }
                    else
                    {
                        copy(content);
                    }
                }
            })
            .show();
    }

    private void rulesCenter()
    {
        final List<String[]> rules = customRules();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(4));
        final String[][] builtin = {
            { "ruleKeepHead", "放在 Core 前面的模组保持在最前" },
            { "ruleOfficial", "官方顺序：Core → Royalty → Ideology → Biotech → Anomaly → Odyssey" },
            { "ruleHarmony", "Harmony 按自身声明排（loadBefore Core 时放在官方前，Harmony 3.x 就是）" },
            { "ruleDeps", "依赖的模组排在前面" },
            { "ruleLoad", "loadAfter / loadBefore（含 force 版本）" },
            { "ruleCommunity", "社区规则（game/communityRules.json）" }
        };
        for (String[] br : builtin)
        {
            final String rk = br[0];
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(br[1]);
            cb.setTextSize(12);
            cb.setTextColor(C_TEXT);
            cb.setChecked(getSharedPreferences("launcher", MODE_PRIVATE).getBoolean(rk, true));
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener()
            {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean v)
                {
                    getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean(rk, v).apply();
                }
            });
            box.addView(cb);
        }
        TextView impRules = btnBox("导入社区规则文件（communityRules.json）…", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (rcDlg != null)
                {
                    rcDlg.dismiss();
                }
                pickRulesJson();
            }
        });
        LinearLayout.LayoutParams impLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        impLp.topMargin = dp(6);
        box.addView(impRules, impLp);
        box.addView(tv("自定义规则（智能排序时生效）：", 12, C_GOLD, true));
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (rules.isEmpty())
        {
            list.addView(tv("（还没有自定义规则）", 11, C_MUTED, false));
        }
        for (int i = 0; i < rules.size(); i++)
        {
            final int idx = i;
            final String[] r = rules.get(i);
            LinearLayout rr = row();
            String rn = r.length > 3 ? r[3] : "";
            String label = (rn.length() > 0 ? rn + "：" : "") + (r[0].equals("before") ? "在前：" : "在后：") + r[1] + "  " + (r[0].equals("before") ? "→" : "←") + "  " + r[2];
            TextView lt = tv(label, 12, C_TEXT, false);
            lt.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    renameCustomRule(idx);
                }
            });
            rr.addView(lt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = tv("✕", 14, C_BAD, true);
            del.setPadding(dp(8), dp(4), dp(8), dp(4));
            del.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    List<String[]> rs = customRules();
                    if (idx < rs.size())
                    {
                        rs.remove(idx);
                        saveCustomRules(rs);
                    }
                    if (rcDlg != null)
                    {
                        rcDlg.dismiss();
                    }
                    rulesCenter();
                }
            });
            rr.addView(del);
            list.addView(rr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(dp(200), dp(30) + rules.size() * dp(34))));
        if (rcDlg != null && rcDlg.isShowing())
        {
            rcDlg.dismiss();
        }
        rcDlg = new AlertDialog.Builder(this)
            .setTitle("规则中心")
            .setView(box)
            .setNegativeButton("恢复默认", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    resetSortRules();
                    if (rcDlg != null)
                    {
                        rcDlg.dismiss();
                    }
                    rulesCenter();
                }
            })
            .setNeutralButton("添加规则", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    addCustomRuleDialog();
                }
            })
            .setPositiveButton("关闭", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    smartSort();
                }
            })
            .show();
    }

    // 恢复默认：清掉自定义规则（以及以后的规则开关；当前内置规则全部默认生效）
    private void resetSortRules()
    {
        getSharedPreferences("launcher", MODE_PRIVATE).edit()
            .remove("customSortRules")
            .remove("ruleKeepHead")
            .remove("ruleOfficial")
            .remove("ruleHarmony")
            .remove("ruleDeps")
            .remove("ruleLoad")
            .remove("ruleCommunity")
            .apply();
        toast("规则已恢复默认");
    }

    private void renameCustomRule(final int idx)
    {
        final List<String[]> rs = customRules();
        if (idx < 0 || idx >= rs.size())
        {
            return;
        }
        String[] r = rs.get(idx);
        final EditText e = new EditText(this);
        e.setTextSize(13);
        e.setTextColor(C_TEXT);
        e.setHint("给这条规则起个名字（可空）");
        e.setText(r.length > 3 ? r[3] : "");
        new AlertDialog.Builder(this)
            .setTitle("重命名规则")
            .setView(e)
            .setNegativeButton("取消", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    rulesCenter();
                }
            })
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    List<String[]> rs2 = customRules();
                    if (idx < rs2.size())
                    {
                        String[] r2 = rs2.get(idx);
                        rs2.set(idx, new String[] { r2[0], r2[1], r2[2], e.getText().toString().trim() });
                        saveCustomRules(rs2);
                    }
                    if (rcDlg != null)
                    {
                        rcDlg.dismiss();
                    }
                    rulesCenter();
                }
            })
            .show();
    }

    private void addCustomRuleDialog()
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(4));
        box.addView(tv("填模组的 packageId（如 brrainz.harmony）", 11, C_MUTED, false));
        final EditText ea = new EditText(this);
        ea.setHint("模组 A 的 packageId");
        ea.setTextSize(13);
        ea.setTextColor(C_TEXT);
        box.addView(ea);
        final EditText eb = new EditText(this);
        eb.setHint("模组 B 的 packageId");
        eb.setTextSize(13);
        eb.setTextColor(C_TEXT);
        box.addView(eb);
        final EditText en = new EditText(this);
        en.setHint("名称（可选，比如：兼容补丁要放这）");
        en.setTextSize(13);
        en.setTextColor(C_TEXT);
        box.addView(en);
        final android.widget.RadioGroup rg = new android.widget.RadioGroup(this);
        android.widget.RadioButton r1 = new android.widget.RadioButton(this);
        r1.setText("A 必须在 B 前面");
        r1.setId(1);
        r1.setChecked(true);
        android.widget.RadioButton r2 = new android.widget.RadioButton(this);
        r2.setText("A 必须在 B 后面");
        r2.setId(2);
        rg.addView(r1);
        rg.addView(r2);
        box.addView(rg);
        new AlertDialog.Builder(this)
            .setTitle("添加自定义规则")
            .setView(box)
            .setNegativeButton("取消", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    rulesCenter();
                }
            })
            .setPositiveButton("添加", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    String a1 = ea.getText().toString().trim();
                    String b1 = eb.getText().toString().trim();
                    if (a1.length() == 0 || b1.length() == 0 || a1.equals(b1))
                    {
                        toast("A / B 不能为空且不能相同");
                        return;
                    }
                    List<String[]> rs = customRules();
                    rs.add(new String[] { rg.getCheckedRadioButtonId() == 2 ? "after" : "before", a1, b1, en.getText().toString().trim() });
                    saveCustomRules(rs);
                    if (rcDlg != null)
                    {
                        rcDlg.dismiss();
                    }
                    rulesCenter();
                }
            })
            .show();
    }

    private static boolean sameId(String a, String b)
    {
        return a != null && b != null && a.equalsIgnoreCase(b);
    }

    private static int indexOfId(List<String> list, String id)
    {
        for (int i = 0; i < list.size(); i++)
        {
            if (sameId(list.get(i), id))
            {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsId(List<String> list, String id)
    {
        return indexOfId(list, id) >= 0;
    }

    private static boolean isOfficialId(String id)
    {
        return id != null && (id.equalsIgnoreCase(OFFICIAL) || id.toLowerCase(Locale.US).startsWith("ludeon.rimworld."));
    }

    // 像原版“自动排序”那样：声明 loadBefore Core 的（Harmony、部分优化模组）→ Core → DLC → Harmony(若声明在 Core 后) → 其余模组；
    // 其余只按 modDependencies / loadAfter / loadBefore（含 force）稳定调整（大小写不敏感匹配）。
    private void doDefaultSort()
    {
        List<String> cur = new ArrayList<String>(order);
        boolean hasCore = containsId(cur, OFFICIAL);
        boolean hasHarmony = containsId(cur, HARMONY);
        List<String> dlcOn = new ArrayList<String>();
        for (String dlc : DLCS)
        {
            if (containsId(cur, dlc))
            {
                dlcOn.add(dlc);
            }
        }
        Mod hm = byId(HARMONY);
        boolean harmonyFirst = hasHarmony && hm != null && (containsId(hm.before, OFFICIAL) || containsId(hm.forceBefore, OFFICIAL));
        // 在 Core 前面的模组：Harmony（若声明），以及所有声明 loadBefore Core 的模组
        List<String> preCore = new ArrayList<String>();
        List<String> rest = new ArrayList<String>();
        for (int i = 0; i < cur.size(); i++)
        {
            String id = cur.get(i);
            if (isOfficialId(id) || sameId(id, HARMONY))
            {
                continue;
            }
            Mod m = byId(id);
            boolean beforeCore = m != null && (containsId(m.before, OFFICIAL) || containsId(m.forceBefore, OFFICIAL));
            if (beforeCore)
            {
                preCore.add(id);
            }
            else
            {
                rest.add(id);
            }
        }
        // 其余模组按依赖 / loadAfter / loadBefore 稳定调整（大小写不敏感）
        int guard = 0;
        boolean changed = true;
        while (changed && guard++ < 400)
        {
            changed = false;
            for (int i = 0; i < rest.size(); i++)
            {
                Mod mod = byId(rest.get(i));
                if (mod == null)
                {
                    continue;
                }
                List<String> needAfter = new ArrayList<String>();
                needAfter.addAll(mod.deps);
                needAfter.addAll(mod.after);
                needAfter.addAll(mod.forceAfter);
                for (String need : needAfter)
                {
                    int j = indexOfId(rest, need);
                    if (j > i)
                    {
                        rest.remove(j);
                        rest.add(i, need);
                        changed = true;
                        break;
                    }
                }
                if (changed)
                {
                    break;
                }
                List<String> needBefore = new ArrayList<String>();
                needBefore.addAll(mod.before);
                needBefore.addAll(mod.forceBefore);
                for (String first : needBefore)
                {
                    int j = indexOfId(rest, first);
                    if (j >= 0 && j < i)
                    {
                        rest.remove(i);
                        rest.add(Math.max(0, j), mod.id);
                        changed = true;
                        break;
                    }
                }
                if (changed)
                {
                    break;
                }
            }
        }
        List<String> next = new ArrayList<String>();
        if (harmonyFirst)
        {
            next.add(HARMONY);
        }
        next.addAll(preCore);
        if (hasCore)
        {
            next.add(OFFICIAL);
        }
        next.addAll(dlcOn);
        if (!harmonyFirst && hasHarmony)
        {
            next.add(HARMONY);
        }
        next.addAll(rest);
        order.clear();
        order.addAll(next);
        dirty = true;
        precheck();
        refreshLists();
        refreshHome();
        toast("默认排序完成：在 Core 前的模组 → Core → DLC → Harmony → 其余按依赖 / loadAfter / loadBefore");
    }

    private void doSmartSort()
    {
        android.content.SharedPreferences sr = getSharedPreferences("launcher", MODE_PRIVATE);
        boolean rHead = sr.getBoolean("ruleKeepHead", true);
        boolean rOfficial = sr.getBoolean("ruleOfficial", true);
        boolean rHarmony = sr.getBoolean("ruleHarmony", true);
        boolean rDeps = sr.getBoolean("ruleDeps", true);
        boolean rLoad = sr.getBoolean("ruleLoad", true);
        List<String> next = new ArrayList<String>(order);
        // Mods the player put in front of Core stay there, then official content in the game's order and Harmony.
        boolean hasCore = next.contains(OFFICIAL);
        boolean hasHarmony = next.contains(HARMONY);
        List<String> dlcOn = new ArrayList<String>();
        for (String dlc0 : DLCS)
        {
            if (next.contains(dlc0))
            {
                dlcOn.add(dlc0);
            }
        }
        List<String> head = new ArrayList<String>();
        int coreAt = next.indexOf(OFFICIAL);
        if (coreAt > 0 && rHead)
        {
            for (int i = 0; i < coreAt; i++)
            {
                String hid = next.get(i);
                if (!hid.equals(OFFICIAL) && !hid.equals(HARMONY) && !isOfficial(hid))
                {
                    head.add(hid);
                }
            }
        }
        next.removeAll(head);
        next.removeAll(dlcOn);
        next.remove(OFFICIAL);
        next.remove(HARMONY);
        int at = 0;
        for (String h : head)
        {
            next.add(at++, h);
        }
        Mod hm2 = byId(HARMONY);
        boolean harmonyBefore = hasHarmony && hm2 != null && (containsId(hm2.before, OFFICIAL) || containsId(hm2.forceBefore, OFFICIAL));
        if (rHarmony && hasHarmony && harmonyBefore)
        {
            next.add(at++, HARMONY);
        }
        if (hasCore)
        {
            next.add(at++, OFFICIAL);
        }
        if (rOfficial)
        {
            for (int di = 0; di < dlcOn.size(); di++)
            {
                next.add(at++, dlcOn.get(di));
            }
        }
        if (rHarmony && hasHarmony && !harmonyBefore)
        {
            next.add(at++, HARMONY);
        }
        // Then the rules the mods declare: dependencies, loadAfter / loadBefore and their force variants.
        for (int pass = 0; pass < 8; pass++)
        {
            boolean changed = false;
            for (int i = 0; i < next.size(); i++)
            {
                Mod mod = byId(next.get(i));
                if (mod == null)
                {
                    continue;
                }
                List<String> after = new ArrayList<String>();
                if (rDeps)
                {
                    after.addAll(mod.deps);
                }
                if (rLoad)
                {
                    after.addAll(mod.after);
                    after.addAll(mod.forceAfter);
                }
                for (String need : after)
                {
                    int j = indexOfId(next, need);
                    if (j > i)
                    {
                        if (isOfficialId(need) || sameId(need, HARMONY))
                        {
                            String mid = next.remove(i);
                            int j2 = indexOfId(next, need);
                            next.add(Math.min(next.size(), j2 + 1), mid);
                        }
                        else
                        {
                            String canon = next.remove(j);
                            next.add(i, canon);
                        }
                        changed = true;
                    }
                }
                List<String> before = new ArrayList<String>();
                if (rLoad)
                {
                    before.addAll(mod.before);
                    before.addAll(mod.forceBefore);
                }
                for (String first : before)
                {
                    int j = indexOfId(next, first);
                    if (j >= 0 && j < i)
                    {
                        if (isOfficialId(first) || sameId(first, HARMONY))
                        {
                            String mid = next.remove(i);
                            int j2 = indexOfId(next, first);
                            next.add(Math.max(0, j2), mid);
                        }
                        else
                        {
                            String canon = next.remove(j);
                            next.add(i, canon);
                        }
                        changed = true;
                    }
                }
            }
            if (!changed)
            {
                break;
            }
        }
        List<String[]> crs = customRules();
        for (int ci = 0; ci < crs.size(); ci++)
        {
            String[] r = crs.get(ci);
            if (r == null || r.length < 3)
            {
                continue;
            }
            int ia = next.indexOf(r[1]);
            int ib = next.indexOf(r[2]);
            if (ia < 0 || ib < 0 || ia == ib)
            {
                continue;
            }
            if ("before".equals(r[0]) && ia > ib)
            {
                next.remove(ia);
                int ib2 = next.indexOf(r[2]);
                next.add(Math.max(0, ib2), r[1]);
            }
            else if ("after".equals(r[0]) && ia < ib)
            {
                next.remove(ia);
                int ib2 = next.indexOf(r[2]);
                next.add(Math.min(next.size(), ib2 + 1), r[1]);
            }
        }
        if (sr.getBoolean("ruleCommunity", true) && new File(game, "communityRules.json").isFile())
        {
            try
            {
                org.json.JSONObject crj = new org.json.JSONObject(read(new File(game, "communityRules.json")));
                org.json.JSONObject rules = crj.optJSONObject("rules");
                if (rules != null)
                {
                    List<String> tops = new ArrayList<String>();
                    List<String> bottoms = new ArrayList<String>();
                    java.util.Iterator<String> it = rules.keys();
                    while (it.hasNext())
                    {
                        String rid = it.next();
                        org.json.JSONObject rr = rules.optJSONObject(rid);
                        if (rr == null)
                        {
                            continue;
                        }
                        if (rr.has("loadTop"))
                        {
                            tops.add(rid);
                        }
                        if (rr.has("loadBottom"))
                        {
                            bottoms.add(rid);
                        }
                    }
                    for (int k = 0; k < tops.size(); k++)
                    {
                        int idx = idxCi(next, tops.get(k));
                        if (idx > 0)
                        {
                            String id = next.remove(idx);
                            next.add(0, id);
                        }
                    }
                    for (int k = 0; k < bottoms.size(); k++)
                    {
                        int idx = idxCi(next, bottoms.get(k));
                        if (idx >= 0 && idx != next.size() - 1)
                        {
                            String id = next.remove(idx);
                            next.add(id);
                        }
                    }
                    for (int pass = 0; pass < 4; pass++)
                    {
                        boolean changed = false;
                        java.util.Iterator<String> it2 = rules.keys();
                        while (it2.hasNext())
                        {
                            String rid = it2.next();
                            org.json.JSONObject rr = rules.optJSONObject(rid);
                            if (rr == null)
                            {
                                continue;
                            }
                            int mi = idxCi(next, rid);
                            if (mi < 0)
                            {
                                continue;
                            }
                            org.json.JSONObject la = rr.optJSONObject("loadAfter");
                            if (la != null)
                            {
                                java.util.Iterator<String> tg = la.keys();
                                while (tg.hasNext())
                                {
                                    String tid = tg.next();
                                    int ti = idxCi(next, tid);
                                    int mi2 = idxCi(next, rid);
                                    if (ti >= 0 && mi2 >= 0 && ti > mi2)
                                    {
                                        String id = next.remove(mi2);
                                        int ti2 = idxCi(next, tid);
                                        next.add(Math.min(next.size(), ti2 + 1), id);
                                        changed = true;
                                    }
                                }
                            }
                            org.json.JSONObject lb = rr.optJSONObject("loadBefore");
                            if (lb != null)
                            {
                                java.util.Iterator<String> tg = lb.keys();
                                while (tg.hasNext())
                                {
                                    String tid = tg.next();
                                    int ti = idxCi(next, tid);
                                    int mi2 = idxCi(next, rid);
                                    if (ti >= 0 && mi2 >= 0 && ti < mi2)
                                    {
                                        String id = next.remove(mi2);
                                        next.add(ti, id);
                                        changed = true;
                                    }
                                }
                            }
                        }
                        if (!changed)
                        {
                            break;
                        }
                    }
                }
            }
            catch (Exception e)
            {
                android.util.Log.w("port17", "community rules: " + e.getMessage());
            }
        }
        order.clear();
        order.addAll(next);
        dirty = true;
        precheck();
        refreshLists();
        toast("已排序：依赖/加载规则优先");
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

    // ---- snapshots: named mod-order presets (they are the game's ModsConfig.xml load orders) ----

    // 快照：拆成「保存」与「读取」两个入口
    // 快照：泰南风大按钮弹窗（保存 / 读取 / 读取游戏内排序）
    private void snapshotChoice()
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(4));
        LinearLayout.LayoutParams big = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        box.addView(btnPrimary("保存快照（存下当前排序）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (snapChoiceDlg != null)
                {
                    snapChoiceDlg.dismiss();
                }
                saveSnapshot();
            }
        }), big);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p2.topMargin = dp(8);
        box.addView(btnPrimary("读取快照…（写入游戏 / 载入草稿）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (snapChoiceDlg != null)
                {
                    snapChoiceDlg.dismiss();
                }
                snapListBack = true;
                listSnapshots();
            }
        }), p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p3.topMargin = dp(8);
        box.addView(btnPrimary("读取游戏内排序（ModsConfig → 草稿）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (snapChoiceDlg != null)
                {
                    snapChoiceDlg.dismiss();
                }
                loadAsync();
            }
        }), p3);
        snapChoiceDlg = new AlertDialog.Builder(this).setTitle("快照").setView(box).setNegativeButton("取消", null).show();
    }

    private void saveSnapshot()
    {
        if (snapshots == null)
        {
            return;
        }
        final String def = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(def);
        input.setTextSize(15);
        input.setTextColor(C_TEXT);
        LinearLayout box2 = new LinearLayout(this);
        box2.setOrientation(LinearLayout.VERTICAL);
        box2.setPadding(dp(16), dp(8), dp(16), dp(4));
        box2.addView(tv("快照名称（可改）", 12, C_MUTED, false));
        box2.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
            .setTitle("保存快照")
            .setView(box2)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    final String name = snapshotName(input.getText().toString(), def);
                    final File file = new File(snapshots, name + ".xml");
                    if (file.exists())
                    {
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("同名快照已存在")
                            .setMessage("替换「" + name + "」？")
                            .setNegativeButton("取消", null)
                            .setPositiveButton("替换", new DialogInterface.OnClickListener()
                            {
                                @Override
                                public void onClick(DialogInterface d2, int w2)
                                {
                                    writeSnapshot(file, name);
                                }
                            })
                            .show();
                    }
                    else
                    {
                        writeSnapshot(file, name);
                    }
                }
            })
            .show();
    }

    private void writeSnapshot(File file, String name)
    {
        if (write(file, withActiveMods(configText, order)))
        {
            toast("已保存快照「" + name + "」");
        }
        else
        {
            toast("保存快照失败");
        }
    }

    private String snapshotName(String raw, String fallback)
    {
        String s = raw == null ? "" : raw.trim();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++)
        {
            char ch = s.charAt(i);
            if (ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?' || ch == '"' || ch == '<' || ch == '>'
                || ch == '|' || ch < ' ')
            {
                continue;
            }
            b.append(ch);
        }
        String out = b.toString().trim();
        if (out.length() > 48)
        {
            out = out.substring(0, 48);
        }
        if (out.length() == 0)
        {
            out = fallback == null ? "快照" : fallback;
        }
        return out;
    }

    private String snapshotBase(File f)
    {
        String base = f.getName();
        if (base.endsWith(".xml"))
        {
            base = base.substring(0, base.length() - 4);
        }
        // Old automatic names (ModsConfig-20261226-142000) are shown as a readable date.
        if (base.startsWith("ModsConfig-") && base.length() == 26)
        {
            try
            {
                Date d = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).parse(base.substring(11));
                return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(d);
            }
            catch (Exception ignored)
            {
            }
        }
        return base;
    }

    private List<File> snapshotFiles()
    {
        List<File> list = new ArrayList<File>();
        File[] files = snapshots == null ? null : snapshots.listFiles();
        if (files != null)
        {
            for (File f : files)
            {
                if (f.isFile() && f.getName().endsWith(".xml"))
                {
                    list.add(f);
                }
            }
        }
        Collections.sort(list, new Comparator<File>()
        {
            @Override
            public int compare(File a, File b)
            {
                return a.lastModified() == b.lastModified() ? b.getName().compareTo(a.getName())
                    : (a.lastModified() < b.lastModified() ? 1 : -1);
            }
        });
        return list;
    }

    private String snapshotLabel(File f)
    {
        int count = -1;
        try
        {
            count = parseActive(read(f)).size();
        }
        catch (Exception ignored)
        {
        }
        String meta = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(f.lastModified()));
        if (count >= 0)
        {
            meta = meta + " · " + count + " 个模组";
        }
        return snapshotBase(f) + "\n" + meta;
    }

    private void listSnapshots()
    {
        final List<File> list = snapshotFiles();
        if (list.isEmpty())
        {
            toast("还没有快照");
            return;
        }
        ScrollView sv = new ScrollView(this);
        LinearLayout box2 = new LinearLayout(this);
        box2.setOrientation(LinearLayout.VERTICAL);
        box2.setPadding(dp(14), dp(10), dp(14), dp(4));
        sv.addView(box2, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (final File f : list)
        {
            LinearLayout r = row();
            r.setBackground(frame(C_CARD2, C_LINE, 4, false));
            r.setPadding(dp(10), dp(8), dp(6), dp(8));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = dp(6);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setPadding(dp(2), 0, dp(6), 0);
            TextView nm = tv(snapshotBase(f), 14, C_TEXT, true);
            nm.setSingleLine(true);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            left.addView(nm);
            int count = -1;
            try
            {
                count = parseActive(read(f)).size();
            }
            catch (Exception ignored)
            {
            }
            left.addView(tv(count >= 0 ? count + " 个模组" : "", 11, C_MUTED, false));
            left.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    snapshotMenu(f);
                }
            });
            r.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.END);
            TextView dt = tv(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(f.lastModified())), 11, C_MUTED, false);
            dt.setGravity(Gravity.END);
            right.addView(dt);
            String ver = snapshotVersion(f);
            if (ver.length() > 0)
            {
                TextView vr = tv(ver, 11, C_MUTED, false);
                vr.setGravity(Gravity.END);
                right.addView(vr);
            }
            r.addView(right);
            TextView load = btnBox("载入", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    loadSnapshotToDraft(f);
                }
            });
            LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(dp(56), dp(34));
            lb.leftMargin = dp(8);
            r.addView(load, lb);
            TextView del = tv("✕", 16, C_BAD, true);
            del.setGravity(Gravity.CENTER);
            del.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    confirmDeleteSnapshot(f);
                }
            });
            r.addView(del, new LinearLayout.LayoutParams(dp(34), dp(34)));
            box2.addView(r, rp);
        }
        if (snapListDlg != null && snapListDlg.isShowing())
        {
            snapListDlg.dismiss();
        }
        snapListDlg = new AlertDialog.Builder(this)
            .setTitle("快照（模组排序）")
            .setView(sv)
            .setNegativeButton("关闭", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (snapListBack)
                    {
                        snapshotChoice();
                    }
                }
            })
            .show();
    }

    private String snapshotVersion(File f)
    {
        String xml = read(f);
        String v = between(xml, "<version>", "</version>");
        if (v.length() == 0)
        {
            v = between(xml, "<gameVersion>", "</gameVersion>");
        }
        return v;
    }

    private static String between(String s, String a, String b)
    {
        int i = s.indexOf(a);
        if (i < 0)
        {
            return "";
        }
        int j = s.indexOf(b, i + a.length());
        if (j < 0)
        {
            return "";
        }
        return s.substring(i + a.length(), j).trim();
    }

    private void loadSnapshotToDraft(File f)
    {
        List<String> ids = parseActive(read(f));
        order.clear();
        order.addAll(ids);
        dirty = true;
        precheck();
        refreshLists();
        refreshHome();
        switchTab(1);
        toast("已载入草稿（保存应用后才写进游戏）");
    }

    private void confirmDeleteSnapshot(final File f)
    {
        new AlertDialog.Builder(this)
            .setTitle("删除快照")
            .setMessage("删除「" + snapshotBase(f) + "」？")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d2, int w2)
                {
                    boolean ok = f.delete();
                    if (!ok)
                    {
                        try
                        {
                            f.setWritable(true);
                            ok = f.delete();
                        }
                        catch (Throwable ignored)
                        {
                        }
                    }
                    if (ok)
                    {
                        toast("已删除");
                    }
                    else
                    {
                        toast("删除失败：" + f.getAbsolutePath());
                    }
                    // 删完立刻重开列表，马上就能看到结果
                    listSnapshots();
                }
            })
            .show();
    }

    private void snapshotMenu(final File f)
    {
        final String[] opts = { "写入游戏并重新读取（立即生效）", "载入到草稿（先不写游戏）", "重命名", "删除", "取消" };
        new AlertDialog.Builder(this)
            .setTitle(snapshotBase(f))
            .setItems(opts, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface dialog, int which)
                {
                    if (which == 0)
                    {
                        if (write(config, read(f)))
                        {
                            toast("已写入，重新读取中");
                            loadAsync();
                        }
                        else
                        {
                            toast("恢复失败");
                        }
                    }
                    else if (which == 1)
                    {
                        loadSnapshotToDraft(f);
                    }
                    else if (which == 2)
                    {
                        renameSnapshot(f);
                    }
                    else if (which == 3)
                    {
                        confirmDeleteSnapshot(f);
                    }
                }
            })
            .show();
    }

    private void renameSnapshot(final File f)
    {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(snapshotBase(f));
        input.setTextSize(15);
        input.setTextColor(C_TEXT);
        LinearLayout box2 = new LinearLayout(this);
        box2.setOrientation(LinearLayout.VERTICAL);
        box2.setPadding(dp(16), dp(8), dp(16), dp(4));
        box2.addView(tv("新名字", 12, C_MUTED, false));
        box2.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
            .setTitle("重命名快照")
            .setView(box2)
            .setNegativeButton("取消", null)
            .setPositiveButton("改名", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    String name = snapshotName(input.getText().toString(), snapshotBase(f));
                    File nf = new File(snapshots, name + ".xml");
                    if (nf.getName().equals(f.getName()))
                    {
                        return;
                    }
                    if (nf.exists())
                    {
                        toast("已存在同名快照");
                        return;
                    }
                    if (f.renameTo(nf))
                    {
                        toast("已改名为「" + name + "」");
                    }
                    else
                    {
                        toast("改名失败");
                    }
                }
            })
            .show();
    }

    // Write the draft order to the game's ModsConfig.xml without starting the game.
    private void saveOrderToGame()
    {
        if (configText.length() == 0)
        {
            toast("还没有读取 ModsConfig");
            return;
        }
        if (!backupOnce())
        {
            toast("没能备份 ModsConfig.xml，已停下");
            return;
        }
        List<String> ids = new ArrayList<String>(order);
        if (!ids.contains(OFFICIAL))
        {
            ids.add(0, OFFICIAL);
        }
        String text = withActiveMods(configText, ids);
        if (!text.equals(read(config)) && !write(config, text))
        {
            toast("写 ModsConfig.xml 失败");
            return;
        }
        configText = text;
        dirty = false;
        refreshLists();
        refreshHome();
        toast("已写入游戏 ModsConfig.xml");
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
        String[] items = { "保存快照", "恢复快照", "查看日志与崩溃", "恢复上次配置", "重新读取", "排序说明", "按键边框…", "鼠标贴纸…" };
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
                        case 5:
                            new AlertDialog.Builder(LauncherActivity.this)
                                .setMessage("「智能排序」只做三件事：\n\n1. 官方内容在前（Core → 各 DLC），Harmony 紧随；\n2. 按模组自己声明的 loadAfter / loadBefore 调整前后；\n3. 按 modDependencies 把依赖排到使用它的模组之前。\n\n不联网、不用社区规则库；排完请检查一遍再保存。\n\n手动排序：长按 ☰ 拖到目标位置松开；或点一个 #序号 拎起，再点另一个序号放下。")
                                .setPositiveButton("好", null)
                                .show();
                            break;
                        case 6:
                            showBorders();
                            break;
                        default:
                            showCursors();
                            break;
                    }
                }
            })
            .show();
    }

    // ---- virtual-key borders: PNG nine-slice frames for the in-game pad (game/padborders/*.png) ----

    private final Map<String, Bitmap> thumbCache = new HashMap<String, Bitmap>();

    private Bitmap thumbOf(File f)
    {
        String key = f.getAbsolutePath();
        if (thumbCache.containsKey(key))
        {
            return thumbCache.get(key);
        }
        Bitmap bmp = null;
        try
        {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            bmp = BitmapFactory.decodeFile(key, o);
        }
        catch (Throwable problem)
        {
            bmp = null;
        }
        thumbCache.put(key, bmp);
        return bmp;
    }

    // The PNGs imported by this launcher (borders / mouse stickers): previews, tap for the hint, delete, import.
    private void showImageList(final String title, final File dir, final boolean cursor)
    {
        if (!dir.isDirectory())
        {
            dir.mkdirs();
        }
        File[] files = dir.listFiles();
        final List<File> pngs = new ArrayList<File>();
        if (files != null)
        {
            for (File f : files)
            {
                if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".png"))
                {
                    pngs.add(f);
                }
            }
        }
        Collections.sort(pngs, new Comparator<File>()
        {
            @Override
            public int compare(File a, File b)
            {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(6), dp(16), dp(6));
        if (pngs.isEmpty())
        {
            body.addView(tv("还没有导入的图片", 13, C_MUTED, false));
        }
        for (final File f : pngs)
        {
            LinearLayout row = row();
            row.setPadding(dp(2), dp(6), dp(2), dp(6));
            Bitmap bmp = thumbOf(f);
            if (bmp != null)
            {
                android.widget.ImageView iv = new android.widget.ImageView(this);
                iv.setImageBitmap(bmp);
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                iv.setBackground(option(false));
                row.addView(iv, new LinearLayout.LayoutParams(dp(44), dp(44)));
            }
            else
            {
                TextView no = tv("?", 14, C_MUTED, true);
                no.setGravity(Gravity.CENTER);
                no.setBackground(option(false));
                row.addView(no, new LinearLayout.LayoutParams(dp(44), dp(44)));
            }
            View.OnClickListener hint = new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    new AlertDialog.Builder(LauncherActivity.this)
                        .setTitle(f.getName())
                        .setMessage(cursor
                            ? "进游戏后打开：选项 → 按键 → 调整… → 布局 → 鼠标贴纸，勾选「使用自定义鼠标贴纸」并选这个贴纸。\n\n文件：" + f.getAbsolutePath()
                            : "进游戏后打开：选项 → 按键 → 调整… → 布局 → 自定义边框，勾选「使用自定义边框」并选择这个型号。\n\n文件：" + f.getAbsolutePath())
                        .setPositiveButton("好", null)
                        .show();
                }
            };
            TextView name = tv(f.getName(), 14, C_TEXT, false);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            name.setOnClickListener(hint);
            TextView del = tv("删除", 13, C_BAD, true);
            del.setPadding(dp(10), dp(8), dp(10), dp(8));
            del.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    new AlertDialog.Builder(LauncherActivity.this)
                        .setTitle("删除 " + f.getName() + "？")
                        .setPositiveButton("删除", new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface d, int w)
                            {
                                if (f.delete())
                                {
                                    thumbCache.remove(f.getAbsolutePath());
                                    toast("已删除 " + f.getName());
                                    showImageList(title, dir, cursor);
                                }
                                else
                                {
                                    toast("删除失败");
                                }
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                }
            });
            row.addView(del);
            body.addView(row);
        }
        sv.addView(body);
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(sv)
            .setPositiveButton(cursor ? "导入 PNG 贴纸…" : "导入 PNG 边框…", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (cursor)
                    {
                        pickCursor();
                    }
                    else
                    {
                        pickBorder();
                    }
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private File borderDir()
    {
        return new File(game, "padborders");
    }

    private void showBorders()
    {
        showImageList("虚拟按键边框", borderDir(), false);
    }

    private void pickBorder()
    {
        try
        {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_BORDER);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    @Override
    protected void onResume()
    {
        super.onResume();
        if (GameImportActivity.imported)
        {
            GameImportActivity.imported = false;
            recreate();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data)
    {
        super.onActivityResult(request, result, data);
        if (request == REQ_IMPORT_GAME)
        {
            recreate();
            return;
        }
        if (request == REQ_THEME_ZIP)
        {
            if (result == RESULT_OK && data != null && data.getData() != null)
            {
                importThemeZip(data.getData());
            }
            return;
        }
        if (request == REQ_RULES_JSON)
        {
            if (result == RESULT_OK && data != null && data.getData() != null)
            {
                importRulesFromUri(data.getData());
            }
            return;
        }
        if (request == REQ_SAVE_EXPORT_ONE)
        {
            if (result != RESULT_OK || data == null || data.getData() == null || pendingSaveExport == null)
            {
                pendingSaveExport = null;
                return;
            }
            try
            {
                File src = new File(new File(ludeon, "Saves"), pendingSaveExport);
                InputStream in = new FileInputStream(src);
                OutputStream os = getContentResolver().openOutputStream(data.getData(), "w");
                if (os == null)
                {
                    in.close();
                    toast("写入失败");
                    pendingSaveExport = null;
                    return;
                }
                byte[] buf = new byte[16384];
                int r;
                while ((r = in.read(buf)) > 0)
                {
                    os.write(buf, 0, r);
                }
                in.close();
                os.close();
                toast("已导出存档：" + pendingSaveExport);
            }
            catch (Exception e)
            {
                toast("导出失败：" + e.getMessage());
            }
            pendingSaveExport = null;
            return;
        }
        if (request == REQ_MODDATA_EXPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            final Uri mdu = data.getData();
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    int n = 0;
                    try
                    {
                        ZipOutputStream zos = new ZipOutputStream(getContentResolver().openOutputStream(mdu));
                        int[] count = new int[1];
                        for (String d : MODDATA_DIRS)
                        {
                            File dir = new File(ludeon, d);
                            if (dir.isDirectory())
                            {
                                addZipDir(zos, dir, d + "/", count);
                            }
                        }
                        File cfg = new File(ludeon, "Config");
                        File[] cs = cfg.listFiles();
                        if (cs != null)
                        {
                            for (File f : cs)
                            {
                                if (f.isFile() && f.getName().startsWith("Mod_") && f.getName().endsWith(".xml"))
                                {
                                    addZipFile(zos, f, "Config/" + f.getName(), count);
                                }
                                else if (f.isDirectory() && !f.getName().equals("snapshots"))
                                {
                                    addZipDir(zos, f, "Config/" + f.getName() + "/", count);
                                }
                            }
                        }
                        zos.close();
                        n = count[0];
                        final int nf = n;
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                toast("已导出 " + nf + " 个模组数据文件");
                            }
                        });
                    }
                    catch (final Exception e)
                    {
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                toast("导出失败：" + e.getMessage());
                            }
                        });
                    }
                }
            }, "moddata-export").start();
            return;
        }
        if (request == REQ_MODDATA_IMPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            final Uri mdu = data.getData();
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    int ok = 0, skip = 0;
                    try
                    {
                        ZipInputStream zin = new ZipInputStream(getContentResolver().openInputStream(mdu));
                        if (zin == null)
                        {
                            ui.post(new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    toast("打不开文件");
                                }
                            });
                            return;
                        }
                        ZipEntry e;
                        while ((e = zin.getNextEntry()) != null)
                        {
                            if (e.isDirectory())
                            {
                                continue;
                            }
                            String nm = e.getName().replace('\\', '/');
                            if (nm.startsWith("/") || nm.contains(".."))
                            {
                                skip++;
                                continue;
                            }
                            if (!modDataPathAllowed(nm))
                            {
                                skip++;
                                continue;
                            }
                            File out = new File(ludeon, nm);
                            File parent = out.getParentFile();
                            if (parent != null)
                            {
                                parent.mkdirs();
                            }
                            OutputStream os = new FileOutputStream(out);
                            byte[] buf = new byte[16384];
                            int r;
                            while ((r = zin.read(buf)) > 0)
                            {
                                os.write(buf, 0, r);
                            }
                            os.close();
                            ok++;
                        }
                        zin.close();
                    }
                    catch (Exception e)
                    {
                        skip++;
                    }
                    final int okf = ok, skipf = skip;
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            new AlertDialog.Builder(LauncherActivity.this)
                                .setTitle("导入模组数据")
                                .setMessage("写入 " + okf + " 个文件，跳过 " + skipf + " 个。\n\n只写回 CharacterEditor/、Xenotypes/、RimTalk/、Config/Mod_*.xml、Config/<目录>/；进游戏后生效。")
                                .setPositiveButton("好", null)
                                .show();
                        }
                    });
                }
            }, "moddata-import").start();
            return;
        }
        if (request == REQ_MIGRATE_EXPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            final Uri mu = data.getData();
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    try
                    {
                        ZipOutputStream zos = new ZipOutputStream(getContentResolver().openOutputStream(mu));
                        int n = 0;
                        File modsDir = new File(game, "Mods");
                        if (modsDir.isDirectory())
                        {
                            n += zipTreeCount(zos, modsDir, "game/Mods/");
                        }
                        for (String fn : new String[] { "portpad.json", "mobile.txt", "portui.txt" })
                        {
                            File f = new File(game, fn);
                            if (f.isFile())
                            {
                                zos.putNextEntry(new ZipEntry("game/" + fn));
                                InputStream in = new FileInputStream(f);
                                byte[] buf = new byte[16384];
                                int r;
                                while ((r = in.read(buf)) > 0)
                                {
                                    zos.write(buf, 0, r);
                                }
                                in.close();
                                zos.closeEntry();
                                n++;
                            }
                        }
                        for (String dn : new String[] { "padborders", "padcursors" })
                        {
                            File d = new File(game, dn);
                            if (d.isDirectory())
                            {
                                n += zipTreeCount(zos, d, "game/" + dn + "/");
                            }
                        }
                        File homeDir = new File(ext, "home");
                        if (homeDir.isDirectory())
                        {
                            n += zipTreeCount(zos, homeDir, "home/");
                        }
                        zos.close();
                        final int nf = n;
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                if (migStatus != null)
                                {
                                    migStatus.setText("已导出 " + nf + " 个文件");
                                }
                                toast("已导出备份（" + nf + " 个文件）");
                            }
                        });
                    }
                    catch (final Exception e)
                    {
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                toast("导出失败：" + e.getMessage());
                            }
                        });
                    }
                }
            }, "migrate-export").start();
            return;
        }
        if (request == REQ_MIGRATE_IMPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            final Uri mu = data.getData();
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    int ok = 0, skip = 0;
                    try
                    {
                        ZipInputStream zin = new ZipInputStream(getContentResolver().openInputStream(mu));
                        if (zin == null)
                        {
                            ui.post(new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    toast("打不开文件");
                                }
                            });
                            return;
                        }
                        ZipEntry e;
                        while ((e = zin.getNextEntry()) != null)
                        {
                            if (e.isDirectory())
                            {
                                continue;
                            }
                            String nm = e.getName().replace('\\', '/');
                            if (nm.endsWith("/"))
                            {
                                continue;
                            }
                            File target = migrateTarget(nm);
                            if (target == null)
                            {
                                skip++;
                                continue;
                            }
                            File parent = target.getParentFile();
                            if (parent != null)
                            {
                                parent.mkdirs();
                            }
                            OutputStream os = new FileOutputStream(target);
                            byte[] buf = new byte[16384];
                            int r;
                            while ((r = zin.read(buf)) > 0)
                            {
                                os.write(buf, 0, r);
                            }
                            os.close();
                            ok++;
                        }
                        zin.close();
                    }
                    catch (Exception ex)
                    {
                        skip++;
                    }
                    final int okf = ok, skipf = skip;
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            if (migStatus != null)
                            {
                                migStatus.setText("已导入 " + okf + " 个文件（跳过 " + skipf + "）");
                            }
                            new AlertDialog.Builder(LauncherActivity.this)
                                .setTitle("导入备份")
                                .setMessage("写入 " + okf + " 个文件，跳过 " + skipf + " 个（同名覆盖）。\n\n支持：port17 / RimeGua 的 files 备份、RimDroid 的 Mods/Saves/Config、本启动器导出的 zip。")
                                .setPositiveButton("好", null)
                                .show();
                            if (okf > 0)
                            {
                                padLoaded = false;
                                loadAsync();
                            }
                        }
                    });
                }
            }, "migrate-import").start();
            return;
        }
        if (request == REQ_RML_EXPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            try
            {
                OutputStream os = getContentResolver().openOutputStream(data.getData(), "w");
                if (os == null)
                {
                    toast("写入失败");
                    return;
                }
                os.write(buildRml().getBytes(Charset.forName("UTF-8")));
                os.close();
                toast("已导出 " + order.size() + " 个模组（RML）");
            }
            catch (Exception e)
            {
                toast("导出失败：" + e.getMessage());
            }
            return;
        }
        if (request == REQ_RML_IMPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            try
            {
                InputStream in = getContentResolver().openInputStream(data.getData());
                if (in == null)
                {
                    toast("读取失败");
                    return;
                }
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) > 0)
                {
                    bo.write(buf, 0, r);
                }
                in.close();
                String xml = new String(bo.toByteArray(), Charset.forName("UTF-8"));
                List<String> ids = parseRml(xml);
                if (ids.isEmpty())
                {
                    toast("这个文件里没有模组列表");
                    return;
                }
                order.clear();
                order.addAll(ids);
                dirty = true;
                precheck();
                refreshLists();
                refreshHome();
                switchTab(1);
                toast("已导入 " + ids.size() + " 个模组到草稿（保存并打开游戏才生效）");
            }
            catch (Exception e)
            {
                toast("导入失败：" + e.getMessage());
            }
            return;
        }
        if (request == REQ_SAVE_EXPORT)
        {
            if (result != RESULT_OK || data == null || data.getData() == null)
            {
                return;
            }
            final Uri suri = data.getData();
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    int n = 0;
                    try
                    {
                        ZipOutputStream zos = new ZipOutputStream(getContentResolver().openOutputStream(suri));
                        File[] fs = new File(ludeon, "Saves").listFiles();
                        if (fs != null)
                        {
                            for (File f : fs)
                            {
                                if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".rws"))
                                {
                                    zos.putNextEntry(new ZipEntry(f.getName()));
                                    InputStream in = new FileInputStream(f);
                                    byte[] buf = new byte[16384];
                                    int r;
                                    while ((r = in.read(buf)) > 0)
                                    {
                                        zos.write(buf, 0, r);
                                    }
                                    in.close();
                                    zos.closeEntry();
                                    n++;
                                }
                            }
                        }
                        zos.close();
                        final int nf = n;
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                toast("已导出 " + nf + " 个存档");
                            }
                        });
                    }
                    catch (final Exception e)
                    {
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                toast("导出失败：" + e.getMessage());
                            }
                        });
                    }
                }
            }, "save-export").start();
            return;
        }
        if (request == REQ_SAVE_IMPORT)
        {
            if (result != RESULT_OK || data == null)
            {
                return;
            }
            List<Uri> uris = pickedUris(data);
            if (uris.isEmpty())
            {
                return;
            }
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    final StringBuilder report = new StringBuilder();
                    int ok = 0, fail = 0;
                    for (Uri u : uris)
                    {
                        String label = uriName(u);
                        String low = label.toLowerCase(Locale.US);
                        try
                        {
                            String kind = low.endsWith(".zip") ? "zip" : (low.endsWith(".rws") ? "rws" : "");
                            if (kind.length() == 0)
                            {
                                // no usable extension (some pickers return a bare name): sniff the bytes
                                InputStream sn = getContentResolver().openInputStream(u);
                                if (sn != null)
                                {
                                    byte[] head = new byte[4];
                                    int rn = sn.read(head);
                                    sn.close();
                                    if (rn >= 2 && head[0] == 'P' && head[1] == 'K')
                                    {
                                        kind = "zip";
                                    }
                                    else if (rn >= 1)
                                    {
                                        kind = "rws";
                                    }
                                }
                            }
                            if ("zip".equals(kind))
                            {
                                ZipInputStream zin = new ZipInputStream(getContentResolver().openInputStream(u));
                                if (zin == null)
                                {
                                    fail++;
                                    report.append("\n").append(label).append("：打不开");
                                    continue;
                                }
                                ZipEntry e;
                                while ((e = zin.getNextEntry()) != null)
                                {
                                    if (e.isDirectory())
                                    {
                                        continue;
                                    }
                                    String nm = e.getName().replace('\\', '/');
                                    int sl = nm.lastIndexOf('/');
                                    if (sl >= 0)
                                    {
                                        nm = nm.substring(sl + 1);
                                    }
                                    if (nm.length() == 0 || nm.startsWith(".")
                                        || !nm.toLowerCase(Locale.US).endsWith(".rws"))
                                    {
                                        continue;
                                    }
                                    OutputStream os = new FileOutputStream(uniqueSave(nm));
                                    byte[] buf = new byte[16384];
                                    int r;
                                    while ((r = zin.read(buf)) > 0)
                                    {
                                        os.write(buf, 0, r);
                                    }
                                    os.close();
                                    ok++;
                                }
                                zin.close();
                            }
                            else if ("rws".equals(kind))
                            {
                                InputStream in = getContentResolver().openInputStream(u);
                                if (in == null)
                                {
                                    fail++;
                                    report.append("\n").append(label).append("：打不开");
                                    continue;
                                }
                                String saveName = low.endsWith(".rws") ? label : (label + ".rws");
                                OutputStream os = new FileOutputStream(uniqueSave(saveName));
                                byte[] buf = new byte[16384];
                                int r;
                                while ((r = in.read(buf)) > 0)
                                {
                                    os.write(buf, 0, r);
                                }
                                in.close();
                                os.close();
                                ok++;
                            }
                            else
                            {
                                fail++;
                                report.append("\n").append(label).append("：不是 .rws 或 .zip");
                            }
                        }
                        catch (Exception e)
                        {
                            fail++;
                            report.append("\n").append(label).append("：").append(e.getMessage());
                        }
                    }
                    final int okf = ok, failf = fail;
                    final String msgs = report.toString();
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            new AlertDialog.Builder(LauncherActivity.this)
                                .setTitle("导入存档")
                                .setMessage("导入完成：新存档 " + okf + " 个，失败 " + failf + " 个\n\n同名会自动加 (2) 不覆盖。" + msgs)
                                .setPositiveButton("好", null)
                                .show();
                            refreshSaveStatsAsync();
                        }
                    });
                }
            }, "save-import").start();
            return;
        }
        if (request == REQ_MOD_TREE)
        {
            if (result == RESULT_OK && data != null && data.getData() != null)
            {
                importModTree(data.getData());
            }
            return;
        }
        if (request == REQ_MOD_ZIP)
        {
            if (result != RESULT_OK || data == null)
            {
                return;
            }
            List<Uri> uris = new ArrayList<Uri>();
            try
            {
                if (data.getClipData() != null)
                {
                    android.content.ClipData cd = data.getClipData();
                    for (int i = 0; i < cd.getItemCount(); i++)
                    {
                        uris.add(cd.getItemAt(i).getUri());
                    }
                }
                else if (data.getData() != null)
                {
                    uris.add(data.getData());
                }
            }
            catch (Exception e)
            {
                return;
            }
            if (!uris.isEmpty())
            {
                importModZips(uris);
            }
            return;
        }
        boolean cursor = request == REQ_CURSOR;
        if ((request != REQ_BORDER && !cursor) || result != RESULT_OK || data == null || data.getData() == null)
        {
            return;
        }
        try
        {
            File dir = cursor ? cursorDir() : borderDir();
            if (!dir.isDirectory())
            {
                dir.mkdirs();
            }
            int n = 1;
            File out;
            do
            {
                out = new File(dir, (cursor ? "cursor" : "frame") + n + ".png");
                n++;
            }
            while (out.exists());
            InputStream in = getContentResolver().openInputStream(data.getData());
            if (in == null)
            {
                toast("读取不到这张图片");
                return;
            }
            OutputStream os = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0)
            {
                os.write(buf, 0, r);
            }
            os.close();
            in.close();
            toast("已导入 " + out.getName() + (cursor
                ? "（进游戏后在 调整…→布局→鼠标贴纸 勾选并选它）"
                : "（图片请自带透明中心；进游戏后在 调整…→布局→自定义边框 里选它）"));
        }
        catch (Exception e)
        {
            toast("导入失败：" + e.getMessage());
        }
    }

    // ---- mouse sticker: a PNG shown at the in-game cursor (game/padcursors/*.png) ----

    private File cursorDir()
    {
        return new File(game, "padcursors");
    }

    private void showCursors()
    {
        showImageList("鼠标贴纸", cursorDir(), true);
    }

    private void pickCursor()
    {
        try
        {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_CURSOR);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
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

    private String modVersionLabel(Mod mod)
    {
        if (isOfficial(mod.id))
        {
            return "官方";
        }
        String s = mod.supported == null ? "" : mod.supported;
        if (s.contains("1.7"))
        {
            return "1.7";
        }
        if (s.contains("1.6"))
        {
            return "1.6";
        }
        if (s.contains("1.5"))
        {
            return "1.5";
        }
        if (s.contains("1.4"))
        {
            return "1.4";
        }
        if (s.trim().length() == 0)
        {
            return "未标";
        }
        String one = oneLine(s);
        return one.length() > 6 ? one.substring(0, 6) : one;
    }

    private int modVersionColor(Mod mod)
    {
        if (isOfficial(mod.id))
        {
            return C_GREEN;
        }
        String s = mod.supported == null ? "" : mod.supported;
        if (s.contains("1.7"))
        {
            return C_GREEN;
        }
        if (s.contains("1.6"))
        {
            return C_WARN;
        }
        if (s.trim().length() == 0)
        {
            return C_MUTED;
        }
        return C_BAD;
    }

    private void beginDragReorder(View source, View rowView, Mod mod)
    {
        if (modTab != 0)
        {
            toast("拖动排序只在「已启用」里能用");
            return;
        }
        dragModId = mod.id;
        ClipData data = ClipData.newPlainText("mod", mod.id);
        source.startDragAndDrop(data, new View.DragShadowBuilder(rowView), null, 0);
    }

    private boolean modDragEvent(DragEvent e)
    {
        int action = e.getAction();
        if (action == DragEvent.ACTION_DRAG_STARTED)
        {
            return dragModId != null;
        }
        if (dragModId == null)
        {
            return false;
        }
        if (action == DragEvent.ACTION_DRAG_LOCATION)
        {
            if (modTab == 0 && activeView.size() > 1 && modList != null)
            {
                int pos = modList.pointToPosition((int)e.getX(), (int)e.getY());
                if (pos >= 0 && pos < activeView.size())
                {
                    Mod target = activeView.get(pos);
                    if (!target.id.equals(dragModId))
                    {
                        int from = order.indexOf(dragModId);
                        int to = order.indexOf(target.id);
                        if (from >= 0 && to >= 0 && from != to)
                        {
                            order.remove(from);
                            order.add(to, dragModId);
                            dirty = true;
                            refreshLists();
                        }
                    }
                }
            }
            return true;
        }
        if (action == DragEvent.ACTION_DROP)
        {
            dragModId = null;
            precheck();
            refreshLists();
            refreshHome();
            toast("已拖动排序");
            return true;
        }
        if (action == DragEvent.ACTION_DRAG_ENDED)
        {
            dragModId = null;
            return true;
        }
        return true;
    }

    // Tap a row's #number to "pick it up", then tap another #number to put it there.
    // 拖动模式（模组页顶部的「拖动」开关）：按住任意一行上下拖，松手放下；不拖就是原来的点按（启用/禁用）。
    private void updateModHistoryButtons()
    {
        if (modUndoBtn != null)
        {
            boolean on = modHistoryAt > 0;
            modUndoBtn.setAlpha(on ? 1f : 0.38f);
            modUndoBtn.setTextColor(on ? C_TEXT : C_MUTED);
        }
        if (modRedoBtn != null)
        {
            boolean on = modHistoryAt < modHistory.size();
            modRedoBtn.setAlpha(on ? 1f : 0.38f);
            modRedoBtn.setTextColor(on ? C_TEXT : C_MUTED);
        }
    }

    private void addModOrderStep(String kind, java.util.ArrayList<String> before)
    {
        addModOrderStep(kind, before, new java.util.ArrayList<String>(order));
    }

    private void addModOrderStep(String kind, java.util.ArrayList<String> before, java.util.ArrayList<String> after)
    {
        while (modHistory.size() > modHistoryAt)
        {
            modHistory.remove(modHistory.size() - 1);
        }
        modHistory.add(new ModOrderStep(kind, before, after));
        modHistoryAt = modHistory.size();
        if (modHistory.size() > 60)
        {
            modHistory.remove(0);
            modHistoryAt--;
        }
        updateModHistoryButtons();
    }

    private void beginModMoveHistory()
    {
        if (!modHistoryApplying)
        {
            pendingMoveBefore = new java.util.ArrayList<String>(order);
        }
    }

    private void commitModMoveHistory()
    {
        if (pendingMoveBefore != null)
        {
            java.util.ArrayList<String> before = pendingMoveBefore;
            pendingMoveBefore = null;
            java.util.ArrayList<String> after = new java.util.ArrayList<String>(order);
            if (!after.equals(before))
            {
                addModOrderStep("move", before, after);
            }
        }
    }

    private int findUndoStep(String scope)
    {
        for (int i = modHistoryAt - 1; i >= 0; i--)
        {
            ModOrderStep s = modHistory.get(i);
            if ("all".equals(scope) || s.kind.equals(scope))
            {
                return i;
            }
        }
        return -1;
    }

    private int findRedoStep(String scope)
    {
        for (int i = modHistoryAt; i < modHistory.size(); i++)
        {
            ModOrderStep s = modHistory.get(i);
            if ("all".equals(scope) || s.kind.equals(scope))
            {
                return i;
            }
        }
        return -1;
    }

    private String historyKindName(String kind)
    {
        return "move".equals(kind) ? "移动排序" : "启用/停用";
    }

    private void undoModOrder()
    {
        undoModOrderScope("all");
    }

    private void undoModOrderScope(String scope)
    {
        int i = findUndoStep(scope);
        if (i < 0)
        {
            toast("没有可回退的" + ("all".equals(scope) ? "操作" : historyKindName(scope)) + "记录");
            return;
        }
        ModOrderStep s = modHistory.get(i);
        modHistoryAt = i;
        applyModOrderHistory(s.before);
        toast("已回退：" + historyKindName(s.kind));
    }

    private void redoModOrder()
    {
        redoModOrderScope("all");
    }

    private void redoModOrderScope(String scope)
    {
        int i = findRedoStep(scope);
        if (i < 0)
        {
            toast("没有可前进的" + ("all".equals(scope) ? "操作" : historyKindName(scope)) + "记录");
            return;
        }
        ModOrderStep s = modHistory.get(i);
        modHistoryAt = i + 1;
        applyModOrderHistory(s.after);
        toast("已前进：" + historyKindName(s.kind));
    }

    private void modHistoryScopeDialog(final boolean undo)
    {
        String[] items = undo
            ? new String[] { "回退最近一步（全部）", "只回退「启用/停用」", "只回退「移动排序」" }
            : new String[] { "前进最近一步（全部）", "只前进「启用/停用」", "只前进「移动排序」" };
        final String[] scopes = new String[] { "all", "toggle", "move" };
        new AlertDialog.Builder(this)
            .setTitle(undo ? "选择回退范围" : "选择前进范围")
            .setItems(items, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    if (undo)
                    {
                        undoModOrderScope(scopes[which]);
                    }
                    else
                    {
                        redoModOrderScope(scopes[which]);
                    }
                }
            })
            .show();
    }

    private void applyModOrderHistory(java.util.ArrayList<String> snap)
    {
        ListView[] lvs = new ListView[] { modList, modList2 };
        int[] firsts = new int[lvs.length];
        int[] tops = new int[lvs.length];
        for (int i = 0; i < lvs.length; i++)
        {
            firsts[i] = -1;
            if (lvs[i] != null)
            {
                firsts[i] = lvs[i].getFirstVisiblePosition();
                View c = lvs[i].getChildAt(0);
                tops[i] = c == null ? 0 : c.getTop();
            }
        }
        modHistoryApplying = true;
        order.clear();
        order.addAll(snap);
        dirty = true;
        precheck();
        refreshLists();
        modHistoryApplying = false;
        for (int i = 0; i < lvs.length; i++)
        {
            final ListView lv = lvs[i];
            final int f = firsts[i];
            final int tp = tops[i];
            if (lv != null && f >= 0)
            {
                lv.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            lv.setSelectionFromTop(f, tp);
                        }
                        catch (Throwable ignored)
                        {
                        }
                    }
                });
            }
        }
        refreshHome();
        updateModHistoryButtons();
    }

    private ListView dragListAt(float rawX, float rawY)
    {
        ListView[] arr = new ListView[] { modList, modList2 };
        for (int i = 0; i < arr.length; i++)
        {
            ListView lv = arr[i];
            if (lv == null || lv.getVisibility() != View.VISIBLE || lv.getHeight() <= 0)
            {
                continue;
            }
            int[] loc = new int[2];
            lv.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + lv.getWidth() && rawY >= loc[1] && rawY <= loc[1] + lv.getHeight())
            {
                return lv;
            }
        }
        return null;
    }

    private void dragAutoScrollStep()
    {
        ListView lv = dragListAt(dragAutoX, dragAutoY);
        if (lv == null)
        {
            return;
        }
        int[] loc = new int[2];
        lv.getLocationOnScreen(loc);
        int h = lv.getHeight();
        if (h <= 0)
        {
            return;
        }
        int edge = dp(56);
        int step = 0;
        if (dragAutoY < loc[1] + edge)
        {
            step = -dp(12);
        }
        else if (dragAutoY > loc[1] + h - edge)
        {
            step = dp(12);
        }
        if (step != 0)
        {
            try
            {
                lv.scrollListBy(step);
            }
            catch (Throwable ignored)
            {
            }
            dragHover(dragAutoX, dragAutoY);
        }
    }

    private void startDragAutoScroll()
    {
        if (!dragAutoScrolling)
        {
            dragAutoScrolling = true;
            ui.postDelayed(dragAutoRunnable, 16);
        }
    }

    private void stopDragAutoScroll()
    {
        dragAutoScrolling = false;
        ui.removeCallbacks(dragAutoRunnable);
    }

    private void attachRowDrag(View rowView, final Mod mod, final int position)
    {
        final float[] dragDownY = new float[] { 0f };
        final boolean[] dragMoving = new boolean[] { false };
        final boolean[] dragAbandoned = new boolean[] { false };
        final boolean[] dragArmed = new boolean[] { false };
        final Runnable armRun = new Runnable()
        {
            @Override
            public void run()
            {
                if (!dragMoving[0] && !dragAbandoned[0])
                {
                    dragArmed[0] = true;
                    if (rowView.getParent() != null)
                    {
                        rowView.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
            }
        };
        rowView.setOnTouchListener(new View.OnTouchListener()
        {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent ev)
            {
                int action = ev.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN)
                {
                    dragDownY[0] = ev.getRawY();
                    dragMoving[0] = false;
                    dragAbandoned[0] = false;
                    dragArmed[0] = false;
                    dragModId = null;
                    stopDragAutoScroll();
                    ui.removeCallbacks(armRun);
                    if (rowView.getParent() != null)
                    {
                        rowView.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    if (dragHoldMs <= 0)
                    {
                        armRun.run();
                    }
                    else
                    {
                        ui.postDelayed(armRun, dragHoldMs);
                    }
                    return true;
                }
                if (action == android.view.MotionEvent.ACTION_MOVE)
                {
                    float dy = Math.abs(ev.getRawY() - dragDownY[0]);
                    if (!dragMoving[0])
                    {
                        if (dragAbandoned[0])
                        {
                            return false;
                        }
                        if (!dragArmed[0])
                        {
                            if (dy > dp(10))
                            {
                                dragAbandoned[0] = true;
                                ui.removeCallbacks(armRun);
                                return false;
                            }
                            return true;
                        }
                        if (dy > dp(8))
                        {
                            dragMoving[0] = true;
                            beginModMoveHistory();
                            dragModId = mod.id;
                            dragAutoX = ev.getRawX();
                            dragAutoY = ev.getRawY();
                            startDragAutoScroll();
                        }
                    }
                    if (dragMoving[0])
                    {
                        dragHover(ev.getRawX(), ev.getRawY());
                        dragAutoX = ev.getRawX();
                        dragAutoY = ev.getRawY();
                    }
                    return true;
                }
                if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL)
                {
                    ui.removeCallbacks(armRun);
                    if (rowView.getParent() != null)
                    {
                        rowView.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    stopDragAutoScroll();
                    if (dragMoving[0])
                    {
                        dragMoving[0] = false;
                        if (action == android.view.MotionEvent.ACTION_UP)
                        {
                            finishDragAt(ev.getRawX(), ev.getRawY());
                        }
                        else
                        {
                            dragModId = null;
                            dragHoverView = null;
                            refreshLists();
                        }
                        commitModMoveHistory();
                    }
                    else if (action == android.view.MotionEvent.ACTION_UP && !dragAbandoned[0])
                    {
                        dragTapRow(mod, true, position);
                    }
                    return true;
                }
                return false;
            }
        });
    }

    private void attachLandRowDrag(View rowView, final Mod mod, final int tab, final int position)
    {
        final float[] downY = new float[] { 0f };
        final float[] downX = new float[] { 0f };
        final boolean[] moving = new boolean[] { false };
        final boolean[] abandoned = new boolean[] { false };
        final boolean[] armed = new boolean[] { false };
        final Runnable armRun = new Runnable()
        {
            @Override
            public void run()
            {
                if (!moving[0] && !abandoned[0])
                {
                    armed[0] = true;
                    if (rowView.getParent() != null)
                    {
                        rowView.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
            }
        };
        rowView.setOnTouchListener(new View.OnTouchListener()
        {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent ev)
            {
                int action = ev.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN)
                {
                    downY[0] = ev.getRawY();
                    downX[0] = ev.getRawX();
                    moving[0] = false;
                    abandoned[0] = false;
                    armed[0] = false;
                    dragModId = null;
                    stopDragAutoScroll();
                    ui.removeCallbacks(armRun);
                    if (rowView.getParent() != null)
                    {
                        rowView.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    if (dragHoldMs <= 0)
                    {
                        armRun.run();
                    }
                    else
                    {
                        ui.postDelayed(armRun, dragHoldMs);
                    }
                    return true;
                }
                if (action == android.view.MotionEvent.ACTION_MOVE)
                {
                    float dy = Math.abs(ev.getRawY() - downY[0]);
                    float dx = Math.abs(ev.getRawX() - downX[0]);
                    if (!moving[0])
                    {
                        if (abandoned[0])
                        {
                            return false;
                        }
                        if (!armed[0])
                        {
                            if (dy > dp(10) || dx > dp(10))
                            {
                                abandoned[0] = true;
                                ui.removeCallbacks(armRun);
                                return false;
                            }
                            return true;
                        }
                        if (dy > dp(8) || dx > dp(8))
                        {
                            moving[0] = true;
                            beginModMoveHistory();
                            dragModId = mod.id;
                            dragFromTab = tab;
                            dragAutoX = ev.getRawX();
                            dragAutoY = ev.getRawY();
                            startDragAutoScroll();
                        }
                    }
                    if (moving[0])
                    {
                        dragAutoX = ev.getRawX();
                        dragAutoY = ev.getRawY();
                    }
                    return true;
                }
                if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL)
                {
                    ui.removeCallbacks(armRun);
                    if (rowView.getParent() != null)
                    {
                        rowView.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    stopDragAutoScroll();
                    if (moving[0])
                    {
                        moving[0] = false;
                        if (action == android.view.MotionEvent.ACTION_UP)
                        {
                            landDrop(ev.getRawX(), ev.getRawY());
                        }
                        dragModId = null;
                        refreshLists();
                        commitModMoveHistory();
                    }
                    else if (action == android.view.MotionEvent.ACTION_UP && !abandoned[0])
                    {
                        dragTapRow(mod, tab == 0, position);
                    }
                    return true;
                }
                return false;
            }
        });
    }

    private int landListAt(float rawX, float rawY, int[] outPos)
    {
        for (int i = 0; i < 2; i++)
        {
            ListView lv = i == 0 ? modList : modList2;
            if (lv == null)
            {
                continue;
            }
            int[] loc = new int[2];
            lv.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + lv.getWidth() && rawY >= loc[1] && rawY <= loc[1] + lv.getHeight())
            {
                if (outPos != null)
                {
                    outPos[0] = lv.pointToPosition((int)(rawX - loc[0]), (int)(rawY - loc[1]));
                }
                return i;
            }
        }
        return -1;
    }

    private void landDrop(float rawX, float rawY)
    {
        String moving = dragModId;
        if (moving == null)
        {
            return;
        }
        int[] pos = new int[] { -1 };
        int target = landListAt(rawX, rawY, pos);
        if (target < 0)
        {
            return;
        }
        boolean wasActive = dragFromTab == 0;
        if (target == 0)
        {
            if (wasActive)
            {
                if (pos[0] >= 0 && pos[0] < activeView.size())
                {
                    Mod tgt = activeView.get(pos[0]);
                    if (!tgt.id.equals(moving))
                    {
                        int from = order.indexOf(moving);
                        int to = order.indexOf(tgt.id);
                        if (from >= 0 && to >= 0 && from != to)
                        {
                            order.remove(from);
                            order.add(to, moving);
                            dirty = true;
                            precheck();
                        }
                    }
                }
            }
            else
            {
                if (!order.contains(moving))
                {
                    int at = -1;
                    if (pos[0] >= 0 && pos[0] < activeView.size())
                    {
                        at = order.indexOf(activeView.get(pos[0]).id);
                    }
                    if (at < 0)
                    {
                        order.add(moving);
                    }
                    else
                    {
                        order.add(at, moving);
                    }
                    dirty = true;
                    precheck();
                    toast("已启用 " + (byId(moving) != null ? byId(moving).name : moving));
                }
            }
        }
        else
        {
            if (wasActive)
            {
                if (order.remove(moving))
                {
                    dirty = true;
                    precheck();
                    toast("已停用 " + (byId(moving) != null ? byId(moving).name : moving));
                }
            }
        }
    }

    private void dragHover(float rawX, float rawY)
    {
        if (modList == null || modTab != 0 || dragModId == null || activeView.size() < 2)
        {
            return;
        }
        int first = modList.getFirstVisiblePosition();
        int cnt = modList.getChildCount();
        for (int i = 0; i < cnt; i++)
        {
            View ch = modList.getChildAt(i);
            if (ch == null)
            {
                continue;
            }
            ch.setBackgroundColor(0xFF1E242C);
            ch.setAlpha(1f);
            View oa = ch.findViewWithTag("tynanArrow");
            if (oa != null)
            {
                oa.setVisibility(View.GONE);
            }
        }
        int[] loc = new int[2];
        modList.getLocationOnScreen(loc);
        int pos = modList.pointToPosition((int)(rawX - loc[0]), (int)(rawY - loc[1]));
        int fromPos = -1;
        for (int i = 0; i < activeView.size(); i++)
        {
            if (activeView.get(i).id.equals(dragModId))
            {
                fromPos = i;
                break;
            }
        }
        if (fromPos >= 0)
        {
            View fv = modList.getChildAt(fromPos - first);
            if (fv != null)
            {
                fv.setAlpha(0.38f);
                dragHoverView = fv;
            }
        }
        if (pos < 0 || pos >= activeView.size())
        {
            return;
        }
        int lo = pos;
        int hi = pos;
        if (fromPos >= 0)
        {
            lo = Math.min(pos, fromPos);
            hi = Math.max(pos, fromPos);
        }
        for (int p = lo; p <= hi; p++)
        {
            if (p == fromPos)
            {
                continue;
            }
            View cv = modList.getChildAt(p - first);
            if (cv != null)
            {
                cv.setBackgroundColor(0xFF3A3320);
            }
        }
        View tgt = modList.getChildAt(pos - first);
        if (tgt != null)
        {
            View na = tgt.findViewWithTag("tynanArrow");
            if (na != null)
            {
                na.setVisibility(View.VISIBLE);
            }
        }
    }

    private void finishDragAt(float rawX, float rawY)
    {
        String moving = dragModId;
        dragModId = null;
        dragHoverView = null;
        if (moving != null && modList != null && modTab == 0 && activeView.size() > 1)
        {
            int[] loc = new int[2];
            modList.getLocationOnScreen(loc);
            int pos = modList.pointToPosition((int)(rawX - loc[0]), (int)(rawY - loc[1]));
            if (pos >= 0 && pos < activeView.size())
            {
                Mod target = activeView.get(pos);
                if (!target.id.equals(moving))
                {
                    int from = order.indexOf(moving);
                    int to = order.indexOf(target.id);
                    if (from >= 0 && to >= 0 && from != to)
                    {
                        order.remove(from);
                        order.add(to, moving);
                        dirty = true;
                        toast("已移动到 #" + pad3(pos + 1));
                    }
                }
            }
        }
        precheck();
        ui.post(new Runnable()
        {
            @Override
            public void run()
            {
                refreshLists();
                refreshHome();
            }
        });
    }

    private void pickByNumber(Mod mod, int position, boolean active)
    {
        if (!active)
        {
            return;
        }
        if (pickModId == null)
        {
            pickModId = mod.id;
            toast("已拎起 #" + pad3(position + 1) + "：点另一个序号放下");
            if (modAdapter != null)
            {
                modAdapter.notifyDataSetChanged();
            }
            return;
        }
        if (pickModId.equals(mod.id))
        {
            pickModId = null;
            toast("已取消拎起");
            if (modAdapter != null)
            {
                modAdapter.notifyDataSetChanged();
            }
            return;
        }
        String moving = pickModId;
        pickModId = null;
        int from = order.indexOf(moving);
        int to = order.indexOf(mod.id);
        if (from >= 0 && to >= 0 && from != to)
        {
            order.remove(from);
            order.add(to, moving);
            dirty = true;
            precheck();
            refreshLists();
            refreshHome();
            toast("已放到 #" + pad3(order.indexOf(moving) + 1));
        }
        else if (modAdapter != null)
        {
            modAdapter.notifyDataSetChanged();
        }
    }

    private void enterSelMode()
    {
        selMode = true;
        sel.clear();
        if (selBar != null)
        {
            selBar.setVisibility(View.VISIBLE);
        }
        refreshSelButtons();
        updateSelBar();
        if (modAdapter != null)
        {
            modAdapter.notifyDataSetChanged();
        }
        toast("点模组行勾选，再用上面的按钮批量启用 / 禁用 / 删除");
    }

    private void exitSelMode()
    {
        selMode = false;
        sel.clear();
        if (selBar != null)
        {
            selBar.setVisibility(View.GONE);
        }
        if (modAdapter != null)
        {
            modAdapter.notifyDataSetChanged();
        }
    }

    // 批量管理的按钮按当前分页适配：未启用 只给「启用」，已启用 只给「禁用 / 删除」。
    private void refreshSelButtons()
    {
        boolean active = modTab == 0;
        if (selEnableBtn != null)
        {
            selEnableBtn.setVisibility(active ? View.GONE : View.VISIBLE);
        }
        if (selDisableBtn != null)
        {
            selDisableBtn.setVisibility(active ? View.VISIBLE : View.GONE);
        }
        if (selDeleteBtn != null)
        {
            selDeleteBtn.setVisibility(View.VISIBLE);
        }
    }

    private void updateSelBar()
    {
        refreshSelButtons();
        if (selCount != null)
        {
            selCount.setText("已选 " + sel.size() + " 个");
        }
    }

    private void toggleSel(Mod mod)
    {
        if (sel.contains(mod.id))
        {
            sel.remove(mod.id);
        }
        else
        {
            sel.add(mod.id);
        }
        updateSelBar();
        if (modAdapter != null)
        {
            modAdapter.notifyDataSetChanged();
        }
    }

    private void bulkEnable()
    {
        int n = 0;
        for (String id : sel)
        {
            if (!order.contains(id) && byId(id) != null)
            {
                order.add(id);
                n++;
            }
        }
        if (n > 0)
        {
            dirty = true;
        }
        exitSelMode();
        precheck();
        refreshLists();
        refreshHome();
        toast("已启用 " + n + " 个");
    }

    private void bulkDisable()
    {
        int n = 0;
        for (String id : sel)
        {
            if (isCore(id))
            {
                continue;
            }
            if (order.remove(id))
            {
                n++;
            }
        }
        if (n > 0)
        {
            dirty = true;
        }
        exitSelMode();
        precheck();
        refreshLists();
        refreshHome();
        toast("已禁用 " + n + " 个");
    }

    private void bulkDelete()
    {
        final List<Mod> list = new ArrayList<Mod>();
        for (String id : sel)
        {
            Mod m = byId(id);
            if (m != null && m.dir != null && m.present)
            {
                list.add(m);
            }
        }
        if (list.isEmpty())
        {
            toast("没有可删除的（官方内容 / 缺文件夹不能删）");
            return;
        }
        StringBuilder b = new StringBuilder();
        b.append("你确定要删除以下几个模组吗？\n（会从 Mods/ 删掉文件夹，不可恢复）\n\n");
        for (int i = 0; i < list.size() && i < 6; i++)
        {
            b.append("• ").append(list.get(i).name).append("\n");
        }
        if (list.size() > 6)
        {
            b.append("… 等 ").append(list.size()).append(" 个（点「展开」看全部）\n");
        }
        b.append("\n同时从启用列表移除。");
        new AlertDialog.Builder(this)
            .setTitle("确定删除 " + list.size() + " 个模组？")
            .setMessage(b.toString())
            .setNeutralButton("展开", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d2, int w2)
                {
                    showDeleteList(list, new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            bulkDelete();
                        }
                    });
                }
            })
            .setNegativeButton("取消", null)
            .setPositiveButton("删除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    int n = 0;
                    for (Mod m : list)
                    {
                        if (deleteRecursive(m.dir))
                        {
                            order.remove(m.id);
                            n++;
                        }
                    }
                    toast("已删除 " + n + " 个");
                    exitSelMode();
                    loadAsync();
                }
            })
            .show();
    }

    private void showDeleteList(final List<Mod> list, final Runnable back)
    {
        StringBuilder all = new StringBuilder();
        for (Mod m : list)
        {
            all.append("• ").append(m.name).append("（").append(m.id).append("）\n");
        }
        new AlertDialog.Builder(this)
            .setTitle("要删除的 " + list.size() + " 个模组")
            .setMessage(all.toString())
            .setPositiveButton("关闭", null)
            .setNegativeButton("返回删除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d2, int w2)
                {
                    if (back != null)
                    {
                        back.run();
                    }
                }
            })
            .show();
    }

    private void deleteAllInactive()
    {
        final List<Mod> list = new ArrayList<Mod>();
        for (Mod m : mods)
        {
            if (!order.contains(m.id) && !isOfficial(m.id) && m.dir != null && m.present)
            {
                list.add(m);
            }
        }
        if (list.isEmpty())
        {
            toast("没有未启用的可删除模组");
            return;
        }
        StringBuilder b = new StringBuilder();
        b.append("你确定要删除以下几个模组吗？\n（会从 Mods/ 删掉文件夹，不可恢复）\n\n");
        for (int i = 0; i < list.size() && i < 6; i++)
        {
            b.append("• ").append(list.get(i).name).append("\n");
        }
        if (list.size() > 6)
        {
            b.append("… 等 ").append(list.size()).append(" 个（点「展开」看全部）\n");
        }
        new AlertDialog.Builder(this)
            .setTitle("确定删除 " + list.size() + " 个未启用模组？")
            .setMessage(b.toString())
            .setNeutralButton("展开", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d2, int w2)
                {
                    showDeleteList(list, new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            deleteAllInactive();
                        }
                    });
                }
            })
            .setNegativeButton("取消", null)
            .setPositiveButton("删除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    int n = 0;
                    for (Mod m : list)
                    {
                        if (deleteRecursive(m.dir))
                        {
                            n++;
                        }
                    }
                    toast("已删除 " + n + " 个");
                    loadAsync();
                }
            })
            .show();
    }

    private boolean deleteRecursive(File f)
    {
        if (f == null || !f.exists())
        {
            return false;
        }
        try
        {
            String root = new File(game, "Mods").getCanonicalPath() + File.separator;
            if (!f.getCanonicalPath().startsWith(root))
            {
                return false;
            }
        }
        catch (Exception e)
        {
            return false;
        }
        return deleteTree(f);
    }

    private boolean deleteTree(File f)
    {
        if (f.isDirectory())
        {
            File[] fs = f.listFiles();
            if (fs != null)
            {
                for (File c : fs)
                {
                    deleteTree(c);
                }
            }
        }
        return f.delete();
    }

    private void pickModZips()
    {
        try
        {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(intent, REQ_MOD_ZIP);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    private String uriName(Uri uri)
    {
        String n = null;
        try
        {
            android.database.Cursor c = getContentResolver().query(uri, null, null, null, null);
            if (c != null)
            {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.moveToFirst())
                {
                    n = c.getString(idx);
                }
                c.close();
            }
        }
        catch (Exception ignored)
        {
        }
        if (n == null || n.length() == 0)
        {
            n = uri.getLastPathSegment();
            if (n == null)
            {
                n = "mod.zip";
            }
            int slash = n.lastIndexOf('/');
            if (slash >= 0)
            {
                n = n.substring(slash + 1);
            }
        }
        return n;
    }

    private void setImportProgress(final String m)
    {
        final android.app.ProgressDialog p = importPd;
        if (p != null)
        {
            ui.post(new Runnable()
            {
                @Override
                public void run()
                {
                    try
                    {
                        p.setMessage(m);
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
            });
        }
    }

    private void importModZips(final List<Uri> uris)
    {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setTitle("正在导入模组");
        pd.setMessage("正在读取 zip…");
        pd.setCancelable(false);
        pd.show();
        importPd = pd;
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final StringBuilder report = new StringBuilder();
                int ok = 0, upd = 0, fail = 0, skip = 0;
                importPackOrder = null;
                importPackNames = null;
                importPackRules = false;
                File modsDir = new File(game, "Mods");
                if (!modsDir.isDirectory())
                {
                    modsDir.mkdirs();
                }
                for (Uri uri : uris)
                {
                    String label = uriName(uri);
                    try
                    {
                        int[] c = importZipAll(uri, label, modsDir, report);
                        ok += c[0];
                        upd += c[1];
                        fail += c[2];
                        skip += c[3];
                    }
                    catch (Exception e)
                    {
                        fail++;
                        report.append("\n").append(label).append("：").append(e.getMessage());
                    }
                }
                final int okf = ok, updf = upd, failf = fail, skipf = skip;
                final String msgs = report.toString();
                final List<String> packOrder = importPackOrder;
                final boolean packRules = importPackRules;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        boolean applied = false;
                        if (packOrder != null && !packOrder.isEmpty())
                        {
                            pendingOrder = new ArrayList<String>(packOrder);
                            pendingDirty = true;
                            applied = true;
                        }
                        try
                        {
                            if (importPd != null)
                            {
                                importPd.dismiss();
                            }
                        }
                        catch (Throwable ignored)
                        {
                        }
                        importPd = null;
                        String s = "导入完成：新增 " + okf + "，更新 " + updf + "，失败 " + failf + (skipf > 0 ? ("，跳过 " + skipf + "（已是最新）") : "")
                            + (packRules ? "\n\n其中包含的模组以及社区规则均已导入并自动启用社区规则。" : (applied ? "\n\n模组已导入，并按包内加载顺序（ModsConfig.xml / 排序.txt）自动启用排序。包里没有 communityRules.json，所以社区规则文件没有导入。" : "\n\n新模组在「未启用」里，去勾上再「保存应用」。"))
                            + msgs;
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("导入模组")
                            .setMessage(s)
                            .setPositiveButton("好", null)
                            .show();
                        if (dirty && !order.isEmpty())
                        {
                            keepOrderOnLoad = new ArrayList<String>(order);
                            keepDirtyOnLoad = true;
                        }
                        if (okf + updf > 0 || applied)
                        {
                            loadAsync();
                        }
                    }
                });
            }
        }, "mod-import").start();
    }

    // Import every mod found in one zip (one mod, or several mod folders). Returns {new, updated, failed}.
    private int[] importZipAll(Uri uri, String label, File modsDir, StringBuilder report)
    {
        File src = new File(ext, ".import-src-" + System.currentTimeMillis() + ".zip");
        try
        {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null)
            {
                report.append("\n").append(label).append("：打不开文件");
                return new int[] { 0, 0, 1, 0 };
            }
            FileOutputStream fo = new FileOutputStream(src);
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0)
            {
                fo.write(buf, 0, r);
            }
            fo.close();
            in.close();
            return importZipStream(src, label, modsDir, report, 0);
        }
        catch (Exception ex)
        {
            report.append("\n").append(label).append("：").append(ex.getMessage());
            return new int[] { 0, 0, 1, 0 };
        }
        finally
        {
            try
            {
                src.delete();
            }
            catch (Throwable ignored)
            {
            }
        }
    }

    private static String zipReadText(ZipInputStream zin) throws Exception
    {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = zin.read(buf)) > 0)
        {
            bo.write(buf, 0, r);
        }
        String s = new String(bo.toByteArray(), "UTF-8");
        if (s.length() > 0 && s.charAt(0) == '\uFEFF')
        {
            s = s.substring(1);
        }
        return s;
    }

    // Import every mod found in one zip file; nested zips are opened too (depth <= 2). ZipInputStream (not ZipFile),
    // because zips made on Windows often have non-ASCII names without the UTF-8 flag and ZipFile rejects those.
    private int[] importZipStream(File zipFile, String label, File modsDir, StringBuilder report, int depth)
    {
        int[] counts = new int[4];
        List<String> roots = new ArrayList<String>();
        List<String> nested = new ArrayList<String>();
        List<String> allNames = new ArrayList<String>();
        List<Long> allSizes = new ArrayList<Long>();
        java.util.Map<String, String> aboutByRoot = new java.util.HashMap<String, String>();
        try
        {
            setImportProgress("正在读取 " + zipFile.getName() + " …");
            ZipInputStream zin = new ZipInputStream(new FileInputStream(zipFile), ZIP_CS);
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null)
            {
                if (e.isDirectory())
                {
                    continue;
                }
                String name = e.getName().replace('\\', '/');
                allNames.add(name);
                allSizes.add(Long.valueOf(Math.max(0L, e.getSize())));
                String low = name.toLowerCase(Locale.US);
                int idx = low.lastIndexOf("about/about.xml");
                if (idx >= 0 && idx + 15 == low.length())
                {
                    String prefix = name.substring(0, idx);
                    if (!roots.contains(prefix))
                    {
                        roots.add(prefix);
                    }
                    try
                    {
                        aboutByRoot.put(prefix, zipReadText(zin));
                    }
                    catch (Throwable ignored)
                    {
                    }
                    continue;
                }
                if (low.endsWith(".zip") && depth < 2 && !low.startsWith("__macosx"))
                {
                    if (!nested.contains(name))
                    {
                        nested.add(name);
                    }
                    continue;
                }
                if (low.startsWith("mods/") || low.contains("/mods/"))
                {
                    continue;
                }
                if (low.endsWith("modsconfig.xml"))
                {
                    try
                    {
                        String xml = zipReadText(zin);
                        java.util.regex.Matcher am = java.util.regex.Pattern.compile("(?s)<activeMods>(.*?)</activeMods>").matcher(xml);
                        if (am.find())
                        {
                            List<String> ids = new ArrayList<String>();
                            java.util.regex.Matcher lm = java.util.regex.Pattern.compile("<li>([^<]+)</li>").matcher(am.group(1));
                            while (lm.find())
                            {
                                ids.add(lm.group(1).trim());
                            }
                            if (!ids.isEmpty() && (importPackOrder == null || importPackOrder.isEmpty()))
                            {
                                importPackOrder = ids;
                            }
                        }
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
                else if (name.contains("排序") && low.endsWith(".txt"))
                {
                    try
                    {
                        String txt = zipReadText(zin);
                        List<String> ids = new ArrayList<String>();
                        java.util.Map<String, String> nmMap = new java.util.HashMap<String, String>();
                        java.util.regex.Matcher pm = java.util.regex.Pattern.compile("(?m)^.*?([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+).*$").matcher(txt);
                        while (pm.find())
                        {
                            String id = pm.group(1).trim();
                            if (!ids.contains(id))
                            {
                                ids.add(id);
                            }
                            String line = pm.group(0);
                            int sep = Math.max(line.indexOf("\u2014"), line.indexOf(" -- "));
                            if (sep > 0)
                            {
                                String nm = line.substring(sep).replaceFirst("^[\\s\u2014-]+", "").trim();
                                if (nm.length() > 0)
                                {
                                    nmMap.put(nm.toLowerCase(Locale.US), id);
                                }
                            }
                        }
                        if (!nmMap.isEmpty())
                        {
                            importPackNames = nmMap;
                        }
                        if (!ids.isEmpty() && (importPackOrder == null || importPackOrder.isEmpty()))
                        {
                            importPackOrder = ids;
                        }
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
                else if (low.endsWith("communityrules.json"))
                {
                    try
                    {
                        String txt = zipReadText(zin);
                        if (write(new File(game, "communityRules.json"), txt))
                        {
                            getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("ruleCommunity", true).apply();
                            importPackRules = true;
                        }
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
            }
            zin.close();
            if (roots.isEmpty())
            {
                if (depth < 2 && !nested.isEmpty())
                {
                    setImportProgress("发现内层压缩包，正在解出…");
                    for (int i = 0; i < nested.size(); i++)
                    {
                        File inner = new File(ext, ".import-inner-" + System.currentTimeMillis() + ".zip");
                        try
                        {
                            extractZipEntry(zipFile, nested.get(i), inner);
                            int[] c2 = importZipStream(inner, label, modsDir, report, depth + 1);
                            counts[0] += c2[0];
                            counts[1] += c2[1];
                            counts[2] += c2[2];
                            counts[3] += c2[3];
                        }
                        catch (Throwable ignored)
                        {
                        }
                        finally
                        {
                            try
                            {
                                inner.delete();
                            }
                            catch (Throwable ignored)
                            {
                            }
                        }
                    }
                    if (counts[0] + counts[1] > 0)
                    {
                        return counts;
                    }
                }
                report.append("\n").append(label).append("：没有 About/About.xml");
                counts[2]++;
                return counts;
            }
            Collections.sort(roots, new Comparator<String>()
            {
                @Override
                public int compare(String a, String b)
                {
                    return a.length() - b.length();
                }
            });
            List<String> finalRoots = new ArrayList<String>();
            for (String r : roots)
            {
                boolean under = false;
                for (String f : finalRoots)
                {
                    if (r.startsWith(f))
                    {
                        under = true;
                        break;
                    }
                }
                if (!under)
                {
                    finalRoots.add(r);
                }
            }
            setImportProgress("找到 " + finalRoots.size() + " 个模组，开始导入…");
            for (int ri = 0; ri < finalRoots.size(); ri++)
            {
                String root = finalRoots.get(ri);
                try
                {
                    // 同名同版本、且About信息一致：跳过，省得每次都重新解包
                    String rootFolder = modFolderName(root, label);
                    File exDir = new File(modsDir, rootFolder);
                    File exAbout = new File(exDir, "About/About.xml");
                    String zipAbout = aboutByRoot.get(root);
                    if (exAbout.isFile() && zipAbout != null)
                    {
                        String zv = modVersionOf(zipAbout);
                        String ev = modVersionOf(read(exAbout));
                        if (zv.length() > 0 && zv.equals(ev))
                        {
                            String zp = ownPackageId(zipAbout);
                            String ep = ownPackageId(read(exAbout));
                            if (zp == null || ep == null || zp.equalsIgnoreCase(ep))
                            {
                                counts[3]++;
                                setImportProgress("已是同版本，跳过：" + rootFolder + "（" + (ri + 1) + " / " + finalRoots.size() + "）");
                                continue;
                            }
                        }
                    }
                    setImportProgress("正在导入 " + (ri + 1) + " / " + finalRoots.size() + " …");
                    String outcome = importZipRoot(zipFile, root, label, modsDir);
                    if (outcome == null)
                    {
                        counts[2]++;
                        report.append("\n").append(label).append("：写入 Mods 失败");
                    }
                    else if (outcome.startsWith("U:"))
                    {
                        counts[1]++;
                        fixMissingPackageId(new File(modsDir, outcome.substring(2)));
                        setImportProgress("已更新 " + (ri + 1) + " / " + finalRoots.size() + "：" + outcome.substring(2));
                    }
                    else
                    {
                        counts[0]++;
                        fixMissingPackageId(new File(modsDir, outcome.substring(2)));
                        setImportProgress("已导入 " + (ri + 1) + " / " + finalRoots.size() + "：" + outcome.substring(2));
                    }
                }
                catch (Exception ex)
                {
                    counts[2]++;
                    report.append("\n").append(label).append("：").append(ex.getMessage());
                }
            }
        }
        catch (Exception ex)
        {
            report.append("\n").append(label).append("：").append(ex.getMessage());
            counts[2]++;
        }
        return counts;
    }

    private static void extractZipEntry(File zipFile, String want, File out) throws Exception
    {
        ZipInputStream zin = new ZipInputStream(new FileInputStream(zipFile), ZIP_CS);
        ZipEntry e;
        try
        {
            while ((e = zin.getNextEntry()) != null)
            {
                if (e.isDirectory())
                {
                    continue;
                }
                String n = e.getName().replace('\\', '/');
                if (!n.equals(want) && !n.equals(want.replace('\\', '/')))
                {
                    continue;
                }
                FileOutputStream fo = new FileOutputStream(out);
                byte[] buf = new byte[8192];
                int r;
                while ((r = zin.read(buf)) > 0)
                {
                    fo.write(buf, 0, r);
                }
                fo.close();
                return;
            }
        }
        finally
        {
            zin.close();
        }
    }

    // Apply a pack's load order (from its ModsConfig.xml / 排序.txt): the mods it names become enabled in that order.
    private boolean applyPackOrder(List<String> ids)
    {
        List<String> newOrder = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        java.util.Map<String, String> idByLow = new java.util.HashMap<String, String>();
        for (Mod m : mods)
        {
            idByLow.put(m.id.toLowerCase(Locale.US), m.id);
        }
        for (int i = 0; i < ids.size(); i++)
        {
            String raw = ids.get(i);
            if (raw == null)
            {
                continue;
            }
            String low = raw.trim().toLowerCase(Locale.US);
            String id = idByLow.get(low);
            if (id != null && !seen.contains(low))
            {
                seen.add(low);
                newOrder.add(id);
            }
        }
        if (newOrder.isEmpty())
        {
            return false;
        }
        order.clear();
        order.addAll(newOrder);
        dirty = true;
        precheck();
        refreshLists();
        refreshHome();
        return true;
    }

    private String importZipRoot(File zipFile, String rootPrefix, String label, File modsDir) throws Exception
    {
        String folder = "";
        if (rootPrefix.length() > 0)
        {
            String p = rootPrefix;
            while (p.endsWith("/"))
            {
                p = p.substring(0, p.length() - 1);
            }
            int sl = p.lastIndexOf('/');
            folder = sl >= 0 ? p.substring(sl + 1) : p;
        }
        if (folder.length() == 0)
        {
            folder = label;
            if (folder.toLowerCase(Locale.US).endsWith(".zip"))
            {
                folder = folder.substring(0, folder.length() - 4);
            }
        }
        folder = safeFolderName(folder);
        if (folder.length() == 0)
        {
            folder = "imported-mod";
        }
        File target = new File(modsDir, folder);
        boolean existed = target.isDirectory();
        File tmp = new File(modsDir, ".import-" + System.currentTimeMillis());
        if (tmp.exists())
        {
            deleteTree(tmp);
        }
        tmp.mkdirs();
        ZipInputStream zin = new ZipInputStream(new FileInputStream(zipFile), ZIP_CS);
        byte[] buf = new byte[8192];
        ZipEntry e;
        while ((e = zin.getNextEntry()) != null)
        {
            if (e.isDirectory())
            {
                continue;
            }
            String name = e.getName().replace('\\', '/');
            if (rootPrefix.length() > 0)
            {
                if (!name.startsWith(rootPrefix))
                {
                    continue;
                }
                name = name.substring(rootPrefix.length());
            }
            if (name.length() == 0 || name.startsWith("/") || name.contains(".."))
            {
                continue;
            }
            File out = new File(tmp, name);
            File parent = out.getParentFile();
            if (parent != null)
            {
                parent.mkdirs();
            }
            OutputStream os = new FileOutputStream(out);
            int r;
            while ((r = zin.read(buf)) > 0)
            {
                os.write(buf, 0, r);
            }
            os.close();
        }
        zin.close();
        if (existed)
        {
            deleteTree(target);
        }
        if (!tmp.renameTo(target))
        {
            deleteTree(tmp);
            return null;
        }
        return (existed ? "U:" : "N:") + folder;
    }

    // 有些老模组 About.xml 没有自己的 packageId，但整合包的 排序.txt 里写了它的 id 和名字：按名字补上 packageId
    private void fixMissingPackageId(File dir)
    {
        try
        {
            java.util.Map<String, String> nmMap = importPackNames;
            if (nmMap == null || dir == null)
            {
                return;
            }
            File about = new File(dir, "About/About.xml");
            if (!about.isFile())
            {
                return;
            }
            String xml = read(about);
            if (ownPackageId(xml) != null)
            {
                return;
            }
            Matcher nm = NAME.matcher(xml);
            String name = nm.find() ? plain(nm.group(1)).trim().toLowerCase(Locale.US) : "";
            if (name.length() == 0)
            {
                return;
            }
            String id = nmMap.get(name);
            if (id == null)
            {
                return;
            }
            String patched = xml.replaceFirst("(?i)(</name>)", "$1\n  <packageId>" + id + "</packageId>");
            if (!patched.equals(xml))
            {
                write(about, patched);
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private String modFolderName(String rootPrefix, String label)
    {
        String folder = "";
        if (rootPrefix != null && rootPrefix.length() > 0)
        {
            String p = rootPrefix;
            while (p.endsWith("/"))
            {
                p = p.substring(0, p.length() - 1);
            }
            int sl = p.lastIndexOf('/');
            folder = sl >= 0 ? p.substring(sl + 1) : p;
        }
        if (folder.length() == 0)
        {
            folder = label == null ? "" : label;
            if (folder.toLowerCase(Locale.US).endsWith(".zip"))
            {
                folder = folder.substring(0, folder.length() - 4);
            }
        }
        folder = safeFolderName(folder);
        return folder.length() == 0 ? "imported-mod" : folder;
    }

    private static String modVersionOf(String xml)
    {
        if (xml == null)
        {
            return "";
        }
        Matcher m = Pattern.compile("<modVersion>\\s*([^<\\s]+)\\s*</modVersion>").matcher(xml);
        return m.find() ? m.group(1) : "";
    }

    private String safeFolderName(String raw)
    {
        if (raw == null)
        {
            return "";
        }
        StringBuilder fb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++)
        {
            char ch = raw.charAt(i);
            if (ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?' || ch == '"' || ch == '<' || ch == '>' || ch == '|' || ch < ' ')
            {
                continue;
            }
            fb.append(ch);
        }
        return fb.toString().trim();
    }

    private void pickRulesJson()
    {
        try
        {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_RULES_JSON);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    private void importRulesFromUri(Uri uri)
    {
        try
        {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null)
            {
                toast("读不到文件");
                return;
            }
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0)
            {
                bo.write(buf, 0, n);
            }
            in.close();
            String text = bo.toString("UTF-8");
            org.json.JSONObject j = new org.json.JSONObject(text);
            org.json.JSONObject rules = j.optJSONObject("rules");
            if (rules == null)
            {
                toast("不是社区规则格式（缺少 rules 对象）");
                return;
            }
            if (!write(new File(game, "communityRules.json"), text))
            {
                toast("写入失败");
                return;
            }
            communityCache = null;
            communityCacheTime = 0;
            toast("已导入社区规则：" + rules.length() + " 条（game/communityRules.json）");
        }
        catch (Exception e)
        {
            toast("导入失败：" + e.getMessage());
        }
    }

    private void importMenu()
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(4));
        LinearLayout.LayoutParams big = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        box.addView(btnPrimary("导入 zip（可多选，一个 zip 可含多个模组）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (importDlg != null)
                {
                    importDlg.dismiss();
                }
                pickModZips();
            }
        }), big);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p2.topMargin = dp(8);
        box.addView(btnPrimary("导入文件夹（里面的模组全部导入）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (importDlg != null)
                {
                    importDlg.dismiss();
                }
                pickModFolder();
            }
        }), p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        p3.topMargin = dp(8);
        box.addView(btnPrimary("Steam 创意工坊（会打开游戏）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (importDlg != null)
                {
                    importDlg.dismiss();
                }
                openWorkshop();
            }
        }), p3);
        importDlg = new AlertDialog.Builder(this).setTitle("导入模组").setView(box).setNegativeButton("取消", null).show();
    }

    // 启动游戏并在主菜单打开游戏内的 Steam 创意工坊窗口（PortMobile 读 openworkshop.txt 后删除并打开）。

    // ---- Steam 创意工坊（游戏外，启动器内）：搜索 / 详情 / 下载安装 ----
    // 用 Apricityx/WorkshopAndroidDownloader 的 steam-protocol + workshop-core（Kotlin，已编进这个 dex），
    // 经 port17.workshop.Bridge 调用。下载到 game/.wsdl/<id>，完成后移动到 game/Mods/<id>（游戏启动时自动处理程序集）。

    // 工坊 id：About/PublishedFileId.txt（工坊下载的 mod 自带），没有则看文件夹名是不是纯数字
    private String workshopIdOfFolder(File dir)
    {
        try
        {
            File f = new File(dir, "About/PublishedFileId.txt");
            if (f.isFile())
            {
                String s = read(f).trim();
                int nl = s.indexOf('\n');
                if (nl > 0)
                {
                    s = s.substring(0, nl).trim();
                }
                if (s.length() >= 5 && s.matches("[0-9]+"))
                {
                    return s;
                }
            }
        }
        catch (Throwable ignored)
        {
        }
        try
        {
            String fn = dir.getName();
            if (fn.length() >= 5 && fn.matches("[0-9]+"))
            {
                return fn;
            }
            // 其他改版/导入器的文件夹命名：「作者.模组名-1234567890」或「xxx_1234567890」
            java.util.regex.Matcher fm = java.util.regex.Pattern.compile(".*[-_ ]([0-9]{5,})$").matcher(fn);
            if (fm.matches())
            {
                return fm.group(1);
            }
        }
        catch (Throwable ignored)
        {
        }
        return null;
    }

    // 同一个工坊 id 的已装模组文件夹（优先文件夹名等于 id 的；否则第一个）
    private File workshopFolderFor(String id)
    {
        File first = null;
        for (Mod m : mods)
        {
            if (m.dir == null || !m.present)
            {
                continue;
            }
            String wid = workshopIdOfFolder(m.dir);
            if (wid != null && wid.equals(id))
            {
                if (m.dir.getName().equals(id))
                {
                    return m.dir;
                }
                if (first == null)
                {
                    first = m.dir;
                }
            }
        }
        return first;
    }


    // ---- 游戏外 Steam 创意工坊：独立页面（搜索/排序/结果/详情/加载更多/代理设置/返回上一级） ----

    private void openWorkshopPage()
    {
        applyWorkshopProxy();
        if (wsOverlay == null)
        {
            if (uiRoot == null)
            {
                toast("界面还没准备好");
                return;
            }
            wsOverlay = new FrameLayout(this);
            wsOverlay.setBackgroundColor(C_BG);
            wsOverlay.setClickable(true);
            wsOverlay.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                }
            });
            LinearLayout page = new LinearLayout(this);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setClickable(true);
            page.setPadding(dp(10), dp(8), dp(10), dp(8));

            LinearLayout top = row();
            top.setBackground(frame(C_CARD, C_LINE, 4, false));
            top.setPadding(dp(8), dp(6), dp(8), dp(6));
            top.addView(btnSmall("‹ 返回", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    onWorkshopBack();
                }
            }));
            TextView wtitle = tv("Steam 创意工坊", 16, C_TEXT, true);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(8);
            top.addView(wtitle, tlp);
            TextView qbtn = tv("⇩", 17, 0xFFFFF4DE, true);
            qbtn.setGravity(Gravity.CENTER);
            qbtn.setBackground(bevel(C_GOLD_BG, C_GOLD_HI, C_GOLD_LO, 4));
            qbtn.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    showWorkshopQueue();
                }
            });
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(40), dp(36));
            qlp.rightMargin = dp(6);
            top.addView(qbtn, qlp);
            top.addView(btnSmall("设置", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    showWorkshopSettings();
                }
            }));
            page.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            wsQueueView = tv("", 11, C_GOLD, false);
            wsQueueView.setPadding(dp(8), dp(6), dp(8), dp(6));
            wsQueueView.setBackground(frame(C_CARD2, C_GOLD_LO, 4, false));
            wsQueueView.setVisibility(View.GONE);
            wsQueueView.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    wsQueueClearDone();
                }
            });
            page.addView(wsQueueView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            final LinearLayout filters = new LinearLayout(this);
            filters.setOrientation(LinearLayout.VERTICAL);
            filters.setVisibility(View.GONE);
            LinearLayout srow = row();
            srow.setPadding(0, dp(6), 0, 0);
            wsQueryBox = new EditText(this);
            wsQueryBox.setHint("搜索工坊模组…（或粘贴合集/模组链接）");
            wsQueryBox.setSingleLine(true);
            wsQueryBox.setTextSize(13);
            wsQueryBox.setTextColor(C_TEXT);
            wsQueryBox.setHintTextColor(0xFF6A7480);
            wsQueryBox.setBackground(frame(C_CARD2, C_LINE, 4, false));
            wsQueryBox.setPadding(dp(10), 0, dp(10), 0);
            srow.addView(wsQueryBox, new LinearLayout.LayoutParams(0, dp(40), 1f));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
            slp.leftMargin = dp(6);
            srow.addView(btnPrimary("搜索", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    String kw = wsQueryBox.getText().toString().trim();
                    if (kw.length() > 0)
                    {
                        wsSortState = "trend";
                        wsDaysState = 0;
                        if (wsSortChips != null)
                        {
                            for (int k = 0; k < wsSortChips.length; k++)
                            {
                                styleChip(wsSortChips[k], k == 0);
                            }
                        }
                        if (wsRangeChips != null)
                        {
                            for (int k = 0; k < wsRangeChips.length; k++)
                            {
                                styleChip(wsRangeChips[k], k == 6);
                            }
                        }
                    }
                    String colId = wsCollectionIdFrom(kw);
                    if (colId != null)
                    {
                        wsCollectionDialog(colId, wsExplicitCollection(kw));
                        return;
                    }
                    workshopSearch(kw, 1, false);
                }
            }), slp);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
            flp.leftMargin = dp(4);
            srow.addView(btnTab("筛选 ▾", false, new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    boolean open = filters.getVisibility() != View.VISIBLE;
                    filters.setVisibility(open ? View.VISIBLE : View.GONE);
                    ((TextView) v).setText(open ? "收起 ▴" : "筛选 ▾");
                }
            }), flp);
            page.addView(srow);

            final String[] sortCodes = { "trend", "mostrecent", "lastupdated", "totaluniquesubscribers" };
            final String[] sortNames = { "热门", "最新发布", "最近更新", "订阅最多" };
            LinearLayout sortRow = row();
            final TextView[] sortChips = new TextView[sortNames.length];
            wsSortChips = sortChips;
            for (int si = 0; si < sortNames.length; si++)
            {
                final String sc = sortCodes[si];
                sortChips[si] = chip(sortNames[si], new View.OnClickListener()
                {
                    @Override
                    public void onClick(View v)
                    {
                        wsSortState = sc;
                        for (int k = 0; k < sortChips.length; k++)
                        {
                            styleChip(sortChips[k], sortCodes[k].equals(sc));
                        }
                        boolean tw = "trend".equals(sc);
                        if (wsRangeChips != null)
                        {
                            for (int k = 0; k < wsRangeChips.length; k++)
                            {
                                wsRangeChips[k].setAlpha(tw ? 1f : 0.35f);
                            }
                        }
                        workshopSearch(wsLastQuery, 1, false);
                    }
                });
                styleChip(sortChips[si], sortCodes[si].equals(wsSortState));
                sortRow.addView(sortChips[si]);
            }
            android.widget.HorizontalScrollView hsSort = new android.widget.HorizontalScrollView(this);
            hsSort.setHorizontalScrollBarEnabled(false);
            hsSort.addView(sortRow);
            filters.addView(hsSort, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            final int[] daysCodes = { 1, 7, 30, 90, 180, 365, 0 };
            final String[] daysNames = { "今日", "本周", "30天", "3个月", "6个月", "1年", "全部时间" };
            LinearLayout rangeRow = row();
            final TextView[] rangeChips = new TextView[daysNames.length];
            wsRangeChips = rangeChips;
            for (int di = 0; di < daysNames.length; di++)
            {
                final int dc = daysCodes[di];
                rangeChips[di] = chip(daysNames[di], new View.OnClickListener()
                {
                    @Override
                    public void onClick(View v)
                    {
                        if (!"trend".equals(wsSortState))
                        {
                            toast("时间筛选只对「热门」有效");
                            return;
                        }
                        wsDaysState = dc;
                        for (int k = 0; k < rangeChips.length; k++)
                        {
                            styleChip(rangeChips[k], daysCodes[k] == dc);
                        }
                        workshopSearch(wsLastQuery, 1, false);
                    }
                });
                styleChip(rangeChips[di], daysCodes[di] == wsDaysState);
                rangeRow.addView(rangeChips[di]);
            }
            android.widget.HorizontalScrollView hsRange = new android.widget.HorizontalScrollView(this);
            hsRange.setHorizontalScrollBarEnabled(false);
            hsRange.addView(rangeRow);
            filters.addView(hsRange, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            page.addView(filters, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout tagRow = row();
            tagRow.setPadding(0, dp(4), 0, 0);
            wsTagBtn = btnSmall("标签：无", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    showWsTagDialog(false);
                }
            });
            tagRow.addView(wsTagBtn);
            page.addView(tagRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            wsStatusPage = tv("输入关键词搜索 RimWorld 工坊模组；点一条看详情，详情里可下载/更新。", 11, C_MUTED, false);
            wsStatusPage.setPadding(0, dp(6), 0, dp(2));
            page.addView(wsStatusPage);

            FrameLayout wsBody = new FrameLayout(this);
            wsScroll = new android.widget.ScrollView(this);
            wsContent = new LinearLayout(this);
            wsContent.setOrientation(LinearLayout.VERTICAL);
            wsScroll.addView(wsContent, new android.widget.ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            wsList = new LinearLayout(this);
            wsList.setOrientation(LinearLayout.VERTICAL);
            wsDetail = new LinearLayout(this);
            wsDetail.setOrientation(LinearLayout.VERTICAL);
            wsDetailScroll = new android.widget.ScrollView(this);
            wsDetailScroll.addView(wsDetail, new android.widget.ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            wsDetailScroll.setVisibility(View.GONE);
            wsContent.addView(wsList);
            wsBody.addView(wsScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            wsBody.addView(wsDetailScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            page.addView(wsBody, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            wsOverlay.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            uiRoot.addView(wsOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        wsOverlay.setVisibility(View.VISIBLE);
        if (wsList != null && wsList.getChildCount() == 0)
        {
            wsShowList();
            workshopSearch("", 1, false);
        }
    }

    private void onWorkshopBack()
    {
        if (wsOverlay == null)
        {
            return;
        }
        if (wsInDetail)
        {
            boolean backToCollection = wsReturnToCollection && wsCollection != null;
            wsReturnToCollection = false;
            wsShowList();
            if (backToCollection)
            {
                wsCollectionDetail();
            }
            return;
        }
        wsOverlay.setVisibility(View.GONE);
    }

    private void wsShowList()
    {
        wsInDetail = false;
        if (wsScroll != null)
        {
            wsScroll.setVisibility(View.VISIBLE);
        }
        if (wsDetailScroll != null)
        {
            wsDetailScroll.setVisibility(View.GONE);
        }
        if (wsStatusPage != null && wsListStatus.length() > 0)
        {
            wsStatusPage.setText(wsListStatus);
        }
        wsRestoreScroll = false;
        wsAnchorId = "";
    }

    private void wsSaveAnchor(String id, View row)
    {
        wsAnchorId = id;
        wsSavedScrollY = wsScroll == null ? 0 : wsScroll.getScrollY();
        wsRestoreScroll = true;
        try
        {
            if (row != null && wsScroll != null)
            {
                int[] rl = new int[2];
                int[] sl = new int[2];
                row.getLocationOnScreen(rl);
                wsScroll.getLocationOnScreen(sl);
                wsAnchorViewportOffset = rl[1] - sl[1];
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private void wsShowDetails(final String id)
    {
        if (wsDetail == null || wsStatusPage == null)
        {
            return;
        }
        wsInDetail = true;
        if (wsScroll != null)
        {
            wsScroll.setVisibility(View.GONE);
        }
        if (wsDetailScroll != null)
        {
            wsDetailScroll.setVisibility(View.VISIBLE);
            wsDetailScroll.scrollTo(0, 0);
        }
        wsDetail.removeAllViews();
        wsStatusPage.setText("读取详情…");
        final android.app.ProgressDialog dpd = new android.app.ProgressDialog(this);
        dpd.setMessage("正在加载…");
        dpd.setCancelable(true);
        dpd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final String r = port17.workshop.Bridge.details(294100L, Long.parseLong(id));
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            dpd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        if (r == null || r.startsWith("ERR:"))
                        {
                            wsStatusPage.setText("读取失败：" + (r == null ? "无响应" : r.substring(4)));
                            return;
                        }
                        wsStatusPage.setText("模组 #" + id);
                        String title = jsonString(r, "title");
                        long size = jsonLong(r, "file_size");
                        long updated = jsonLong(r, "time_updated");
                        long cached = jsonLong(r, "hcontent_file");
                        String upd = updated > 0 ? new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(updated * 1000L)) : "未知";
                        wsDetail.addView(tv(title == null ? ("工坊 " + id) : title, 18, C_TEXT, true));
                        wsDetail.addView(tv("#" + id, 11, C_MUTED, false));
                        TextView vp0 = wsVersionPill(wsTagsOfJson(r));
                        if (vp0 != null)
                        {
                            LinearLayout vpRow = row();
                            vpRow.setPadding(0, dp(4), 0, 0);
                            vpRow.addView(vp0);
                            wsDetail.addView(vpRow);
                        }
                        StringBuilder sb = new StringBuilder();
                        sb.append("大小 ").append(wsSizeText(size)).append(" · 更新 ").append(upd);
                        sb.append(" · ").append(cached > 0 ? "UGC 清单" : "file_url");
                        long subs = jsonLong(r, "subscriptions");
                        long views = jsonLong(r, "views");
                        long fav = jsonLong(r, "favorited");
                        if (subs >= 0 || views >= 0 || fav >= 0)
                        {
                            sb.append("\n订阅 ").append(subs < 0 ? "-" : String.valueOf(subs))
                                .append(" · 浏览 ").append(views < 0 ? "-" : String.valueOf(views))
                                .append(" · 收藏 ").append(fav < 0 ? "-" : String.valueOf(fav));
                        }
                        TextView info = tv(sb.toString(), 12, C_GOLD, false);
                        info.setPadding(0, dp(6), 0, dp(6));
                        wsDetail.addView(info);
                        String pv = jsonString(r, "preview_url");
                        if (pv != null && pv.length() > 0)
                        {
                            android.widget.ImageView picture = new android.widget.ImageView(LauncherActivity.this);
                            picture.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                            picture.setBackground(option(false));
                            LinearLayout.LayoutParams plp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150));
                            plp2.topMargin = dp(4);
                            plp2.bottomMargin = dp(6);
                            wsDetail.addView(picture, plp2);
                            wsLoadThumb(picture, pv);
                        }
                        String sdesc = jsonString(r, "description");
                        if (sdesc == null || sdesc.length() == 0)
                        {
                            sdesc = jsonString(r, "short_description");
                        }
                        if (sdesc != null && sdesc.length() > 0)
                        {
                            final String sdFull = wsUnescape(sdesc);
                            wsDescOrig = sdFull;
                            wsDescTr = "";
                            wsShowingOrig = false;
                            wsSwapMode = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("wsSwapDesc", false);
                            LinearLayout dhead = row();
                            dhead.addView(tv("简介", 12, C_GOLD, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                            wsDescToggle = tv("", 11, C_GOLD, true);
                            wsDescToggle.setPadding(dp(6), dp(2), dp(6), dp(2));
                            wsDescToggle.setBackground(option(false));
                            wsDescToggle.setVisibility(View.GONE);
                            wsDescToggle.setOnClickListener(new View.OnClickListener()
                            {
                                @Override
                                public void onClick(View v)
                                {
                                    wsShowingOrig = !wsShowingOrig;
                                    wsUpdateDescView();
                                }
                            });
                            dhead.addView(wsDescToggle);
                            wsDetail.addView(dhead);
                            TextView desc = tv("", 12, C_TEXT, false);
                            desc.setPadding(0, dp(4), 0, dp(8));
                            wsDetail.addView(desc);
                            wsDescTv = desc;
                            wsUpdateDescView();
                            final TextView transTv = tv("", 12, C_TEXT, false);
                            transTv.setPadding(0, 0, 0, dp(8));
                            transTv.setVisibility(View.GONE);
                            wsDetail.addView(transTv);
                            final boolean keepDesc = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("wsKeepDesc", true);
                            File transFile = new File(game, "wsdesc/" + id + ".txt");
                            if (keepDesc && transFile.isFile())
                            {
                                String savedTr = read(transFile);
                                if (savedTr != null && savedTr.trim().length() > 0)
                                {
                                    wsDescTr = savedTr.trim();
                                    wsUpdateDescView();
                                    if (!wsSwapMode)
                                    {
                                        transTv.setText(wsDescTr);
                                        transTv.setVisibility(View.VISIBLE);
                                    }
                                }
                            }
                            if (transTv.getVisibility() != View.VISIBLE && getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("wsAutoTranslate", false))
                            {
                                wsTranslateDesc(id, sdFull, transTv, keepDesc);
                            }
                            TextView trBtn = btnBox("翻译简介（AI）", new View.OnClickListener()
                            {
                                @Override
                                public void onClick(View v)
                                {
                                    wsTranslateDesc(id, sdFull, transTv, keepDesc);
                                }
                            });
                            LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
                            trlp.topMargin = dp(2);
                            wsDetail.addView(trBtn, trlp);
                        }
                        final String dTitle = title == null ? ("工坊 " + id) : title;
                        wsDetail.addView(btnPrimary("加入下载 / 更新 #" + id, new View.OnClickListener()
                        {
                            @Override
                            public void onClick(View v)
                            {
                                wsQueueEnqueue(id, dTitle);
                            }
                        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
                        TextView web = btnBox("在浏览器打开工坊页面", new View.OnClickListener()
                        {
                            @Override
                            public void onClick(View v)
                            {
                                try
                                {
                                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://steamcommunity.com/sharedfiles/filedetails/?id=" + id)));
                                }
                                catch (Throwable e)
                                {
                                    toast("打不开浏览器：" + e.getMessage());
                                }
                            }
                        });
                        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
                        wlp.topMargin = dp(6);
                        wsDetail.addView(web, wlp);
                    }
                });
            }
        }).start();
    }

    private static String wsTagsOfJson(String json)
    {
        StringBuilder sb = new StringBuilder();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"tag\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        while (m.find())
        {
            if (sb.length() > 0)
            {
                sb.append(",");
            }
            sb.append(m.group(1));
        }
        return sb.toString();
    }

    private TextView wsVersionPill(String tags)
    {
        if (tags == null || tags.length() == 0)
        {
            return null;
        }
        double best = -1;
        for (String t : tags.split(","))
        {
            String s = t.trim();
            if (!s.matches("[0-9]\\.[0-9]+"))
            {
                continue;
            }
            try
            {
                double v = Double.parseDouble(s);
                if (v > best)
                {
                    best = v;
                }
            }
            catch (Exception e)
            {
            }
        }
        if (best < 0)
        {
            return null;
        }
        String label;
        int color;
        if (best >= 1.699)
        {
            label = "1.7";
            color = 0xFF7FD1A0;
        }
        else if (best >= 1.599)
        {
            label = "1.6";
            color = 0xFFD8A93F;
        }
        else
        {
            label = String.format(Locale.US, "%.1f", best);
            color = 0xFFC0473E;
        }
        TextView p = pillText(label, C_CARD2, color, C_LINE2, 4);
        p.setTextSize(10);
        p.setPadding(dp(6), dp(2), dp(6), dp(2));
        return p;
    }

    private void showWorkshopQueue()
    {
        final SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(6));
        box.addView(tv("并发下载数量（同时下载几个模组）", 12, C_GOLD, true));
        LinearLayout crow = row();
        final int[] concVals = { 1, 2, 3 };
        final TextView[] concChips = new TextView[3];
        for (int i = 0; i < 3; i++)
        {
            final int cv = concVals[i];
            concChips[i] = chip("并发 " + cv, new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    sp.edit().putInt("wsConcurrency", cv).apply();
                    for (int k = 0; k < concChips.length; k++)
                    {
                        styleChip(concChips[k], concVals[k] == cv);
                    }
                    wsQueueTick();
                    toast("并发下载数量：" + cv);
                }
            });
            styleChip(concChips[i], wsQueueConcurrency() == cv);
            crow.addView(concChips[i]);
        }
        box.addView(crow);
        box.addView(tv("并发 >1 时同时下载多个模组；参考项目并发不太稳定，卡住时可以改回 1。", 11, C_MUTED, false));
        final TextView qlist = tv("", 12, C_TEXT, false);
        qlist.setPadding(0, dp(8), 0, dp(4));
        box.addView(qlist);
        final Runnable fill = new Runnable()
        {
            @Override
            public void run()
            {
                if (wsQueue.isEmpty())
                {
                    qlist.setText("队列为空。在模组详情里点「加入下载 / 更新」就会出现在这里。");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < wsQueue.size(); i++)
                {
                    String[] q = wsQueue.get(i);
                    sb.append(i + 1).append(". [").append(q[2]).append("] ").append(q[1]).append("  #").append(q[0]).append("\n");
                }
                qlist.setText(sb.toString().trim());
            }
        };
        fill.run();
        box.addView(btnBox("清掉已完成 / 失败的", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                wsQueueClearDone();
                fill.run();
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        box.addView(btnBox("关闭", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (wsQueueDlg != null)
                {
                    wsQueueDlg.dismiss();
                }
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        box.addView(tv("关闭这个窗口不影响下载；队列还会继续在后台跑。", 11, C_MUTED, false));
        wsQueueDlg = new AlertDialog.Builder(this).setTitle("下载队列（" + wsQueue.size() + "）").setView(box).create();
        wsQueueDlg.show();
    }

    private String wsTruncOrig()
    {
        String s = wsDescOrig == null ? "" : wsDescOrig;
        if (s.length() > 2500)
        {
            s = s.substring(0, 2500) + "…";
        }
        return s;
    }

    private void wsUpdateDescView()
    {
        if (wsDescTv == null)
        {
            return;
        }
        boolean hasTr = wsDescTr != null && wsDescTr.length() > 0;
        if (wsSwapMode && hasTr)
        {
            wsDescTv.setText(wsShowingOrig ? wsTruncOrig() : wsDescTr);
            if (wsDescToggle != null)
            {
                wsDescToggle.setVisibility(View.VISIBLE);
                wsDescToggle.setText(wsShowingOrig ? "显示译文" : "显示原文");
            }
        }
        else
        {
            wsDescTv.setText(wsTruncOrig());
            if (wsDescToggle != null)
            {
                wsDescToggle.setVisibility(View.GONE);
            }
        }
    }

    private File wsCollectionTrFile(String id)
    {
        return new File(game, "wsdesc/collection_" + id + ".txt");
    }

    private void wsAddCollectionTranslation(final LinearLayout body, final WsCollection col, final int size)
    {
        if (col.desc == null || col.desc.length() == 0)
        {
            return;
        }
        final TextView out = tv("", size, C_TEXT, false);
        out.setVisibility(View.GONE);
        out.setPadding(0, dp(6), 0, 0);
        final TextView btn = btnBox("AI 翻译合集简介", null);
        final TextView delBtn = btnBox("删除已保存译文", null);
        delBtn.setVisibility(View.GONE);
        final boolean keep = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("wsKeepDesc", true);
        final File f = wsCollectionTrFile(col.id);
        if (keep && f.isFile())
        {
            String saved = read(f);
            if (saved != null && saved.trim().length() > 0)
            {
                out.setText(saved.trim());
                out.setVisibility(View.VISIBLE);
                btn.setText("重新翻译");
                delBtn.setVisibility(View.VISIBLE);
            }
        }
        btn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                wsTranslateCollectionDesc(col.id, col.desc, out, btn, delBtn);
            }
        });
        delBtn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                f.delete();
                out.setText("");
                out.setVisibility(View.GONE);
                btn.setText("AI 翻译合集简介");
                delBtn.setVisibility(View.GONE);
                toast("已删除该合集的译文缓存");
            }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
        bp.topMargin = dp(4);
        body.addView(btn, bp);
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        dp2.topMargin = dp(2);
        body.addView(delBtn, dp2);
        body.addView(out);
    }

    private void wsTranslateCollectionDesc(final String id, final String desc, final TextView out, final TextView btn, final TextView delBtn)
    {
        if (desc == null || desc.length() == 0)
        {
            toast("合集没有简介");
            return;
        }
        btn.setText("翻译中…");
        btn.setEnabled(false);
        JSONArray msgs = new JSONArray();
        try
        {
            JSONObject m = new JSONObject();
            m.put("role", "user");
            String body = desc.length() > 3000 ? desc.substring(0, 3000) : desc;
            m.put("content", "把下面这段 RimWorld 创意工坊合集简介翻译成简体中文，保留原有格式，只输出译文：\n\n" + body);
            msgs.put(m);
        }
        catch (Exception ignored)
        {
        }
        aiCall(msgs, "翻译合集简介", false, new AiCb()
        {
            @Override
            public void ok(final String content)
            {
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        btn.setEnabled(true);
                        if (content != null && content.trim().length() > 0)
                        {
                            String tr = content.trim();
                            out.setText(tr);
                            out.setVisibility(View.VISIBLE);
                            btn.setText("重新翻译");
                            boolean keep = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("wsKeepDesc", true);
                            if (keep)
                            {
                                try
                                {
                                    File f = wsCollectionTrFile(id);
                                    f.getParentFile().mkdirs();
                                    write(f, tr);
                                    if (delBtn != null)
                                    {
                                        delBtn.setVisibility(View.VISIBLE);
                                    }
                                }
                                catch (Throwable ignored)
                                {
                                }
                            }
                        }
                        else
                        {
                            btn.setText("AI 翻译合集简介");
                            toast("AI 没有返回内容");
                        }
                    }
                });
            }
        });
    }

    private void wsTranslateDesc(final String id, final String sdFull, final TextView transTv, final boolean keepDesc)
    {
        JSONArray msgs = new JSONArray();
        try
        {
            JSONObject m = new JSONObject();
            m.put("role", "user");
            String body = sdFull.length() > 3000 ? sdFull.substring(0, 3000) : sdFull;
            m.put("content", "把下面这段 RimWorld 模组简介翻译成简体中文，保留原有格式，只输出译文：\n\n" + body);
            msgs.put(m);
        }
        catch (Exception ignored)
        {
        }
        aiCall(msgs, "翻译简介", false, new AiCb()
        {
            @Override
            public void ok(final String content)
            {
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        if (content != null && content.trim().length() > 0)
                        {
                            String tr = content.trim();
                            if (keepDesc)
                            {
                                try
                                {
                                    new File(game, "wsdesc").mkdirs();
                                    write(new File(game, "wsdesc/" + id + ".txt"), tr);
                                }
                                catch (Throwable ignored)
                                {
                                }
                            }
                            wsDescTr = tr;
                            wsShowingOrig = false;
                            wsUpdateDescView();
                            if (!wsSwapMode)
                            {
                                transTv.setText(tr);
                                transTv.setVisibility(View.VISIBLE);
                            }
                        }
                        else
                        {
                            toast("AI 没有返回内容");
                        }
                    }
                });
            }
        });
    }

    private void wsLoadThumb(final android.widget.ImageView iv, final String url)
    {
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final byte[] bytes = port17.workshop.Bridge.fetchImage(url);
                if (bytes == null || bytes.length == 0)
                {
                    return;
                }
                final android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bm != null)
                {
                    runOnUiThread(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            iv.setImageBitmap(bm);
                        }
                    });
                }
            }
        }).start();
    }

    // ---- 工坊下载队列（顺序下载，一条一条来） ----
    private void wsQueueEnqueue(final String id, final String title)
    {
        for (int i = 0; i < wsQueue.size(); i++)
        {
            String[] q = wsQueue.get(i);
            if (q[0].equals(id) && (q[2].startsWith("等待") || q[2].startsWith("下载中")))
            {
                toast("已经在下载队列里了");
                return;
            }
        }
        wsQueue.add(new String[] { id, title == null ? ("工坊 " + id) : title, "等待下载" });
        wsQueueRefresh();
        toast("已加入下载队列");
        wsQueueTick();
    }

    private int wsQueueConcurrency()
    {
        int c = getSharedPreferences("launcher", MODE_PRIVATE).getInt("wsConcurrency", 1);
        if (c < 1)
        {
            c = 1;
        }
        if (c > 3)
        {
            c = 3;
        }
        return c;
    }

    private void wsQueueTick()
    {
        int conc = wsQueueConcurrency();
        for (int i = 0; i < 8; i++)
        {
            if (wsQueueActive >= conc)
            {
                break;
            }
            final String[] t = pickQueuedTask();
            if (t == null)
            {
                break;
            }
            t[2] = "下载中…";
            wsQueueActive++;
            wsQueueRefresh();
            new Thread(new Runnable()
            {
                @Override
                public void run()
                {
                    wsQueueStartTask(t);
                }
            }).start();
        }
    }

    private void wsQueueStartTask(final String[] t)
    {
        final String id = t[0];
        final File out = new File(game, ".wsdl/" + id);
        wsDeleteTree(out);
        out.mkdirs();
        final long[] last = new long[] { 0 };
        try
        {
            port17.workshop.Bridge.download(294100L, Long.parseLong(id), out.getAbsolutePath(), new port17.workshop.WsCallback()
            {
                @Override
                public void onState(String state)
                {
                }

                @Override
                public void onProgress(long written, long total)
                {
                    long now = System.currentTimeMillis();
                    if (now - last[0] > 500)
                    {
                        last[0] = now;
                        t[2] = "下载中 " + wsSizeText(written) + (total > 0 ? (" / " + wsSizeText(total)) : "");
                        wsQueueRefreshUi();
                    }
                }

                @Override
                public void onLog(String line)
                {
                }

                @Override
                public void onDone(boolean ok, String message)
                {
                    if (ok)
                    {
                        File target = workshopFolderFor(id);
                        if (target == null)
                        {
                            target = new File(game, "Mods/" + id);
                        }
                        installWorkshopFolder(out, target);
                        checkDownloadedPrereqs(target, t[1]);
                        t[2] = "完成";
                    }
                    else
                    {
                        wsDeleteTree(out);
                        t[2] = "失败：" + message;
                    }
                }
            });
        }
        catch (Throwable e)
        {
            wsDeleteTree(out);
            t[2] = "失败：" + e.getMessage();
        }
        wsQueueActive--;
        if (wsQueueActive < 0)
        {
            wsQueueActive = 0;
        }
        runOnUiThread(new Runnable()
        {
            @Override
            public void run()
            {
                wsQueueRefresh();
                wsQueueTick();
                loadAsync();
            }
        });
    }

    private void wsQueueRefreshUi()
    {
        runOnUiThread(new Runnable()
        {
            @Override
            public void run()
            {
                wsQueueRefresh();
            }
        });
    }

    private void wsQueueRefresh()
    {
        if (wsQueueView == null)
        {
            return;
        }
        if (wsQueue.isEmpty())
        {
            wsQueueView.setVisibility(View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("下载队列（").append(wsQueue.size()).append("）— 点这里清掉完成的\n");
        for (int i = 0; i < wsQueue.size(); i++)
        {
            String[] q = wsQueue.get(i);
            sb.append("  ").append(q[2]).append("  ").append(q[1]).append("  #").append(q[0]).append("\n");
        }
        wsQueueView.setText(sb.toString().trim());
        wsQueueView.setVisibility(View.VISIBLE);
    }

    private void wsQueueClearDone()
    {
        for (int i = wsQueue.size() - 1; i >= 0; i--)
        {
            String s = wsQueue.get(i)[2];
            if (s.equals("完成") || s.startsWith("失败"))
            {
                wsQueue.remove(i);
            }
        }
        wsQueueRefresh();
    }

    private String[] pickQueuedTask()
    {
        for (int i = 0; i < wsQueue.size(); i++)
        {
            if (wsQueue.get(i)[2].equals("等待下载"))
            {
                return wsQueue.get(i);
            }
        }
        return null;
    }

    private void updateWsTagBtn()
    {
        if (wsTagBtn != null)
        {
            StringBuilder sb = new StringBuilder();
            for (String tg : wsTags)
            {
                if (sb.length() > 0)
                {
                    sb.append('、');
                }
                sb.append(tg);
            }
            wsTagBtn.setText(sb.length() == 0 ? "标签：无" : ("标签：" + sb));
        }
    }

    private static String wsCollectionIdFrom(String kw)
    {
        if (kw == null)
        {
            return null;
        }
        String s = kw.trim();
        if (s.length() == 0)
        {
            return null;
        }
        if (s.startsWith("合集:"))
        {
            s = s.substring(3).trim();
        }
        else if (s.startsWith("合集："))
        {
            s = s.substring(3).trim();
        }
        else if (s.toLowerCase(Locale.US).startsWith("collection:"))
        {
            s = s.substring(11).trim();
        }
        else
        {
            int p = s.indexOf("id=");
            if (p < 0)
            {
                return null;
            }
            StringBuilder d = new StringBuilder();
            for (int i = p + 3; i < s.length(); i++)
            {
                char ch = s.charAt(i);
                if (ch >= '0' && ch <= '9')
                {
                    d.append(ch);
                }
                else
                {
                    break;
                }
            }
            s = d.toString();
        }
        StringBuilder d2 = new StringBuilder();
        for (int i = 0; i < s.length(); i++)
        {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9')
            {
                d2.append(ch);
            }
            else
            {
                break;
            }
        }
        return d2.length() >= 5 ? d2.toString() : null;
    }

    private static boolean wsExplicitCollection(String kw)
    {
        if (kw == null)
        {
            return false;
        }
        String s = kw.trim();
        return s.startsWith("合集:") || s.startsWith("合集：") || s.toLowerCase(Locale.US).startsWith("collection:");
    }

    private static org.json.JSONObject wsSteamPost(String url, String body) throws java.io.IOException
    {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        java.io.OutputStream os = c.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.close();
        int code = c.getResponseCode();
        java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        if (in == null)
        {
            throw new java.io.IOException("http " + code);
        }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0)
        {
            out.write(buf, 0, n);
        }
        in.close();
        c.disconnect();
        try
        {
            return new org.json.JSONObject(new String(out.toByteArray(), "UTF-8"));
        }
        catch (org.json.JSONException e)
        {
            throw new java.io.IOException("Steam 返回内容无法解析");
        }
    }

    private static final class WsColItem
    {
        String id = "";
        String title = "";
        String desc = "";
        String preview = "";
        long updated;
        boolean selected = true;
    }

    private static final class WsCollection
    {
        String id = "";
        String title = "";
        String desc = "";
        String preview = "";
        long updated;
        java.util.ArrayList<WsColItem> items = new java.util.ArrayList<WsColItem>();
    }

    private void wsAddExpandableDesc(LinearLayout body, final String full, final int limit, int size)
    {
        if (full == null || full.length() == 0)
        {
            return;
        }
        final boolean[] expanded = new boolean[] { full.length() <= limit };
        final String shortText = full.length() > limit ? (full.substring(0, limit) + "…") : full;
        final TextView desc = tv(expanded[0] ? full : shortText, size, C_MUTED, false);
        desc.setPadding(0, dp(6), 0, 0);
        body.addView(desc);
        if (full.length() <= limit)
        {
            return;
        }
        final TextView[] toggleRef = new TextView[1];
        final TextView toggle = btnBox("展开全文 ▾", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                expanded[0] = !expanded[0];
                desc.setText(expanded[0] ? full : shortText);
                if (toggleRef[0] != null)
                {
                    toggleRef[0].setText(expanded[0] ? "收起全文 ▴" : "展开全文 ▾");
                }
            }
        });
        toggleRef[0] = toggle;
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        tp.topMargin = dp(2);
        body.addView(toggle, tp);
    }

    private static String wsPlainText(String s)
    {
        if (s == null)
        {
            return "";
        }
        String x = s.replaceAll("<[^>]+>", " ").replaceAll("\\[[^\\]]*\\]", " ").replaceAll("\\s+", " ").trim();
        return x;
    }

    private static String wsDateOf(long sec)
    {
        if (sec <= 0)
        {
            return "未知";
        }
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(sec * 1000L));
    }

    private void wsCollectionDialog(final String id, final boolean explicit)
    {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setMessage("正在读取合集…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                String err = null;
                WsCollection col = new WsCollection();
                col.id = id;
                try
                {
                    org.json.JSONObject root = wsSteamPost("https://api.steampowered.com/ISteamRemoteStorage/GetCollectionDetails/v1/", "collectioncount=1&publishedfileids%5B0%5D=" + id);
                    org.json.JSONObject resp = root.optJSONObject("response");
                    org.json.JSONArray cdArr = resp == null ? null : resp.optJSONArray("collectiondetails");
                    org.json.JSONObject cd = cdArr == null ? null : cdArr.optJSONObject(0);
                    int res = cd == null ? 9 : cd.optInt("result", 9);
                    org.json.JSONArray ch = cd == null ? null : cd.optJSONArray("children");
                    if (res == 1 && ch != null)
                    {
                        for (int i = 0; i < ch.length(); i++)
                        {
                            org.json.JSONObject o = ch.optJSONObject(i);
                            if (o == null)
                            {
                                continue;
                            }
                            String cid = o.optString("publishedfileid", "").trim();
                            if (cid.length() < 5)
                            {
                                continue;
                            }
                            boolean dup = false;
                            for (int k = 0; k < col.items.size(); k++)
                            {
                                if (col.items.get(k).id.equals(cid))
                                {
                                    dup = true;
                                    break;
                                }
                            }
                            if (dup)
                            {
                                continue;
                            }
                            WsColItem it = new WsColItem();
                            it.id = cid;
                            it.title = "合集项 #" + cid;
                            col.items.add(it);
                        }
                    }
                    if (col.items.size() > 0)
                    {
                        java.util.HashMap<String, WsColItem> byId = new java.util.HashMap<String, WsColItem>();
                        for (int i = 0; i < col.items.size(); i++)
                        {
                            byId.put(col.items.get(i).id, col.items.get(i));
                        }
                        try
                        {
                            for (int base = 0; base < col.items.size(); base += 100)
                            {
                                int cnt = Math.min(100, col.items.size() - base);
                                StringBuilder body = new StringBuilder("itemcount=").append(cnt);
                                for (int k = 0; k < cnt; k++)
                                {
                                    body.append("&publishedfileids%5B").append(k).append("%5D=").append(col.items.get(base + k).id);
                                }
                                org.json.JSONObject rd = wsSteamPost("https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/", body.toString());
                                org.json.JSONObject rr = rd.optJSONObject("response");
                                org.json.JSONArray dd = rr == null ? null : rr.optJSONArray("publishedfiledetails");
                                if (dd != null)
                                {
                                    for (int k = 0; k < dd.length(); k++)
                                    {
                                        org.json.JSONObject o = dd.optJSONObject(k);
                                        if (o == null)
                                        {
                                            continue;
                                        }
                                        WsColItem it = byId.get(o.optString("publishedfileid", "").trim());
                                        if (it == null)
                                        {
                                            continue;
                                        }
                                        String tt = o.optString("title", "").trim();
                                        if (tt.length() > 0)
                                        {
                                            it.title = tt;
                                        }
                                        String ds = o.optString("description", "");
                                        if (ds.length() == 0)
                                        {
                                            ds = o.optString("short_description", "");
                                        }
                                        it.desc = wsPlainText(ds);
                                        it.preview = o.optString("preview_url", "");
                                        it.updated = o.optLong("time_updated", 0);
                                    }
                                }
                            }
                        }
                        catch (Throwable ignored)
                        {
                        }
                        try
                        {
                            org.json.JSONObject h = wsSteamPost("https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/", "itemcount=1&publishedfileids%5B0%5D=" + id);
                            org.json.JSONObject hr = h.optJSONObject("response");
                            org.json.JSONArray hd = hr == null ? null : hr.optJSONArray("publishedfiledetails");
                            org.json.JSONObject hi = hd == null ? null : hd.optJSONObject(0);
                            if (hi != null)
                            {
                                col.title = hi.optString("title", "").trim();
                                col.desc = wsPlainText(hi.optString("description", ""));
                                col.preview = hi.optString("preview_url", "");
                                col.updated = hi.optLong("time_updated", 0);
                            }
                        }
                        catch (Throwable ignored)
                        {
                        }
                    }
                }
                catch (Throwable e)
                {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String ferr = err;
                final WsCollection fcol = col;
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            pd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        if (ferr != null || fcol.items.size() == 0)
                        {
                            if (!explicit)
                            {
                                wsReturnToCollection = false;
                                wsShowDetails(id);
                                return;
                            }
                            new AlertDialog.Builder(LauncherActivity.this)
                                .setTitle("合集订阅")
                                .setMessage(ferr != null ? ("读取失败：" + ferr) : "这个链接不是合集（没有子项）或合集为空。要不要打开它的模组详情？")
                                .setPositiveButton("打开模组详情", new DialogInterface.OnClickListener()
                                {
                                    @Override
                                    public void onClick(DialogInterface d, int w)
                                    {
                                        wsReturnToCollection = false;
                                        wsShowDetails(id);
                                    }
                                })
                                .setNegativeButton("取消", null)
                                .show();
                            return;
                        }
                        wsCollection = fcol;
                        wsCollectionMain();
                    }
                });
            }
        }, "PortCollectionFetch").start();
    }

    private int wsCollectionSelectedCount(WsCollection col)
    {
        int n = 0;
        for (int i = 0; i < col.items.size(); i++)
        {
            if (col.items.get(i).selected)
            {
                n++;
            }
        }
        return n;
    }

    private void wsCollectionMain()
    {
        final WsCollection col = wsCollection;
        if (col == null)
        {
            return;
        }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(6), dp(16), dp(4));
        body.addView(tv(col.title.length() == 0 ? ("合集 #" + col.id) : col.title, 18, C_TEXT, true));
        if (col.updated > 0)
        {
            body.addView(tv("更新 " + wsDateOf(col.updated) + " · " + col.items.size() + " 个模组", 11, C_MUTED, false));
        }
        if (col.desc.length() > 0)
        {
            wsAddExpandableDesc(body, col.desc, 260, 12);
            wsAddCollectionTranslation(body, col, 12);
        }
        TextView hint = tv("可在详情页调整具体需要下载哪些模组。", 11, C_GOLD, false);
        hint.setPadding(0, dp(8), 0, dp(4));
        body.addView(hint);
        int sel = wsCollectionSelectedCount(col);
        body.addView(tv("已选 " + sel + " / 共 " + col.items.size() + " 个模组", 12, C_TEXT, true));
        LinearLayout r = row();
        r.setPadding(0, dp(8), 0, 0);
        r.addView(btnBox("详情 / 调整模组", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (wsCollectionMainDlg != null)
                {
                    wsCollectionMainDlg.dismiss();
                }
                wsCollectionDetail();
            }
        }), btnWeight());
        r.addView(btnPrimary("一键下载", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                wsCollectionConfirm();
            }
        }), btnWeight());
        body.addView(r);
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        wsCollectionMainDlg = new AlertDialog.Builder(this)
            .setTitle("合集")
            .setView(sv)
            .setNegativeButton("关闭", null)
            .show();
    }

    private void wsCollectionDetail()
    {
        final WsCollection col = wsCollection;
        if (col == null)
        {
            return;
        }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(6), dp(14), dp(4));
        body.addView(tv(col.title.length() == 0 ? ("合集 #" + col.id) : col.title, 17, C_TEXT, true));
        if (col.desc.length() > 0)
        {
            wsAddExpandableDesc(body, col.desc, 400, 11);
            wsAddCollectionTranslation(body, col, 11);
        }
        final EditText search = new EditText(this);
        search.setHint("在合集内搜索模组…");
        search.setSingleLine(true);
        search.setTextSize(13);
        search.setTextColor(C_TEXT);
        search.setHintTextColor(0xFF6A7480);
        search.setBackground(frame(C_CARD2, C_LINE, 4, false));
        search.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        sp.topMargin = dp(6);
        body.addView(search, sp);
        LinearLayout br = row();
        br.setPadding(0, dp(6), 0, dp(4));
        br.addView(btnBox("全选", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                for (int i = 0; i < col.items.size(); i++)
                {
                    col.items.get(i).selected = true;
                }
                if (wsCollectionDetailDlg != null)
                {
                    wsCollectionDetailDlg.dismiss();
                }
                wsCollectionDetail();
            }
        }), btnWeight());
        br.addView(btnBox("全不选", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                for (int i = 0; i < col.items.size(); i++)
                {
                    col.items.get(i).selected = false;
                }
                if (wsCollectionDetailDlg != null)
                {
                    wsCollectionDetailDlg.dismiss();
                }
                wsCollectionDetail();
            }
        }), btnWeight());
        body.addView(br);
        final LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        final java.util.ArrayList<View> rowViews = new java.util.ArrayList<View>();
        final java.util.ArrayList<String> rowTexts = new java.util.ArrayList<String>();
        for (int i = 0; i < col.items.size(); i++)
        {
            final WsColItem it = col.items.get(i);
            LinearLayout row = row();
            row.setPadding(dp(4), dp(6), dp(4), dp(6));
            row.setBackground(press(C_CARD, 0, 4));
            android.widget.ImageView thumb = new android.widget.ImageView(this);
            thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            thumb.setBackground(option(false));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(46), dp(46));
            tp.rightMargin = dp(8);
            row.addView(thumb, tp);
            if (it.preview != null && it.preview.length() > 0)
            {
                wsLoadThumb(thumb, it.preview);
            }
            LinearLayout tc = new LinearLayout(this);
            tc.setOrientation(LinearLayout.VERTICAL);
            tc.addView(tv(it.title, 13, C_TEXT, true));
            String sub = it.desc.length() > 0 ? it.desc : ("#" + it.id);
            if (sub.length() > 70)
            {
                sub = sub.substring(0, 70) + "…";
            }
            tc.addView(tv(sub, 11, C_MUTED, false));
            if (it.updated > 0)
            {
                tc.addView(tv("更新 " + wsDateOf(it.updated), 10, C_MUTED, false));
            }
            row.addView(tc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setChecked(it.selected);
            cb.setPadding(0, 0, 0, 0);
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener()
            {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean on)
                {
                    it.selected = on;
                }
            });
            row.addView(cb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    if (wsCollectionDetailDlg != null)
                    {
                        wsCollectionDetailDlg.dismiss();
                    }
                    wsCollectionDetailDlg = null;
                    wsReturnToCollection = true;
                    wsShowDetails(it.id);
                }
            });
            rows.addView(row);
            rowViews.add(row);
            rowTexts.add((it.title + " " + it.desc + " " + it.id).toLowerCase(Locale.US));
        }
        body.addView(rows);
        search.addTextChangedListener(new android.text.TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count)
            {
            }

            @Override
            public void afterTextChanged(android.text.Editable s)
            {
                String q = s.toString().trim().toLowerCase(Locale.US);
                for (int i = 0; i < rowViews.size(); i++)
                {
                    rowViews.get(i).setVisibility(q.length() == 0 || rowTexts.get(i).contains(q) ? View.VISIBLE : View.GONE);
                }
            }
        });
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        final boolean[] beforeSel = new boolean[col.items.size()];
        for (int i = 0; i < col.items.size(); i++)
        {
            beforeSel[i] = col.items.get(i).selected;
        }
        wsCollectionDetailDlg = new AlertDialog.Builder(this)
            .setTitle("合集详情（勾选要下载的）")
            .setView(sv)
            .setPositiveButton("确定", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    wsCollectionMain();
                }
            })
            .setNegativeButton("取消", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    for (int i = 0; i < col.items.size(); i++)
                    {
                        col.items.get(i).selected = beforeSel[i];
                    }
                }
            })
            .show();
    }

    private void wsCollectionConfirm()
    {
        final WsCollection col = wsCollection;
        if (col == null)
        {
            return;
        }
        final java.util.ArrayList<WsColItem> picked = new java.util.ArrayList<WsColItem>();
        for (int i = 0; i < col.items.size(); i++)
        {
            if (col.items.get(i).selected)
            {
                picked.add(col.items.get(i));
            }
        }
        if (picked.size() == 0)
        {
            toast("没有勾选任何模组");
            return;
        }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(6), dp(16), dp(4));
        body.addView(tv("确定下载以下 " + picked.size() + " 个模组吗？", 14, C_TEXT, true));
        body.addView(tv("已安装的会重新下载/更新；点下面展开查看完整列表。", 11, C_MUTED, false));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < picked.size(); i++)
        {
            WsColItem it = picked.get(i);
            list.addView(tv("· " + it.title + "  #" + it.id, 12, C_MUTED, false));
        }
        list.setVisibility(View.GONE);
        final TextView[] toggleRef = new TextView[1];
        final TextView toggle = btnBox("展开列表 ▾", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                boolean show = list.getVisibility() != View.VISIBLE;
                list.setVisibility(show ? View.VISIBLE : View.GONE);
                if (toggleRef[0] != null)
                {
                    toggleRef[0].setText(show ? "收起列表 ▴" : "展开列表 ▾");
                }
            }
        });
        toggleRef[0] = toggle;
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        tlp.topMargin = dp(8);
        body.addView(toggle, tlp);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(4);
        body.addView(list, llp);
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        new AlertDialog.Builder(this)
            .setTitle("确认下载")
            .setView(sv)
            .setPositiveButton("下载", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    for (int i = 0; i < picked.size(); i++)
                    {
                        wsQueueEnqueue(picked.get(i).id, picked.get(i).title);
                    }
                    toast("已加入下载队列：" + picked.size() + " 个");
                }
            })
            .setNegativeButton("取消", null)
            .setNeutralButton("调整", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    wsCollectionDetail();
                }
            })
            .show();
    }

    private void searchWithCurrentWsFilters()
    {
        String kw = wsQueryBox == null ? "" : wsQueryBox.getText().toString().trim();
        if (kw.length() > 0)
        {
            wsSortState = "trend";
            wsDaysState = 0;
        }
        String colId = wsCollectionIdFrom(kw);
        if (colId != null)
        {
            wsCollectionDialog(colId, wsExplicitCollection(kw));
            return;
        }
        workshopSearch(kw, 1, false);
    }

    private void afterWsTagChanged(boolean small)
    {
        updateWsTagBtn();
        if (small)
        {
            String q = wsDlgQuery == null ? "" : wsDlgQuery.getText().toString().trim();
            if (q.length() > 0 && wsDlgSearchBtn != null)
            {
                wsDlgSearchBtn.performClick();
                return;
            }
            toast("标签已更新");
            return;
        }
        searchWithCurrentWsFilters();
    }

    private void showWsTagDialog(final boolean small)
    {
        final String[] verValues = new String[] { "1.7", "1.6", "1.5", "1.4", "1.3", "1.2", "1.1", "1.0", "0.19", "0.18", "0.17", "0.16", "0.15", "0.14" };
        final String[] typeValues = new String[] { "Mod", "Translation", "Scenario" };
        final String[] typeLabels = new String[] { "Mod（模组本体）", "Translation（翻译）", "Scenario（剧本）" };
        final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<String>(wsTags);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(8), dp(16), dp(4));
        body.addView(tv("两个分组默认收起；点击分组展开后再勾选。多个标签按 AND（需同时满足）。", 11, C_MUTED, false));
        final LinearLayout verContent = new LinearLayout(this);
        verContent.setOrientation(LinearLayout.VERTICAL);
        verContent.setVisibility(View.GONE);
        final LinearLayout typeContent = new LinearLayout(this);
        typeContent.setOrientation(LinearLayout.VERTICAL);
        typeContent.setVisibility(View.GONE);
        final TextView verHead = btnBox("版本（点击展开） ▾", null);
        verHead.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                boolean show = verContent.getVisibility() != View.VISIBLE;
                verContent.setVisibility(show ? View.VISIBLE : View.GONE);
                verHead.setText(show ? "版本（点击收起） ▴" : "版本（点击展开） ▾");
            }
        });
        final TextView typeHead = btnBox("类型（点击展开） ▾", null);
        typeHead.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                boolean show = typeContent.getVisibility() != View.VISIBLE;
                typeContent.setVisibility(show ? View.VISIBLE : View.GONE);
                typeHead.setText(show ? "类型（点击收起） ▴" : "类型（点击展开） ▾");
            }
        });
        LinearLayout verRow = null;
        for (int i = 0; i < verValues.length; i++)
        {
            final String vv = verValues[i];
            if (i % 3 == 0)
            {
                verRow = row();
                verContent.addView(verRow);
            }
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(vv);
            cb.setTextSize(13);
            cb.setTextColor(C_TEXT);
            cb.setChecked(picked.contains(vv));
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener()
            {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean on)
                {
                    if (on)
                    {
                        picked.add(vv);
                    }
                    else
                    {
                        picked.remove(vv);
                    }
                }
            });
            verRow.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout typeRow = row();
        for (int i = 0; i < typeValues.length; i++)
        {
            final String tvv = typeValues[i];
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(typeLabels[i]);
            cb.setTextSize(13);
            cb.setTextColor(C_TEXT);
            cb.setChecked(picked.contains(tvv));
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener()
            {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean on)
                {
                    if (on)
                    {
                        picked.add(tvv);
                    }
                    else
                    {
                        picked.remove(tvv);
                    }
                }
            });
            typeRow.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        typeContent.addView(typeRow);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        hp.topMargin = dp(6);
        body.addView(verHead, hp);
        body.addView(verContent);
        LinearLayout.LayoutParams hp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        hp2.topMargin = dp(4);
        body.addView(typeHead, hp2);
        body.addView(typeContent);
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        new AlertDialog.Builder(this)
            .setTitle("标签筛选（可多选）")
            .setView(sv)
            .setPositiveButton("应用", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    wsTags.clear();
                    wsTags.addAll(picked);
                    afterWsTagChanged(small);
                }
            })
            .setNeutralButton("清除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    wsTags.clear();
                    afterWsTagChanged(small);
                    toast("已清除标签筛选");
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private String wsWebSearch(String query, int page, String sort, int days)
    {
        String s = (sort == null || sort.length() == 0 || "textsearch".equals(sort)) ? "trend" : sort;
        try
        {
            StringBuilder url = new StringBuilder("https://steamcommunity.com/workshop/browse/?appid=294100");
            if (query != null && query.length() > 0)
            {
                url.append("&searchtext=").append(java.net.URLEncoder.encode(query, "UTF-8"));
            }
            url.append("&childpublishedfileid=0&browsesort=").append(s)
                .append("&section=readytouseitems&actualsort=").append(s)
                .append("&p=").append(page).append("&l=schinese&numperpage=30");
            for (String tg : wsTags)
            {
                url.append("&requiredtags%5B%5D=").append(java.net.URLEncoder.encode(tg, "UTF-8"));
            }
            if (days > 0 && "trend".equals(s))
            {
                url.append("&days=").append(days);
            }
            java.net.URL target = new java.net.URL(url.toString());
            java.net.HttpURLConnection c;
            String ph = getSharedPreferences("launcher", MODE_PRIVATE).getString("wsProxyHost", "");
            int pp = getSharedPreferences("launcher", MODE_PRIVATE).getInt("wsProxyPort", 0);
            boolean direct = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("wsDirect", false);
            if (!direct && ph != null && ph.trim().length() > 0 && pp > 0)
            {
                c = (java.net.HttpURLConnection) target.openConnection(new java.net.Proxy(java.net.Proxy.Type.HTTP, new java.net.InetSocketAddress(ph.trim(), pp)));
            }
            else
            {
                c = (java.net.HttpURLConnection) target.openConnection();
            }
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            c.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
            int code = c.getResponseCode();
            java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null)
            {
                c.disconnect();
                return "ERR:http " + code;
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0)
            {
                out.write(buf, 0, n);
            }
            in.close();
            c.disconnect();
            String html = new String(out.toByteArray(), "UTF-8");
            StringBuilder res = new StringBuilder();
            java.util.HashSet<String> seen = new java.util.HashSet<String>();
            int pos = 0;
            while (true)
            {
                int p = html.indexOf("publishedfileid", pos);
                if (p < 0)
                {
                    break;
                }
                pos = p + 15;
                int ds = -1;
                for (int i = p + 15; i < html.length() && i < p + 40; i++)
                {
                    char ch = html.charAt(i);
                    if (ch >= '0' && ch <= '9')
                    {
                        ds = i;
                        break;
                    }
                }
                if (ds < 0)
                {
                    continue;
                }
                int de = ds;
                while (de < html.length() && html.charAt(de) >= '0' && html.charAt(de) <= '9')
                {
                    de++;
                }
                String id = html.substring(ds, de);
                if (id.length() < 5 || !seen.add(id))
                {
                    continue;
                }
                int t2 = html.indexOf("title", de);
                String title = id;
                if (t2 >= 0 && t2 - de < 2500)
                {
                    int colon = html.indexOf(':', t2);
                    if (colon > 0)
                    {
                        int j = colon + 1;
                        while (j < html.length() && (html.charAt(j) == '\\' || html.charAt(j) == '"' || html.charAt(j) == ' ' || html.charAt(j) == '\n' || html.charAt(j) == '\r' || html.charAt(j) == '\t'))
                        {
                            j++;
                        }
                        int e = j;
                        while (e < html.length() && html.charAt(e) != '"' && html.charAt(e) != '\\')
                        {
                            e++;
                        }
                        if (e > j)
                        {
                            title = html.substring(j, e);
                        }
                    }
                }
                res.append(id).append('\t').append(title).append('\n');
            }
            return res.toString();
        }
        catch (Throwable e)
        {
            return "ERR:" + (e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    private void workshopSearch(final String kw, final int pageNo, final boolean append)
    {
        if (wsList == null || wsStatusPage == null)
        {
            return;
        }
        wsLastQuery = kw;
        wsLastPage = pageNo;
        wsStatusPage.setText(pageNo > 1 ? ("加载第 " + pageNo + " 页…") : "搜索中…");
        if (!append)
        {
            wsList.removeAllViews();
            wsShowList();
            if (wsScroll != null)
            {
                wsScroll.scrollTo(0, 0);
            }
        }
        else if (wsMoreBtn != null && wsMoreBtn.getParent() == wsList)
        {
            wsList.removeView(wsMoreBtn);
        }
        final android.app.ProgressDialog spd = new android.app.ProgressDialog(this);
        spd.setMessage("正在加载…");
        spd.setCancelable(true);
        spd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final String r = wsWebSearch(kw, pageNo, wsSortState, "trend".equals(wsSortState) ? wsDaysState : 0);
                java.util.List<String> idList = new ArrayList<String>();
                if (r != null && !r.startsWith("ERR:"))
                {
                    for (String line : r.split("\n"))
                    {
                        String s = line.trim();
                        if (s.length() == 0)
                        {
                            continue;
                        }
                        String[] parts = s.split("\t", 2);
                        if (parts.length > 0 && parts[0].length() > 0)
                        {
                            idList.add(parts[0]);
                        }
                    }
                }
                String dr = "";
                if (!idList.isEmpty())
                {
                    long[] ids2 = new long[idList.size()];
                    for (int i = 0; i < idList.size(); i++)
                    {
                        try
                        {
                            ids2[i] = Long.parseLong(idList.get(i));
                        }
                        catch (Exception e)
                        {
                            ids2[i] = 0L;
                        }
                    }
                    dr = port17.workshop.Bridge.detailsBatch(294100L, ids2);
                }
                final String drFinal = dr == null ? "" : dr;
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            spd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        if (r == null || r.startsWith("ERR:"))
                        {
                            wsStatusPage.setText("搜索失败：" + (r == null ? "无响应" : r.substring(4)));
                            return;
                        }
                        java.util.Map<String, String[]> info = new java.util.HashMap<String, String[]>();
                        for (String dl : drFinal.split("\n"))
                        {
                            String ds = dl.trim();
                            if (ds.length() == 0)
                            {
                                continue;
                            }
                            String[] dp2 = ds.split("\t", -1);
                            if (dp2.length >= 4)
                            {
                                info.put(dp2[0], new String[] { dp2[2], dp2[3], dp2.length >= 6 ? dp2[5] : "", dp2.length >= 7 ? dp2[6] : "", dp2.length >= 8 ? dp2[7] : "" });
                            }
                        }
                        int n = 0;
                        for (String line : r.split("\n"))
                        {
                            String s = line.trim();
                            if (s.length() == 0)
                            {
                                continue;
                            }
                            String[] parts = s.split("\t", 2);
                            final String id = parts[0];
                            String title = parts.length > 1 ? parts[1] : id;
                            String extra = "";
                            String[] inf = info.get(id);
                            if (inf != null)
                            {
                                String dts = "";
                                try
                                {
                                    long tu2 = Long.parseLong(inf[0]);
                                    if (tu2 > 0)
                                    {
                                        dts = " · 更新 " + new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(tu2 * 1000L));
                                    }
                                }
                                catch (Exception ignored2)
                                {
                                }
                                try
                                {
                                    extra = "\n" + wsSizeText(Long.parseLong(inf[1])) + dts;
                                }
                                catch (Exception ignored3)
                                {
                                    extra = "\n" + dts;
                                }
                            }
                            LinearLayout rowBox = row();
                            rowBox.setPadding(dp(6), dp(6), dp(6), dp(6));
                            rowBox.setBackground(option(false));
                            android.widget.ImageView thumb = new android.widget.ImageView(LauncherActivity.this);
                            thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                            thumb.setBackground(option(false));
                            rowBox.addView(thumb, new LinearLayout.LayoutParams(dp(52), dp(52)));
                            LinearLayout tcol = new LinearLayout(LauncherActivity.this);
                            tcol.setOrientation(LinearLayout.VERTICAL);
                            tcol.setPadding(dp(8), 0, 0, 0);
                            LinearLayout tTitleRow = row();
                            tTitleRow.addView(tv(title + "  #" + id, 13, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                            String[] infT = info.get(id);
                            TextView tPill = wsVersionPill(infT != null && infT.length > 4 ? infT[4] : "");
                            if (tPill != null)
                            {
                                tTitleRow.addView(tPill);
                            }
                            tcol.addView(tTitleRow);
                            tcol.addView(tv(extra.trim().length() == 0 ? ("#" + id) : extra.trim(), 11, C_MUTED, false));
                            String sdescRow = infT != null && infT.length > 3 ? infT[3] : "";
                            if (sdescRow.length() > 0)
                            {
                                if (sdescRow.length() > 64)
                                {
                                    sdescRow = sdescRow.substring(0, 64) + "…";
                                }
                                tcol.addView(tv(sdescRow, 11, C_MUTED, false));
                            }
                            rowBox.addView(tcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                            rowBox.setTag(id);
                            rowBox.setOnClickListener(new View.OnClickListener()
                            {
                                @Override
                                public void onClick(View v)
                                {
                                    wsReturnToCollection = false;
                                    wsSaveAnchor(id, v);
                                    wsShowDetails(id);
                                }
                            });
                            wsList.addView(rowBox);
                            String[] inf2 = info.get(id);
                            String pvurl = inf2 != null && inf2.length > 2 ? inf2[2] : "";
                            if (pvurl.length() > 0)
                            {
                                wsLoadThumb(thumb, pvurl);
                            }
                            n++;
                        }
                        if (n > 0)
                        {
                            wsMoreBtn = btnBox("加载更多（第 " + (pageNo + 1) + " 页）", new View.OnClickListener()
                            {
                                @Override
                                public void onClick(View v)
                                {
                                    workshopSearch(kw, pageNo + 1, true);
                                }
                            });
                            wsList.addView(wsMoreBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
                        }
                        wsListStatus = n > 0 ? (append ? ("已加载第 " + pageNo + " 页：" + n + " 条") : ("找到 " + n + " 条，点一条看详情")) : "没有搜索到结果";
                        wsStatusPage.setText(wsListStatus);
                    }
                });
            }
        }).start();
    }

    // ---- 工坊设置：HTTP 代理（本地加速器） ----
    private void applyWorkshopProxy()
    {
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        String h = sp.getString("wsProxyHost", "");
        int p = sp.getInt("wsProxyPort", 0);
        if (sp.getBoolean("wsDirect", false))
        {
            port17.workshop.Bridge.setProxy("", 0);
            return;
        }
        if (h != null && h.length() > 0 && p > 0)
        {
            port17.workshop.Bridge.setProxy(h, p);
        }
        else
        {
            port17.workshop.Bridge.setProxy("", 0);
        }
    }

    private static long wsParseLong(String s)
    {
        try
        {
            return Long.parseLong(s.trim());
        }
        catch (Exception e)
        {
            return 0L;
        }
    }

    private void wsApplySavedAccount()
    {
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        String refresh = sp.getString("wsSteamRefresh", "");
        port17.workshop.Bridge.setAccount(sp.getString("wsSteamName", ""), sp.getLong("wsSteamId", 0L), refresh == null ? "" : refresh, sp.getString("wsGuardData", null));
    }

    private void showWsLoginDialog()
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(6));
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        final TextView st = tv("", 11, C_MUTED, false);
        boolean logged = sp.getString("wsSteamRefresh", "").length() > 0;
        st.setText(logged ? ("当前已登录：" + sp.getString("wsSteamName", "") + "（可重新登录切换账号）") : "当前未登录（匿名浏览/下载；部分受限模组需要登录）");
        box.addView(st);
        final EditText user = new EditText(this);
        user.setHint("Steam 账号名");
        user.setSingleLine(true);
        user.setTextSize(13);
        user.setTextColor(C_TEXT);
        user.setHintTextColor(0xFF6A7480);
        user.setBackground(frame(C_CARD2, C_LINE, 4, false));
        user.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        ulp.topMargin = dp(6);
        box.addView(user, ulp);
        final EditText pass = new EditText(this);
        pass.setHint("密码");
        pass.setSingleLine(true);
        pass.setTextSize(13);
        pass.setTextColor(C_TEXT);
        pass.setHintTextColor(0xFF6A7480);
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setBackground(frame(C_CARD2, C_LINE, 4, false));
        pass.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        plp.topMargin = dp(6);
        box.addView(pass, plp);
        final EditText code = new EditText(this);
        code.setHint("Steam Guard 验证码（如果需要）");
        code.setSingleLine(true);
        code.setTextSize(13);
        code.setTextColor(C_TEXT);
        code.setHintTextColor(0xFF6A7480);
        code.setBackground(frame(C_CARD2, C_LINE, 4, false));
        code.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        clp.topMargin = dp(6);
        box.addView(code, clp);
        final TextView msg = tv("", 11, C_MUTED, false);
        msg.setPadding(0, dp(6), 0, dp(6));
        box.addView(msg);
        final AlertDialog[] dlgH = new AlertDialog[1];
        box.addView(btnPrimary("登录", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                final String u = user.getText().toString().trim();
                final String pw = pass.getText().toString();
                if (u.length() == 0 || pw.length() == 0)
                {
                    msg.setText("填账号和密码");
                    return;
                }
                msg.setText("正在登录…");
                new Thread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        final String r = port17.workshop.Bridge.loginBegin(u, pw);
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                if (r == null || r.startsWith("ERR:"))
                                {
                                    msg.setText("登录失败：" + (r == null ? "无响应" : r.substring(4)));
                                    return;
                                }
                                String ch = r.substring(3);
                                boolean needCode = ch.contains("EmailCode") || ch.contains("DeviceCode");
                                msg.setText(needCode ? ("需要验证码（" + ch + "）：输入后点「提交验证码」") : ("已发起登录（" + ch + "）：如果手机 Steam 令牌弹出确认请点确认，然后等待结果…"));
                            }
                        });
                        for (int i = 0; i < 90; i++)
                        {
                            try
                            {
                                Thread.sleep(2500);
                            }
                            catch (Exception e)
                            {
                                break;
                            }
                            String pr = port17.workshop.Bridge.loginPoll();
                            if (pr != null && pr.startsWith("OK:"))
                            {
                                final String[] parts = pr.substring(3).split("\t", -1);
                                runOnUiThread(new Runnable()
                                {
                                    @Override
                                    public void run()
                                    {
                                        SharedPreferences sp2 = getSharedPreferences("launcher", MODE_PRIVATE);
                                        sp2.edit().putString("wsSteamName", parts.length > 0 ? parts[0] : u)
                                            .putLong("wsSteamId", parts.length > 1 ? wsParseLong(parts[1]) : 0L)
                                            .putString("wsSteamRefresh", parts.length > 2 ? parts[2] : "")
                                            .putString("wsGuardData", port17.workshop.Bridge.getGuardData())
                                            .apply();
                                        wsApplySavedAccount();
                                        msg.setText("登录成功：" + (parts.length > 0 ? parts[0] : u));
                                        toast("Steam 登录成功");
                                    }
                                });
                                break;
                            }
                            if (pr != null && pr.startsWith("ERR:"))
                            {
                                final String perr = pr;
                                runOnUiThread(new Runnable()
                                {
                                    @Override
                                    public void run()
                                    {
                                        msg.setText("出错：" + perr.substring(4));
                                    }
                                });
                                break;
                            }
                        }
                    }
                }).start();
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        glp.topMargin = dp(6);
        box.addView(btnBox("提交验证码", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                final String c = code.getText().toString().trim();
                if (c.length() == 0)
                {
                    msg.setText("填验证码");
                    return;
                }
                msg.setText("提交中…");
                new Thread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        final String r = port17.workshop.Bridge.loginSubmitGuard(c);
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                msg.setText(r == null ? "无响应" : (r.startsWith("OK:") ? "验证码已提交，等待登录结果…" : ("提交失败：" + r.substring(Math.min(4, r.length())))));
                            }
                        });
                    }
                }).start();
            }
        }), glp);
        LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        xlp.topMargin = dp(6);
        box.addView(btnBox("关闭", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (dlgH[0] != null)
                {
                    dlgH[0].dismiss();
                }
            }
        }), xlp);
        dlgH[0] = new AlertDialog.Builder(this).setTitle("Steam 登录(游戏外工坊)").setView(box).show();
    }

    private void showWorkshopSettings()
    {
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(4), dp(6), dp(4));

        LinearLayout c1 = card();
        c1.setPadding(dp(10), dp(8), dp(10), dp(8));
        c1.addView(tv("HTTP 代理", 13, C_GOLD, true));
        c1.addView(tv("本地加速器/代理的 HTTP 端口；全局 VPN 模式不用填", 11, C_MUTED, false));
        final EditText host = new EditText(this);
        host.setHint("代理主机，如 127.0.0.1（留空 = 不用）");
        host.setSingleLine(true);
        host.setTextSize(13);
        host.setTextColor(C_TEXT);
        host.setHintTextColor(0xFF6A7480);
        host.setBackground(frame(C_CARD2, C_LINE, 4, false));
        host.setPadding(dp(10), 0, dp(10), 0);
        host.setText(sp.getString("wsProxyHost", ""));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        hlp.topMargin = dp(6);
        c1.addView(host, hlp);
        final EditText port = new EditText(this);
        port.setHint("端口，如 7890");
        port.setSingleLine(true);
        port.setTextSize(13);
        port.setTextColor(C_TEXT);
        port.setHintTextColor(0xFF6A7480);
        port.setBackground(frame(C_CARD2, C_LINE, 4, false));
        port.setPadding(dp(10), 0, dp(10), 0);
        port.setText(String.valueOf(sp.getInt("wsProxyPort", 7890)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        plp.topMargin = dp(6);
        c1.addView(port, plp);
        c1.addView(tv("工坊的搜索/详情/下载走 HTTPS（api.steampowered.com、steamcommunity.com、Steam CM），填了代理后都走它。", 11, C_MUTED, false));
        wsDirectBox = new android.widget.CheckBox(this);
        wsDirectBox.setText("Steam 直连加速：忽略上面的代理，直连 CM/CDN（WS-443 优先，失败回退 TCP）");
        wsDirectBox.setTextSize(12);
        wsDirectBox.setTextColor(C_TEXT);
        wsDirectBox.setChecked(sp.getBoolean("wsDirect", false));
        c1.addView(wsDirectBox);
        TextView probeBtn = btnBox("探测 Steam CM 节点（实验，直连）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                probeSteamCm();
            }
        });
        LinearLayout.LayoutParams pbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        pbp.topMargin = dp(6);
        c1.addView(probeBtn, pbp);
        box.addView(c1);

        LinearLayout c2 = card();
        c2.setPadding(dp(10), dp(8), dp(10), dp(8));
        c2.addView(tv("模组简介译文", 13, C_GOLD, true));
        final android.widget.CheckBox keepBox = new android.widget.CheckBox(this);
        keepBox.setText("保留简介的 AI 译文（关闭并保存会先询问，确认后清除全部）");
        keepBox.setTextSize(12);
        keepBox.setTextColor(C_TEXT);
        final boolean keepWas = sp.getBoolean("wsKeepDesc", true);
        keepBox.setChecked(keepWas);
        c2.addView(keepBox);
        final android.widget.CheckBox autoBox = new android.widget.CheckBox(this);
        autoBox.setText("打开模组详情时自动翻译简介（用 AI 页配置的接口）");
        autoBox.setTextSize(12);
        autoBox.setTextColor(C_TEXT);
        autoBox.setChecked(sp.getBoolean("wsAutoTranslate", false));
        c2.addView(autoBox);
        final android.widget.CheckBox swapBox = new android.widget.CheckBox(this);
        swapBox.setText("翻译后替换简介原文（简介旁可切换原文/译文）");
        swapBox.setTextSize(12);
        swapBox.setTextColor(C_TEXT);
        swapBox.setChecked(sp.getBoolean("wsSwapDesc", false));
        c2.addView(swapBox);
        box.addView(c2);

        LinearLayout c3 = card();
        c3.setPadding(dp(10), dp(8), dp(10), dp(8));
        c3.addView(tv("Steam 账号", 13, C_GOLD, true));
        boolean logged = sp.getString("wsSteamRefresh", "").length() > 0;
        c3.addView(tv(logged ? ("已登录：" + sp.getString("wsSteamName", "")) : "未登录（匿名浏览/下载）", 12, C_TEXT, false));
        LinearLayout.LayoutParams lg1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        lg1.topMargin = dp(6);
        c3.addView(btnBox("登录 / 切换 Steam 账号…", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showWsLoginDialog();
            }
        }), lg1);
        if (logged)
        {
            LinearLayout.LayoutParams lg2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
            lg2.topMargin = dp(6);
            c3.addView(btnBox("退出登录", new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("wsSteamName", "").putLong("wsSteamId", 0L).putString("wsSteamRefresh", "").putString("wsGuardData", "").apply();
                    port17.workshop.Bridge.logout();
                    toast("已退出 Steam 登录");
                }
            }), lg2);
        }
        box.addView(c3);

        LinearLayout brow = row();
        brow.setPadding(0, dp(8), 0, dp(4));
        brow.addView(btnBox("取消", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (wsSettingsDlg != null)
                {
                    wsSettingsDlg.dismiss();
                }
            }
        }), new LinearLayout.LayoutParams(0, dp(40), 1f));
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        b2.leftMargin = dp(6);
        brow.addView(btnPrimary("保存", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                int pvTmp = 0;
                try
                {
                    pvTmp = Integer.parseInt(port.getText().toString().trim());
                }
                catch (Exception e)
                {
                    pvTmp = 0;
                }
                final int pv = pvTmp;
                final String h = host.getText().toString().trim();
                final boolean keepNow = keepBox.isChecked();
                final boolean autoNow = autoBox.isChecked();
                final boolean swapNow = swapBox.isChecked();
                if (keepWas && !keepNow)
                {
                    new AlertDialog.Builder(LauncherActivity.this)
                        .setTitle("关闭保留简介译文？")
                        .setMessage("关闭后会把已经保存的所有简介 AI 译文全部清除。确定吗？")
                        .setNegativeButton("取消", new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface d, int w)
                            {
                                keepBox.setChecked(true);
                            }
                        })
                        .setPositiveButton("确定，清除", new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface d, int w)
                            {
                                wsSaveSettings(false, autoNow, swapNow, h, pv);
                                if (wsSettingsDlg != null)
                                {
                                    wsSettingsDlg.dismiss();
                                }
                                toast("已关闭并清除简介译文");
                            }
                        })
                        .show();
                }
                else
                {
                    wsSaveSettings(keepNow, autoNow, swapNow, h, pv);
                    if (wsSettingsDlg != null)
                    {
                        wsSettingsDlg.dismiss();
                    }
                    toast(h.length() > 0 && pv > 0 ? "已保存设置" : "已保存（不用代理）");
                }
            }
        }), b2);
        box.addView(brow);

        android.widget.ScrollView sscroll = new android.widget.ScrollView(this);
        sscroll.addView(box);
        wsSettingsDlg = new AlertDialog.Builder(this).setTitle("创意工坊设置").setView(sscroll).create();
        wsSettingsDlg.show();
    }

    private void probeSteamCm()
    {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setMessage("正在探测 Steam CM 节点（直连）…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                String msg;
                try
                {
                    String api = "https://api.steampowered.com/ISteamDirectory/GetCMList/v1/?cellid=0&cmtype=websockets";
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(api).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(15000);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0");
                    java.io.InputStream in = c.getInputStream();
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0)
                    {
                        out.write(buf, 0, n);
                    }
                    in.close();
                    c.disconnect();
                    org.json.JSONObject root = new org.json.JSONObject(new String(out.toByteArray(), "UTF-8"));
                    org.json.JSONObject resp = root.optJSONObject("response");
                    org.json.JSONArray arr = resp == null ? null : resp.optJSONArray("serverlist_websockets");
                    if (arr == null && resp != null)
                    {
                        arr = resp.optJSONArray("serverlist");
                    }
                    if (arr == null || arr.length() == 0)
                    {
                        msg = "Steam 没有返回 CM 节点列表。";
                    }
                    else
                    {
                        StringBuilder res = new StringBuilder();
                        int[] bestMs = new int[] { Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE };
                        String[] bestHost = new String[5];
                        int tried = 0;
                        int ok = 0;
                        for (int i = 0; i < arr.length() && tried < 24; i++)
                        {
                            String ep = arr.optString(i, "");
                            int colon = ep.lastIndexOf(':');
                            if (colon <= 0)
                            {
                                continue;
                            }
                            String host = ep.substring(0, colon);
                            int port = 443;
                            try
                            {
                                port = Integer.parseInt(ep.substring(colon + 1));
                            }
                            catch (Throwable ignored)
                            {
                            }
                            tried++;
                            long t0 = System.currentTimeMillis();
                            java.net.Socket s = new java.net.Socket();
                            try
                            {
                                s.connect(new java.net.InetSocketAddress(host, port), 1500);
                                int ms = (int) (System.currentTimeMillis() - t0);
                                ok++;
                                for (int k = 0; k < bestMs.length; k++)
                                {
                                    if (ms < bestMs[k])
                                    {
                                        for (int j = bestMs.length - 1; j > k; j--)
                                        {
                                            bestMs[j] = bestMs[j - 1];
                                            bestHost[j] = bestHost[j - 1];
                                        }
                                        bestMs[k] = ms;
                                        bestHost[k] = host + ":" + port;
                                        break;
                                    }
                                }
                            }
                            catch (Throwable ignored)
                            {
                            }
                            finally
                            {
                                try
                                {
                                    s.close();
                                }
                                catch (Throwable ignored)
                                {
                                }
                            }
                        }
                        res.append("共收到 ").append(arr.length()).append(" 个节点，直连测试 ").append(tried).append(" 个，成功 ").append(ok).append(" 个。\n");
                        res.append("最快节点（这只是诊断，下载仍由工坊内核自动选择）：\n");
                        for (int k = 0; k < bestHost.length; k++)
                        {
                            if (bestHost[k] != null)
                            {
                                res.append("  #").append(k + 1).append(" ").append(bestHost[k]).append("  ").append(bestMs[k]).append(" ms\n");
                            }
                        }
                        msg = res.toString();
                    }
                }
                catch (Throwable e)
                {
                    msg = "探测失败：" + (e.getMessage() == null ? e.toString() : e.getMessage());
                }
                final String fm = msg;
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            pd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("Steam CM 节点探测（直连）")
                            .setMessage(fm)
                            .setPositiveButton("好", null)
                            .show();
                    }
                });
            }
        }, "PortSteamProbe").start();
    }

    private void wsSaveSettings(boolean keepDesc, boolean autoTrans, boolean swapDesc, String hostStr, int portVal)
    {
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        sp.edit().putString("wsProxyHost", hostStr).putInt("wsProxyPort", portVal).putBoolean("wsKeepDesc", keepDesc).putBoolean("wsAutoTranslate", autoTrans).putBoolean("wsSwapDesc", swapDesc).putBoolean("wsDirect", wsDirectBox != null && wsDirectBox.isChecked()).apply();
        if (!keepDesc)
        {
            deleteDescTranslations();
        }
        applyWorkshopProxy();
    }

    private void openWorkshopDialog()
    {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(4));
        final EditText q = new EditText(this);
        q.setHint("搜索关键词，或粘贴工坊 ID / 链接");
        q.setSingleLine(true);
        q.setTextSize(13);
        q.setTextColor(C_TEXT);
        q.setHintTextColor(0xFF6A7480);
        q.setBackground(frame(C_CARD2, C_LINE, 4, false));
        q.setPadding(dp(10), 0, dp(10), 0);
        box.addView(q, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        wsDlgQuery = q;
        LinearLayout btns = row();
        btns.setPadding(0, dp(6), 0, 0);
        TextView searchBtn = btnBox("搜索", null);
        wsDlgSearchBtn = searchBtn;
        TextView detailBtn = btnBox("查看 / 下载", null);
        TextView tagBtn = btnBox("标签", null);
        btns.addView(searchBtn, btnWeight());
        btns.addView(detailBtn, btnWeight());
        btns.addView(tagBtn, btnWeight());
        tagBtn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showWsTagDialog(true);
            }
        });
        box.addView(btns);
        final String[] sortCodes = { "trend", "mostrecent", "lastupdated", "totaluniquesubscribers" };
        final String[] sortNames = { "热门", "最新发布", "最近更新", "订阅最多" };
        final String[] sortState = { "trend" };
        LinearLayout sortRow = row();
        final TextView[] sortChips = new TextView[sortNames.length];
        wsDlgSortChips = sortChips;
        for (int si = 0; si < sortNames.length; si++)
        {
            final String sc = sortCodes[si];
            sortChips[si] = chip(sortNames[si], new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    sortState[0] = sc;
                    for (int k = 0; k < sortChips.length; k++)
                    {
                        styleChip(sortChips[k], sortCodes[k].equals(sc));
                    }
                    boolean tw = "trend".equals(sc);
                    if (wsDlgRangeChips != null)
                    {
                        for (int k = 0; k < wsDlgRangeChips.length; k++)
                        {
                            wsDlgRangeChips[k].setAlpha(tw ? 1f : 0.35f);
                        }
                    }
                }
            });
            sortRow.addView(sortChips[si]);
        }
        styleChip(sortChips[0], true);
        android.widget.HorizontalScrollView hsSort = new android.widget.HorizontalScrollView(this);
        hsSort.setHorizontalScrollBarEnabled(false);
        hsSort.addView(sortRow);
        box.addView(hsSort, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final int[] daysCodes = { 1, 7, 30, 90, 180, 365, 0 };
        final String[] daysNames = { "今日", "本周", "30天", "3个月", "6个月", "1年", "全部时间" };
        final int[] daysState = { 7 };
        LinearLayout rangeRow = row();
        final TextView[] rangeChips = new TextView[daysNames.length];
        wsDlgRangeChips = rangeChips;
        for (int di = 0; di < daysNames.length; di++)
        {
            final int dc = daysCodes[di];
            rangeChips[di] = chip(daysNames[di], new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    if (!"trend".equals(sortState[0]))
                    {
                        toast("时间筛选只对「热门」有效");
                        return;
                    }
                    daysState[0] = dc;
                    for (int k = 0; k < rangeChips.length; k++)
                    {
                        styleChip(rangeChips[k], daysCodes[k] == dc);
                    }
                }
            });
            rangeRow.addView(rangeChips[di]);
        }
        styleChip(rangeChips[0], true);
        android.widget.HorizontalScrollView hsRange = new android.widget.HorizontalScrollView(this);
        hsRange.setHorizontalScrollBarEnabled(false);
        hsRange.addView(rangeRow);
        box.addView(hsRange, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final TextView status = tv("Steam 创意工坊（游戏外）：输入关键词搜索 RimWorld 工坊模组，或粘贴 ID/链接后点「查看 / 下载」。", 11, C_MUTED, false);
        status.setPadding(0, dp(6), 0, dp(2));
        box.addView(status);
        final android.widget.ScrollView sv = new android.widget.ScrollView(this);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list, new android.widget.ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));
        final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Steam 创意工坊（游戏外）").setView(box).setNegativeButton("关闭", null).show();

        searchBtn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                final String kw = q.getText().toString().trim();
                if (kw.length() == 0)
                {
                    toast("先输入关键词");
                    return;
                }
                sortState[0] = "trend";
                daysState[0] = 0;
                if (wsDlgSortChips != null)
                {
                    for (int k = 0; k < wsDlgSortChips.length; k++)
                    {
                        styleChip(wsDlgSortChips[k], k == 0);
                    }
                }
                if (wsDlgRangeChips != null)
                {
                    for (int k = 0; k < wsDlgRangeChips.length; k++)
                    {
                        styleChip(wsDlgRangeChips[k], k == 6);
                    }
                }
                status.setText("搜索中…");
                list.removeAllViews();
                new Thread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        final String r = wsWebSearch(kw, 1, sortState[0], "trend".equals(sortState[0]) ? daysState[0] : 0);
                        java.util.List<String> idList = new ArrayList<String>();
                        if (r != null && !r.startsWith("ERR:"))
                        {
                            for (String line : r.split("\n"))
                            {
                                String s = line.trim();
                                if (s.length() == 0)
                                {
                                    continue;
                                }
                                String[] parts = s.split("\t", 2);
                                if (parts.length > 0 && parts[0].length() > 0)
                                {
                                    idList.add(parts[0]);
                                }
                            }
                        }
                        String dr = "";
                        if (!idList.isEmpty())
                        {
                            long[] ids2 = new long[idList.size()];
                            for (int i = 0; i < idList.size(); i++)
                            {
                                try
                                {
                                    ids2[i] = Long.parseLong(idList.get(i));
                                }
                                catch (Exception e)
                                {
                                    ids2[i] = 0L;
                                }
                            }
                            dr = port17.workshop.Bridge.detailsBatch(294100L, ids2);
                        }
                        final String drFinal = dr == null ? "" : dr;
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                if (r == null || r.startsWith("ERR:"))
                                {
                                    status.setText("搜索失败：" + (r == null ? "无响应" : r.substring(4)));
                                    return;
                                }
                                java.util.Map<String, String[]> info = new java.util.HashMap<String, String[]>();
                                for (String dl : drFinal.split("\n"))
                                {
                                    String ds = dl.trim();
                                    if (ds.length() == 0)
                                    {
                                        continue;
                                    }
                                    String[] dp2 = ds.split("\t", -1);
                                    if (dp2.length >= 4)
                                    {
                                        info.put(dp2[0], new String[] { dp2[2], dp2[3], dp2.length >= 6 ? dp2[5] : "", dp2.length >= 7 ? dp2[6] : "", dp2.length >= 8 ? dp2[7] : "" });
                                    }
                                }
                                int n = 0;
                                for (String line : r.split("\n"))
                                {
                                    String s = line.trim();
                                    if (s.length() == 0)
                                    {
                                        continue;
                                    }
                                    String[] parts = s.split("\t", 2);
                                    final String id = parts[0];
                                    String title = parts.length > 1 ? parts[1] : id;
                                    String extra = "";
                                    String[] inf = info.get(id);
                                    if (inf != null)
                                    {
                                        String dts = "";
                                        try
                                        {
                                            long tu2 = Long.parseLong(inf[0]);
                                            if (tu2 > 0)
                                            {
                                                dts = " · 更新 " + new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(tu2 * 1000L));
                                            }
                                        }
                                        catch (Exception ignored2)
                                        {
                                        }
                                        try
                                        {
                                            extra = "\n" + wsSizeText(Long.parseLong(inf[1])) + dts;
                                        }
                                        catch (Exception ignored3)
                                        {
                                            extra = "\n" + dts;
                                        }
                                    }
                                    TextView b = tv(title + "  #" + id + extra, 13, C_TEXT, false);
                                    b.setPadding(dp(8), dp(8), dp(8), dp(8));
                                    b.setBackground(option(false));
                                    b.setOnClickListener(new View.OnClickListener()
                                    {
                                        @Override
                                        public void onClick(View v)
                                        {
                                            q.setText(id);
                                            loadWorkshopDetails(id, status, list);
                                        }
                                    });
                                    list.addView(b);
                                    n++;
                                }
                                status.setText(n > 0 ? ("找到 " + n + " 个结果，点一个查看") : "没有搜索到结果");
                            }
                        });
                    }
                }).start();
            }
        });
        detailBtn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                String id = workshopIdOf(q.getText().toString());
                if (id == null)
                {
                    toast("请输入工坊 ID 或链接");
                    return;
                }
                loadWorkshopDetails(id, status, list);
                q.setText(id);
            }
        });
    }

    private static String workshopIdOf(String s)
    {
        if (s == null)
        {
            return null;
        }
        s = s.trim();
        if (s.length() >= 5 && s.matches("[0-9]+"))
        {
            return s;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("id=([0-9]{5,})").matcher(s);
        if (m.find())
        {
            return m.group(1);
        }
        return null;
    }

    private static String jsonString(String json, String key)
    {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static long jsonLong(String json, String key)
    {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*(-?[0-9]+)").matcher(json);
        if (!m.find())
        {
            return -1;
        }
        try
        {
            return Long.parseLong(m.group(1));
        }
        catch (Exception e)
        {
            return -1;
        }
    }

    private static String wsUnescape(String s)
    {
        if (s == null)
        {
            return "";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length())
            {
                char n = s.charAt(++i);
                if (n == 'n')
                {
                    b.append('\n');
                }
                else if (n == 't')
                {
                    b.append('\t');
                }
                else if (n == 'r')
                {
                    b.append('\r');
                }
                else if (n == '"' || n == '\\' || n == '/')
                {
                    b.append(n);
                }
                else if (n == 'u' && i + 4 < s.length())
                {
                    try
                    {
                        b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                        i += 4;
                    }
                    catch (Exception e)
                    {
                        b.append('\\').append(n);
                    }
                }
                else
                {
                    b.append('\\').append(n);
                }
            }
            else
            {
                b.append(c);
            }
        }
        return b.toString();
    }

    private static String wsSizeText(long bytes)
    {
        if (bytes < 0)
        {
            return "未知";
        }
        if (bytes >= 1048576L)
        {
            return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
        }
        return (bytes / 1024) + " KB";
    }

    private void loadWorkshopDetails(final String id, final TextView status, final LinearLayout list)
    {
        status.setText("读取详情…");
        list.removeAllViews();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final String r = port17.workshop.Bridge.details(294100L, Long.parseLong(id));
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        if (r == null || r.startsWith("ERR:"))
                        {
                            status.setText("读取失败：" + (r == null ? "无响应" : r.substring(4)));
                            return;
                        }
                        String title = jsonString(r, "title");
                        long size = jsonLong(r, "file_size");
                        long updated = jsonLong(r, "time_updated");
                        long cached = jsonLong(r, "hcontent_file");
                        String upd = updated > 0 ? new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(updated * 1000L)) : "未知";
                        StringBuilder sb = new StringBuilder();
                        sb.append(title == null ? ("工坊 " + id) : title).append("  #").append(id).append("\n");
                        sb.append("大小：").append(wsSizeText(size)).append(" · 更新：").append(upd);
                        sb.append(" · 方式：").append(cached > 0 ? "UGC 清单" : "file_url");
                        long subs = jsonLong(r, "subscriptions");
                        long views = jsonLong(r, "views");
                        long fav = jsonLong(r, "favorited");
                        if (subs >= 0 || views >= 0 || fav >= 0)
                        {
                            sb.append("\n订阅 ").append(subs < 0 ? "-" : String.valueOf(subs))
                                .append(" · 浏览 ").append(views < 0 ? "-" : String.valueOf(views))
                                .append(" · 收藏 ").append(fav < 0 ? "-" : String.valueOf(fav));
                        }
                        String sdesc = jsonString(r, "short_description");
                        if (sdesc != null && sdesc.length() > 0)
                        {
                            String sd = wsUnescape(sdesc);
                            if (sd.length() > 300)
                            {
                                sd = sd.substring(0, 300) + "…";
                            }
                            sb.append("\n简介：").append(sd);
                        }
                        status.setText(sb.toString());
                        TextView dl = btnBox("下载并安装 / 更新 #" + id, new View.OnClickListener()
                        {
                            @Override
                            public void onClick(View v)
                            {
                                startWorkshopDownload(id, status);
                            }
                        });
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
                        lp.topMargin = dp(4);
                        list.addView(dl, lp);
                        TextView web = btnBox("在浏览器打开工坊页面", new View.OnClickListener()
                        {
                            @Override
                            public void onClick(View v)
                            {
                                try
                                {
                                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://steamcommunity.com/sharedfiles/filedetails/?id=" + id)));
                                }
                                catch (Throwable e)
                                {
                                    toast("打不开浏览器：" + e.getMessage());
                                }
                            }
                        });
                        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
                        lp2.topMargin = dp(4);
                        list.addView(web, lp2);
                    }
                });
            }
        }).start();
    }

    private void startWorkshopDownload(final String id, final TextView status)
    {
        final File out = new File(game, ".wsdl/" + id);
        wsDeleteTree(out);
        out.mkdirs();
        status.setText("下载中…（可在通知栏看进度）");
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final long[] lastUi = new long[] { 0 };
                port17.workshop.Bridge.download(294100L, Long.parseLong(id), out.getAbsolutePath(), new port17.workshop.WsCallback()
                {
                    @Override
                    public void onState(final String state)
                    {
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                status.setText("状态：" + state);
                            }
                        });
                    }

                    @Override
                    public void onProgress(long written, long total)
                    {
                        long now = System.currentTimeMillis();
                        if (now - lastUi[0] < 400)
                        {
                            return;
                        }
                        lastUi[0] = now;
                        final String txt = "下载中… " + wsSizeText(written) + (total > 0 ? (" / " + wsSizeText(total)) : "");
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                status.setText(txt);
                            }
                        });
                    }

                    @Override
                    public void onLog(final String line)
                    {
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                status.setText(line);
                            }
                        });
                    }

                    @Override
                    public void onDone(final boolean ok, final String message)
                    {
                        runOnUiThread(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                if (!ok)
                                {
                                    wsDeleteTree(out);
                                    status.setText("下载失败：" + message);
                                    return;
                                }
                                File target = workshopFolderFor(id);
                                if (target == null)
                                {
                                    target = new File(game, "Mods/" + id);
                                }
                                installWorkshopFolder(out, target);
                                checkDownloadedPrereqs(target, null);
                                status.setText("已安装到 " + target.getParentFile().getName() + "/" + target.getName() + "（" + message + "）。回到模组页刷新，启用后保存并打开游戏；首次启用时游戏会自动处理程序集。");
                                loadAsync();
                            }
                        });
                    }
                });
            }
        }).start();
    }

    private String readTextFile(File f)
    {
        try
        {
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try
            {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0)
                {
                    out.write(buf, 0, n);
                }
                return new String(out.toByteArray(), "UTF-8");
            }
            finally
            {
                in.close();
            }
        }
        catch (Throwable e)
        {
            return null;
        }
    }

    private File findAboutXml(File dir, int depth)
    {
        if (dir == null || depth > 3 || !dir.isDirectory())
        {
            return null;
        }
        File a = new File(dir, "About/About.xml");
        if (a.isFile())
        {
            return a;
        }
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return null;
        }
        for (int i = 0; i < fs.length; i++)
        {
            if (fs[i].isDirectory())
            {
                File r = findAboutXml(fs[i], depth + 1);
                if (r != null)
                {
                    return r;
                }
            }
        }
        return null;
    }

    private void scanPackageIds(File dir, int depth, java.util.HashSet<String> out)
    {
        if (dir == null || depth > 2 || !dir.isDirectory())
        {
            return;
        }
        File a = new File(dir, "About/About.xml");
        if (a.isFile())
        {
            String x = readTextFile(a);
            String id = ownPackageId(x);
            if (id != null)
            {
                out.add(id.toLowerCase(java.util.Locale.US));
            }
        }
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (int i = 0; i < fs.length; i++)
        {
            if (fs[i].isDirectory())
            {
                scanPackageIds(fs[i], depth + 1, out);
            }
        }
    }

    private void openWorkshopSearch(final String query)
    {
        try
        {
            if (wsOverlay != null && wsOverlay.getVisibility() == View.VISIBLE)
            {
                if (wsQueryBox != null)
                {
                    wsQueryBox.setText(query);
                    workshopSearch(query, 1, false);
                }
                return;
            }
            openWorkshopDialog();
            ui.postDelayed(new Runnable()
            {
                @Override
                public void run()
                {
                    try
                    {
                        if (wsDlgQuery != null && wsDlgSearchBtn != null)
                        {
                            wsDlgQuery.setText(query);
                            wsDlgSearchBtn.performClick();
                        }
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
            }, 350);
        }
        catch (Throwable ignored)
        {
        }
    }

    private void wsDownloadPrereqs(final java.util.List<String> deps)
    {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setMessage("正在工坊查找前置…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final java.util.ArrayList<String[]> found = new java.util.ArrayList<String[]>();
                final java.util.ArrayList<String> notFound = new java.util.ArrayList<String>();
                for (String dep : deps)
                {
                    try
                    {
                        String r = wsWebSearch(dep, 1, "trend", 0);
                        String[] hit = null;
                        if (r != null && !r.startsWith("ERR:"))
                        {
                            for (String line : r.split("\n"))
                            {
                                String s = line.trim();
                                if (s.length() == 0)
                                {
                                    continue;
                                }
                                String[] parts = s.split("\t", 2);
                                if (parts.length > 0 && parts[0].length() > 0)
                                {
                                    hit = new String[] { dep, parts[0], parts.length > 1 ? parts[1] : parts[0] };
                                    break;
                                }
                            }
                        }
                        if (hit != null)
                        {
                            found.add(hit);
                        }
                        else
                        {
                            notFound.add(dep);
                        }
                    }
                    catch (Throwable e)
                    {
                        notFound.add(dep);
                    }
                }
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            pd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        if (found.isEmpty())
                        {
                            toast("工坊没搜到对应的前置");
                            if (!deps.isEmpty())
                            {
                                openWorkshopSearch(deps.get(0));
                            }
                            return;
                        }
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < found.size(); i++)
                        {
                            String[] f = found.get(i);
                            sb.append("· ").append(f[0]).append(" → ").append(f[2]).append(" (#").append(f[1]).append(")\n");
                        }
                        if (!notFound.isEmpty())
                        {
                            sb.append("\n没搜到（可去工坊手动搜）：");
                            for (int i = 0; i < notFound.size(); i++)
                            {
                                sb.append("\n  · ").append(notFound.get(i));
                            }
                            sb.append("\n");
                        }
                        sb.append("\n是否把找到的前置全部加入下载队列？");
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("找到 " + found.size() + " 个前置")
                            .setMessage(sb.toString())
                            .setPositiveButton("加入下载队列", new DialogInterface.OnClickListener()
                            {
                                @Override
                                public void onClick(DialogInterface d, int which)
                                {
                                    for (int i = 0; i < found.size(); i++)
                                    {
                                        String[] f = found.get(i);
                                        wsQueueEnqueue(f[1], f[2]);
                                    }
                                }
                            })
                            .setNegativeButton("取消", null)
                            .show();
                    }
                });
            }
        }).start();
    }

    private boolean copyTreeTo(File src, File dst)
    {
        try
        {
            if (src.isDirectory())
            {
                if (!dst.exists() && !dst.mkdirs())
                {
                    return false;
                }
                File[] cs = src.listFiles();
                if (cs != null)
                {
                    for (int i = 0; i < cs.length; i++)
                    {
                        if (!copyTreeTo(cs[i], new File(dst, cs[i].getName())))
                        {
                            return false;
                        }
                    }
                }
                return true;
            }
            if (src.isFile())
            {
                File par = dst.getParentFile();
                if (par != null)
                {
                    par.mkdirs();
                }
                java.io.FileInputStream in = new java.io.FileInputStream(src);
                java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
                try
                {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0)
                    {
                        out.write(buf, 0, n);
                    }
                }
                finally
                {
                    in.close();
                    out.close();
                }
                return true;
            }
            return true;
        }
        catch (Throwable e)
        {
            return false;
        }
    }

    private void backupInstalledMod(File dst)
    {
        try
        {
            if (dst == null || !dst.isDirectory())
            {
                return;
            }
            File root = new File(game, "ModBackups");
            root.mkdirs();
            String ts = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new java.util.Date());
            File bak = new File(root, dst.getName() + "-" + ts);
            int n = 1;
            while (bak.exists())
            {
                bak = new File(root, dst.getName() + "-" + ts + "-" + (n++));
            }
            if (!copyTreeTo(dst, bak))
            {
                wsDeleteTree(bak);
                return;
            }
            try
            {
                java.io.FileWriter fw = new java.io.FileWriter(new File(bak, "target.txt"));
                fw.write(dst.getAbsolutePath());
                fw.close();
            }
            catch (Throwable ignored)
            {
            }
            File[] all = root.listFiles();
            if (all != null)
            {
                java.util.ArrayList<File> same = new java.util.ArrayList<File>();
                for (int i = 0; i < all.length; i++)
                {
                    if (all[i].isDirectory() && all[i].getName().startsWith(dst.getName() + "-"))
                    {
                        same.add(all[i]);
                    }
                }
                java.util.Collections.sort(same, new java.util.Comparator<File>()
                {
                    @Override
                    public int compare(File a, File b)
                    {
                        return b.getName().compareTo(a.getName());
                    }
                });
                for (int i = 3; i < same.size(); i++)
                {
                    wsDeleteTree(same.get(i));
                }
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private android.graphics.Bitmap loadThemeBackground(boolean landscape)
    {
        try
        {
            String name = getSharedPreferences("launcher", MODE_PRIVATE).getString("theme", "");
            if (name == null || name.length() == 0)
            {
                return null;
            }
            File dir = new File(game, "themes/" + name);
            File f = new File(dir, landscape ? "home_bg_landscape.jpg" : "home_bg_portrait.jpg");
            if (!f.isFile())
            {
                f = new File(dir, landscape ? "home_bg_portrait.jpg" : "home_bg_landscape.jpg");
            }
            if (!f.isFile())
            {
                return null;
            }
            return android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath());
        }
        catch (Throwable e)
        {
            return null;
        }
    }

    private void themeDialog()
    {
        final File root = new File(game, "themes");
        root.mkdirs();
        File[] fs = root.listFiles();
        java.util.ArrayList<String> names = new java.util.ArrayList<String>();
        if (fs != null)
        {
            for (int i = 0; i < fs.length; i++)
            {
                if (fs[i].isDirectory())
                {
                    names.add(fs[i].getName());
                }
            }
        }
        final String[] labels = new String[names.size() + 1];
        labels[0] = "默认（无主题）";
        for (int i = 0; i < names.size(); i++)
        {
            labels[i + 1] = names.get(i);
        }
        final String current = getSharedPreferences("launcher", MODE_PRIVATE).getString("theme", "");
        AlertDialog.Builder ab = new AlertDialog.Builder(this)
            .setTitle("主题（美化包）")
            .setItems(labels, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    String name = which == 0 ? "" : labels[which];
                    getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("theme", name).apply();
                    toast(name.length() == 0 ? "主题：默认" : ("主题：" + name));
                    recreate();
                }
            })
            .setNeutralButton("导入主题 ZIP…", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    try
                    {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.setType("application/zip");
                        startActivityForResult(i, REQ_THEME_ZIP);
                    }
                    catch (Throwable e)
                    {
                        toast("打不开文件选择器：" + e.getMessage());
                    }
                }
            })
            .setNegativeButton("关闭", null);
        if (current != null && current.length() > 0)
        {
            ab.setMessage("当前主题：" + current + "\n把主题 ZIP（根目录含 home_bg_portrait.jpg / home_bg_landscape.jpg）导入后可在这里选择。");
        }
        else
        {
            ab.setMessage("把主题 ZIP（根目录含 home_bg_portrait.jpg / home_bg_landscape.jpg）导入后可在这里选择。");
        }
        ab.show();
    }

    private void importThemeZip(final android.net.Uri uri)
    {
        toast("正在导入主题…");
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                String name = "theme";
                String err = null;
                try
                {
                    String last = uri.getLastPathSegment();
                    if (last != null)
                    {
                        int slash = Math.max(last.lastIndexOf('/'), last.lastIndexOf(':'));
                        if (slash >= 0)
                        {
                            last = last.substring(slash + 1);
                        }
                        if (last.toLowerCase(Locale.US).endsWith(".zip"))
                        {
                            last = last.substring(0, last.length() - 4);
                        }
                        if (last.length() > 0)
                        {
                            name = last;
                        }
                    }
                    name = name.replaceAll("[^A-Za-z0-9_\\-\\u4e00-\\u9fff]", "_");
                    File dir = new File(game, "themes/" + name);
                    wsDeleteTree(dir);
                    dir.mkdirs();
                    InputStream raw = getContentResolver().openInputStream(uri);
                    if (raw == null)
                    {
                        throw new java.io.IOException("无法打开文件");
                    }
                    java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(raw);
                    int n = 0;
                    java.util.zip.ZipEntry e;
                    try
                    {
                        while ((e = zin.getNextEntry()) != null)
                        {
                            String en = e.getName().replace('\\', '/');
                            if (en.startsWith("/") || en.contains("../"))
                            {
                                continue;
                            }
                            File dst = new File(dir, en);
                            if (e.isDirectory() || en.endsWith("/"))
                            {
                                dst.mkdirs();
                                continue;
                            }
                            File par = dst.getParentFile();
                            if (par != null)
                            {
                                par.mkdirs();
                            }
                            OutputStream os = new FileOutputStream(dst);
                            try
                            {
                                byte[] buf = new byte[16384];
                                int r;
                                while ((r = zin.read(buf)) > 0)
                                {
                                    os.write(buf, 0, r);
                                }
                            }
                            finally
                            {
                                os.close();
                            }
                            n++;
                        }
                    }
                    finally
                    {
                        zin.close();
                    }
                    if (n == 0)
                    {
                        throw new java.io.IOException("压缩包里没有文件");
                    }
                    getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("theme", name).apply();
                }
                catch (Throwable e)
                {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String errFinal = err;
                final String themeName = name;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        if (errFinal == null)
                        {
                            toast("主题已导入并应用：" + themeName);
                            recreate();
                        }
                        else
                        {
                            toast("导入主题失败：" + errFinal);
                        }
                    }
                });
            }
        }, "PortThemeImport").start();
    }

    private void modBackupDialog()
    {
        final File root = new File(game, "ModBackups");
        File[] fs = root.listFiles();
        java.util.ArrayList<File> list = new java.util.ArrayList<File>();
        if (fs != null)
        {
            for (int i = 0; i < fs.length; i++)
            {
                if (fs[i].isDirectory() && new File(fs[i], "target.txt").isFile())
                {
                    list.add(fs[i]);
                }
            }
        }
        if (list.isEmpty())
        {
            toast("还没有备份（工坊更新时会自动备份）");
            return;
        }
        java.util.Collections.sort(list, new java.util.Comparator<File>()
        {
            @Override
            public int compare(File a, File b)
            {
                return b.getName().compareTo(a.getName());
            }
        });
        final String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++)
        {
            names[i] = list.get(i).getName();
        }
        new AlertDialog.Builder(this)
            .setTitle("模组备份 / 回滚（" + list.size() + "）")
            .setItems(names, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    final File bak = list.get(which);
                    new AlertDialog.Builder(LauncherActivity.this)
                        .setTitle("回滚到这个备份？")
                        .setMessage("备份：" + bak.getName() + "\n将覆盖当前同名模组目录，存档和其它模组不动。")
                        .setPositiveButton("回滚", new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface d2, int w2)
                            {
                                try
                                {
                                    String tgtPath = readTextFile(new File(bak, "target.txt"));
                                    if (tgtPath == null)
                                    {
                                        return;
                                    }
                                    File tgt = new File(tgtPath.trim());
                                    wsDeleteTree(tgt);
                                    if (copyTreeTo(bak, tgt))
                                    {
                                        new File(tgt, "target.txt").delete();
                                        toast("已回滚：" + bak.getName());
                                        loadAsync();
                                    }
                                    else
                                    {
                                        toast("回滚失败");
                                    }
                                }
                                catch (Throwable e)
                                {
                                    toast("回滚失败：" + e.getMessage());
                                }
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void checkDownloadedPrereqs(final File installed, final String title)
    {
        try
        {
            File about = findAboutXml(installed, 0);
            if (about == null)
            {
                return;
            }
            String xml = readTextFile(about);
            if (xml == null)
            {
                return;
            }
            final String self = ownPackageId(xml);
            java.util.List<String> deps = new java.util.ArrayList<String>();
            collect(xml, DEPS, deps);
            if (deps.isEmpty())
            {
                return;
            }
            java.util.HashSet<String> local = new java.util.HashSet<String>();
            for (Mod m : mods)
            {
                local.add(m.id.toLowerCase(java.util.Locale.US));
            }
            scanPackageIds(new File(game, "Mods"), 0, local);
            final java.util.ArrayList<String> missing = new java.util.ArrayList<String>();
            for (String dep : deps)
            {
                if (dep != null && !dep.equalsIgnoreCase(self)
                    && !isCore(dep)
                    && !local.contains(dep.toLowerCase(java.util.Locale.US))
                    && !missing.contains(dep))
                {
                    missing.add(dep);
                }
            }
            if (missing.isEmpty())
            {
                return;
            }
            final String name = title == null || title.length() == 0 ? (self == null ? "刚下载的模组" : self) : title;
            ui.post(new Runnable()
            {
                @Override
                public void run()
                {
                    try
                    {
                        StringBuilder b = new StringBuilder();
                        b.append("「").append(name).append("」依赖以下前置，本地还没有：\n");
                        for (String id : missing)
                        {
                            b.append("  · ").append(id).append("\n");
                        }
                        b.append("\n是否现在去工坊搜索/下载？");
                        final String first = missing.get(0);
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("缺少前置")
                            .setMessage(b.toString())
                            .setNeutralButton("去工坊搜索", new DialogInterface.OnClickListener()
                            {
                                @Override
                                public void onClick(DialogInterface d, int which)
                                {
                                    openWorkshopSearch(first);
                                }
                            })
                            .setPositiveButton("一键下载前置", new DialogInterface.OnClickListener()
                            {
                                @Override
                                public void onClick(DialogInterface d, int which)
                                {
                                    wsDownloadPrereqs(missing);
                                }
                            })
                            .setNegativeButton("稍后再下", null)
                            .show();
                    }
                    catch (Throwable ignored)
                    {
                    }
                }
            });
        }
        catch (Throwable ignored)
        {
        }
    }

    private void deleteDescTranslations()
    {
        try
        {
            File dir = new File(game, "wsdesc");
            if (dir.isDirectory())
            {
                File[] cs = dir.listFiles();
                if (cs != null)
                {
                    for (File c : cs)
                    {
                        wsDeleteTree(c);
                    }
                }
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private void applyWindowAdapt()
    {
        try
        {
            boolean on = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("winAdapt", true);
            File a = new File(game, "PortWindowing.dll");
            File b = new File(game, "PortWindowing.dll.off");
            if (on)
            {
                if (!a.exists() && b.exists())
                {
                    b.renameTo(a);
                }
            }
            else if (a.exists())
            {
                if (b.exists())
                {
                    b.delete();
                }
                a.renameTo(b);
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private void maybePromptWindowAdapt()
    {
        try
        {
            int[] p = versionParts(gameVersion());
            if (p == null || p[0] != 1 || p[1] != 7 || p[2] < 5028)
            {
                applyWindowAdapt();
                return;
            }
            SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
            if (sp.getBoolean("winAdaptAskDone", false))
            {
                applyWindowAdapt();
                return;
            }
            new AlertDialog.Builder(this)
                .setTitle("全屏窗口适配（1.7.5028+）")
                .setMessage("检测到游戏版本 " + gameVersion() + "：1.7.5028 起需要 PortWindowing 窗口适配层，才能正常全屏显示与切后台恢复。\n\n是否启用？")
                .setNegativeButton("暂不启用", new DialogInterface.OnClickListener()
                {
                    @Override
                    public void onClick(DialogInterface d, int w)
                    {
                        sp.edit().putBoolean("winAdapt", false).putBoolean("winAdaptAskDone", true).apply();
                        applyWindowAdapt();
                    }
                })
                .setPositiveButton("启用", new DialogInterface.OnClickListener()
                {
                    @Override
                    public void onClick(DialogInterface d, int w)
                    {
                        sp.edit().putBoolean("winAdapt", true).putBoolean("winAdaptAskDone", true).apply();
                        applyWindowAdapt();
                    }
                })
                .show();
        }
        catch (Throwable ignored)
        {
        }
    }

    private void cleanWorkshopTemp()
    {
        try
        {
            File wsdl = new File(game, ".wsdl");
            if (wsdl.isDirectory())
            {
                File[] cs = wsdl.listFiles();
                if (cs != null)
                {
                    for (File c : cs)
                    {
                        wsDeleteTree(c);
                    }
                }
                wsdl.delete();
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private static void wsDeleteTree(File f)
    {
        if (f == null || !f.exists())
        {
            return;
        }
        if (f.isDirectory())
        {
            File[] cs = f.listFiles();
            if (cs != null)
            {
                for (File c : cs)
                {
                    wsDeleteTree(c);
                }
            }
        }
        f.delete();
    }

    private void installWorkshopFolder(File src, File dst)
    {
        try
        {
            backupInstalledMod(dst);
            wsDeleteTree(dst);
            if (!moveTree(src, dst))
            {
                toast("移动下载文件失败");
            }
        }
        catch (Throwable e)
        {
            toast("安装失败：" + e.getMessage());
        }
    }

    private static boolean moveTree(File src, File dst)
    {
        if (src.isDirectory())
        {
            if (!dst.exists() && !dst.mkdirs())
            {
                return false;
            }
            File[] cs = src.listFiles();
            if (cs != null)
            {
                for (File c : cs)
                {
                    if (!moveTree(c, new File(dst, c.getName())))
                    {
                        return false;
                    }
                }
            }
            src.delete();
            return true;
        }
        if (src.isFile())
        {
            if (!src.renameTo(dst))
            {
                try
                {
                    java.io.InputStream in = new java.io.FileInputStream(src);
                    java.io.OutputStream os = new java.io.FileOutputStream(dst);
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0)
                    {
                        os.write(buf, 0, n);
                    }
                    in.close();
                    os.close();
                    src.delete();
                }
                catch (Exception e)
                {
                    return false;
                }
            }
        }
        return true;
    }

    private void showWsNoticeDialog()
    {
        if (wsUpdateNames.length() == 0)
        {
            openWorkshop();
            return;
        }
        String names = wsUpdateNames;
        if (names.length() > 1500)
        {
            names = names.substring(0, 1500) + "…";
        }
        new AlertDialog.Builder(this)
            .setTitle("Steam 创意工坊更新")
            .setMessage("这些模组在创意工坊里有新版本：\n\n" + names + "\n\n点「打开工坊」会启动游戏并自动弹出工坊窗口（已勾好这些模组）。")
            .setNegativeButton("关闭", null)
            .setPositiveButton("打开工坊", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    openWorkshop();
                }
            })
            .show();
    }

    private void openWorkshop()
    {
        if (!write(new File(game, "openworkshop.txt"), "1"))
        {
            toast("写入启动标记失败");
            return;
        }
        toast("正在打开游戏，创意工坊将在主菜单弹出…");
        startGame();
    }

    // ---- 工坊模组更新（游戏外，用内置的 Steam 工坊栈） ----

    private void checkWorkshopUpdates()
    {
        final List<String> ids = new ArrayList<String>();
        final java.util.Map<String, File> folders = new java.util.HashMap<String, File>();
        for (Mod m : mods)
        {
            if (m.dir == null || !m.present)
            {
                continue;
            }
            String wid = workshopIdOfFolder(m.dir);
            if (wid == null)
            {
                continue;
            }
            if (!folders.containsKey(wid) || m.dir.getName().equals(wid))
            {
                folders.put(wid, m.dir);
            }
            if (!ids.contains(wid))
            {
                ids.add(wid);
            }
        }
        if (ids.isEmpty())
        {
            toast("没有从 Steam 创意工坊下载的模组");
            return;
        }
        toast("正在检查 " + ids.size() + " 个工坊模组…");
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                long[] arr = new long[ids.size()];
                for (int i = 0; i < ids.size(); i++)
                {
                    arr[i] = Long.parseLong(ids.get(i));
                }
                final String r = port17.workshop.Bridge.detailsBatch(294100L, arr);
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        if (r == null || r.startsWith("ERR:"))
                        {
                            toast("检查失败：" + (r == null ? "无响应" : r.substring(4)));
                            return;
                        }
                        final List<String[]> ups = new ArrayList<String[]>();
                        int checked = 0;
                        for (String line : r.split("\n"))
                        {
                            String s = line.trim();
                            if (s.length() == 0)
                            {
                                continue;
                            }
                            String[] p = s.split("\t", -1);
                            if (p.length < 3)
                            {
                                continue;
                            }
                            String id = p[0], title = p[1], tu = p[2];
                            File info = new File(game, ".wsinfo/" + id + ".txt");
                            String oldTu = info.isFile() ? read(info).trim() : "";
                            if (oldTu.length() == 0)
                            {
                                write(info, tu);
                                oldTu = tu;
                            }
                            checked++;
                            if (!oldTu.equals(tu))
                            {
                                File target = folders.get(id);
                                ups.add(new String[] { id, title, tu, target == null ? ("Mods/" + id) : target.getAbsolutePath() });
                            }
                        }
                        if (ups.isEmpty())
                        {
                            toast("检查了 " + checked + " 个工坊模组：都是最新的");
                            return;
                        }
                        showWorkshopUpdates(ups);
                    }
                });
            }
        }).start();
    }

    private void showWorkshopUpdates(final List<String[]> ups)
    {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(4));
        final EditText q = new EditText(this);
        q.setHint("搜索要更新的模组…");
        q.setSingleLine(true);
        q.setTextSize(13);
        q.setTextColor(C_TEXT);
        q.setHintTextColor(0xFF6A7480);
        q.setBackground(frame(C_CARD2, C_LINE, 4, false));
        q.setPadding(dp(10), 0, dp(10), 0);
        box.addView(q, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
        slp.topMargin = dp(6);
        box.addView(sc, slp);
        final AlertDialog[] dlgH = new AlertDialog[1];
        final Runnable rebuild = new Runnable()
        {
            @Override
            public void run()
            {
                list.removeAllViews();
                String kw = q.getText().toString().trim().toLowerCase(Locale.US);
                int n = 0;
                for (int i = 0; i < ups.size(); i++)
                {
                    final String[] u = ups.get(i);
                    String title = u.length > 1 ? u[1] : u[0];
                    if (kw.length() > 0 && !(title.toLowerCase(Locale.US).contains(kw) || u[0].contains(kw)))
                    {
                        continue;
                    }
                    TextView row = tv(title + "  #" + u[0], 13, C_TEXT, false);
                    row.setPadding(dp(8), dp(8), dp(8), dp(8));
                    row.setBackground(option(false));
                    row.setOnClickListener(new View.OnClickListener()
                    {
                        @Override
                        public void onClick(View v)
                        {
                            final List<String[]> one = new ArrayList<String[]>();
                            one.add(u);
                            if (dlgH[0] != null)
                            {
                                dlgH[0].dismiss();
                            }
                            startWorkshopUpdates(one);
                        }
                    });
                    list.addView(row);
                    n++;
                }
                if (n == 0)
                {
                    list.addView(tv("没有匹配的模组", 12, C_MUTED, false));
                }
            }
        };
        q.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c)
            {
                rebuild.run();
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        LinearLayout brow = row();
        brow.setPadding(0, dp(6), 0, 0);
        brow.addView(btnBox("关闭界面", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (dlgH[0] != null)
                {
                    dlgH[0].dismiss();
                }
            }
        }), new LinearLayout.LayoutParams(0, dp(40), 1f));
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        b2.leftMargin = dp(6);
        brow.addView(btnPrimary("更新所有模组", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                new AlertDialog.Builder(LauncherActivity.this)
                    .setTitle("确定要更新这些模组吗？")
                    .setMessage("在新版本中，作者可能对模组本身做了别样的修改，可能会对你现在游玩游戏会有一些影响。\n\n共 " + ups.size() + " 个可更新模组。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("继续更新", new DialogInterface.OnClickListener()
                    {
                        @Override
                        public void onClick(DialogInterface d, int w)
                        {
                            if (dlgH[0] != null)
                            {
                                dlgH[0].dismiss();
                            }
                            startWorkshopUpdates(ups);
                        }
                    })
                    .show();
            }
        }), b2);
        box.addView(brow);
        box.addView(tv("点一个模组可直接更新它；更新会从工坊下载并替换原文件夹。", 11, C_MUTED, false));
        dlgH[0] = new AlertDialog.Builder(this).setTitle("工坊模组更新（" + ups.size() + "）").setView(box).create();
        dlgH[0].show();
        rebuild.run();
    }

    private void startWorkshopUpdates(final List<String[]> ups)
    {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setTitle("正在更新工坊模组");
        pd.setMessage("准备…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final StringBuilder fails = new StringBuilder();
                int okc = 0;
                for (int k = 0; k < ups.size(); k++)
                {
                    final String id = ups.get(k)[0];
                    final String title = ups.get(k)[1];
                    final String tu = ups.get(k)[2];
                    final String targetPath = ups.get(k).length > 3 ? ups.get(k)[3] : ("Mods/" + id);
                    final File out = new File(game, ".wsdl/" + id);
                    wsDeleteTree(out);
                    out.mkdirs();
                    final boolean[] okFlag = new boolean[] { false };
                    port17.workshop.Bridge.download(294100L, Long.parseLong(id), out.getAbsolutePath(), new port17.workshop.WsCallback()
                    {
                        @Override
                        public void onState(final String state)
                        {
                            runOnUiThread(new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    pd.setMessage(title + "\n状态：" + state);
                                }
                            });
                        }

                        @Override
                        public void onProgress(final long written, final long total)
                        {
                            runOnUiThread(new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    pd.setMessage(title + "\n下载中… " + wsSizeText(written) + (total > 0 ? (" / " + wsSizeText(total)) : ""));
                                }
                            });
                        }

                        @Override
                        public void onLog(String line)
                        {
                        }

                        @Override
                        public void onDone(boolean ok, String message)
                        {
                            okFlag[0] = ok;
                            if (ok)
                            {
                                File tgt = new File(targetPath);
                                if (!tgt.isAbsolute())
                                {
                                    tgt = new File(game, targetPath);
                                }
                                installWorkshopFolder(out, tgt);
                                checkDownloadedPrereqs(tgt, title);
                                write(new File(game, ".wsinfo/" + id + ".txt"), tu);
                            }
                            else
                            {
                                wsDeleteTree(out);
                                fails.append(title).append("：").append(message).append("\n");
                            }
                        }
                    });
                    if (okFlag[0])
                    {
                        okc++;
                    }
                }
                final int okCount = okc;
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            pd.dismiss();
                        }
                        catch (Throwable ignored)
                        {
                        }
                        loadAsync();
                        toast("工坊更新完成：" + okCount + "/" + ups.size() + (fails.length() > 0 ? ("（失败：\n" + fails.toString() + "）") : ""));
                    }
                });
            }
        }).start();
    }

    // ---- import from a folder (one mod, or a folder that holds several mods) ----

    private void pickModFolder()
    {
        try
        {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            startActivityForResult(intent, REQ_MOD_TREE);
        }
        catch (Exception e)
        {
            toast("打不开文件夹选择器：" + e.getMessage());
        }
    }

    private void importModTree(final Uri tree)
    {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setTitle("正在从文件夹导入模组");
        pd.setMessage("正在复制文件夹…");
        pd.setCancelable(false);
        pd.show();
        importPd = pd;
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final StringBuilder report = new StringBuilder();
                int[] counts = new int[3];
                File tmpRoot = new File(ext, ".import-tree-" + System.currentTimeMillis());
                try
                {
                    tmpRoot.mkdirs();
                    setImportProgress("正在复制文件夹…");
                    copyDocChildren(tree, android.provider.DocumentsContract.getTreeDocumentId(tree), tmpRoot);
                    setImportProgress("正在查找模组…");
                    List<File> roots = new ArrayList<File>();
                    findModRoots(tmpRoot, roots, 0);
                    File modsDir = new File(game, "Mods");
                    if (!modsDir.isDirectory())
                    {
                        modsDir.mkdirs();
                    }
                    for (int ri = 0; ri < roots.size(); ri++)
                    {
                        File r = roots.get(ri);
                        String name = r.equals(tmpRoot) ? treeRootName(tree) : r.getName();
                        name = safeFolderName(name);
                        if (name.length() == 0)
                        {
                            name = "imported-mod";
                        }
                        File target = new File(modsDir, name);
                        boolean existed = target.isDirectory();
                        if (existed)
                        {
                            deleteTree(target);
                        }
                        setImportProgress("正在导入 " + (ri + 1) + " / " + roots.size() + "：" + name + " …");
                        if (copyTreeLocal(r, target))
                        {
                            if (existed)
                            {
                                counts[1]++;
                                setImportProgress("已更新 " + (ri + 1) + " / " + roots.size() + "：" + name);
                            }
                            else
                            {
                                counts[0]++;
                                setImportProgress("已导入 " + (ri + 1) + " / " + roots.size() + "：" + name);
                            }
                        }
                        else
                        {
                            counts[2]++;
                            report.append("\n").append(name).append("：复制失败");
                        }
                    }
                    if (roots.isEmpty())
                    {
                        counts[2]++;
                        report.append("\n没找到模组（需要 About/About.xml）");
                    }
                }
                catch (Exception e)
                {
                    counts[2]++;
                    report.append("\n").append(e.getMessage());
                }
                deleteTree(tmpRoot);
                final int okf = counts[0], updf = counts[1], failf = counts[2];
                final String msgs = report.toString();
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        try
                        {
                            if (importPd != null)
                            {
                                importPd.dismiss();
                            }
                        }
                        catch (Throwable ignored)
                        {
                        }
                        importPd = null;
                        String s = "从文件夹导入：新增 " + okf + "，更新 " + updf + "，失败 " + failf
                            + "\n\n新模组在「未启用」里，去勾上再「保存并打开游戏」。" + msgs;
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("导入模组（文件夹）")
                            .setMessage(s)
                            .setPositiveButton("好", null)
                            .show();
                        if (dirty && !order.isEmpty())
                        {
                            keepOrderOnLoad = new ArrayList<String>(order);
                            keepDirtyOnLoad = true;
                        }
                        if (okf + updf > 0)
                        {
                            loadAsync();
                        }
                    }
                });
            }
        }, "mod-tree-import").start();
    }

    private String treeRootName(Uri tree)
    {
        String s = tree.getLastPathSegment();
        if (s != null)
        {
            int c = s.lastIndexOf(':');
            if (c >= 0)
            {
                s = s.substring(c + 1);
            }
            int sl = s.lastIndexOf('/');
            if (sl >= 0)
            {
                s = s.substring(sl + 1);
            }
        }
        return s == null ? "" : s;
    }

    private void copyDocChildren(Uri tree, String parentId, File dest)
    {
        android.database.Cursor c = null;
        try
        {
            Uri children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
            c = getContentResolver().query(children,
                new String[] { android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE },
                null, null, null);
            if (c == null)
            {
                return;
            }
            while (c.moveToNext())
            {
                String id = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (name == null || name.length() == 0 || name.equals(".") || name.equals(".."))
                {
                    continue;
                }
                File f = new File(dest, name);
                if (android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(mime))
                {
                    f.mkdirs();
                    copyDocChildren(tree, id, f);
                }
                else
                {
                    InputStream in = null;
                    OutputStream os = null;
                    try
                    {
                        Uri d = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id);
                        in = getContentResolver().openInputStream(d);
                        if (in == null)
                        {
                            continue;
                        }
                        os = new FileOutputStream(f);
                        byte[] buf = new byte[16384];
                        int r;
                        while ((r = in.read(buf)) > 0)
                        {
                            os.write(buf, 0, r);
                        }
                    }
                    catch (Exception ignored)
                    {
                    }
                    finally
                    {
                        try
                        {
                            if (in != null)
                            {
                                in.close();
                            }
                        }
                        catch (Exception ignored)
                        {
                        }
                        try
                        {
                            if (os != null)
                            {
                                os.close();
                            }
                        }
                        catch (Exception ignored)
                        {
                        }
                    }
                }
            }
        }
        catch (Exception ignored)
        {
        }
        finally
        {
            if (c != null)
            {
                try
                {
                    c.close();
                }
                catch (Exception ignored)
                {
                }
            }
        }
    }

    private void findModRoots(File dir, List<File> out, int depth)
    {
        if (dir == null || depth > 6 || !dir.isDirectory())
        {
            return;
        }
        File about = new File(dir, "About/About.xml");
        if (!about.isFile())
        {
            about = new File(dir, "About/about.xml");
        }
        if (about.isFile())
        {
            out.add(dir);
            return;
        }
        File[] cs = dir.listFiles();
        if (cs != null)
        {
            for (File c : cs)
            {
                if (c.isDirectory() && !c.getName().startsWith("."))
                {
                    findModRoots(c, out, depth + 1);
                }
            }
        }
    }

    private boolean copyTreeLocal(File src, File dst)
    {
        if (src.isDirectory())
        {
            if (!dst.isDirectory() && !dst.mkdirs())
            {
                return false;
            }
            File[] cs = src.listFiles();
            if (cs != null)
            {
                for (File c : cs)
                {
                    if (!copyTreeLocal(c, new File(dst, c.getName())))
                    {
                        return false;
                    }
                }
            }
            return true;
        }
        try
        {
            InputStream in = new FileInputStream(src);
            OutputStream os = new FileOutputStream(dst);
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0)
            {
                os.write(buf, 0, r);
            }
            in.close();
            os.close();
            return true;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    private interface AiCb
    {
        void ok(String content);
    }

    private View buildAi()
    {
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        aiBatch = sp.getInt("aiBatch", 25);
        aiThink = sp.getString("aiThink", "medium");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(10), dp(14), 0);
        LinearLayout ahead = row();
        ahead.addView(tv("AI", 16, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView aiSetBtn = btnTab("设置", false, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                showPageSettings();
            }
        });
        aiSetBtn.setMinWidth(dp(58));
        aiSetBtn.setGravity(Gravity.CENTER);
        ahead.addView(aiSetBtn);
        root.addView(ahead);
        LinearLayout tabs = row();
        tabs.setPadding(0, dp(8), 0, 0);
        String[] names = { "智能汉化", "译文编辑", "红字排错", "AI 排序" };
        aiTabs = new TextView[4];
        aiPages = new View[4];
        for (int i = 0; i < 4; i++)
        {
            final int idx = i;
            aiTabs[i] = btnTab(names[i], false, new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    aiSwitchTab(idx);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(40), 1f);
            p.setMargins(dp(2), 0, dp(2), 0);
            tabs.addView(aiTabs[i], p);
        }
        root.addView(tabs);
        FrameLayout box = new FrameLayout(this);
        aiPages[0] = aiPageTranslate();
        aiPages[1] = aiPageEdit();
        aiPages[2] = aiPageErrors();
        aiPages[3] = aiPageSort();
        for (View p : aiPages)
        {
            box.addView(p);
        }
        root.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        aiSwitchTab(Math.max(0, Math.min(3, aiTabIndex)));
        LinearLayout recRow = new LinearLayout(this);
        recRow.setPadding(dp(12), dp(4), dp(12), dp(8));
        recRow.addView(btnSmall("AI 记录…（game/ai-records）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiRecordsDialog(false);
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        root.addView(recRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private void aiSwitchTab(int i)
    {
        aiTabIndex = i;
        if (aiPages != null)
        {
            for (int k = 0; k < aiPages.length; k++)
            {
                if (aiPages[k] != null)
                {
                    aiPages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
                }
            }
        }
        if (aiTabs != null)
        {
            for (int k = 0; k < aiTabs.length; k++)
            {
                if (aiTabs[k] != null)
                {
                    styleTab(aiTabs[k], k == i);
                }
            }
        }
    }

    private View aiPageTranslate()
    {
        SharedPreferences sp = getSharedPreferences("launcher", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(10), dp(2), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(tv("可选功能：不配接口也能用启动器的其它功能；Key 只存在这台手机里。", 11, C_MUTED, false));

        LinearLayout cfg = card();
        cfg.addView(tv("接口设置", 13, C_GOLD, true));
        LinearLayout presets = row();
        presets.setPadding(0, dp(6), 0, 0);
        TextView p1 = chip("深度求索", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setAiPreset("https://api.deepseek.com/v1/chat/completions", "deepseek-flash");
            }
        });
        TextView p2 = chip("硅基流动", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setAiPreset("https://api.siliconflow.cn/v1/chat/completions", "deepseek-ai/DeepSeek-V3");
            }
        });
        TextView p3 = chip("OpenAI", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setAiPreset("https://api.openai.com/v1/chat/completions", "gpt-6.3-astra");
            }
        });
        TextView p4 = chip("Claude", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setAiPreset("https://api.anthropic.com/v1/messages", "claude-opus-5-6");
            }
        });
        TextView p5 = chip("通用接口", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                setAiPreset("https://", "");
            }
        });
        presets.addView(p1, btnSmallWeight());
        presets.addView(p2, btnSmallWeight());
        presets.addView(p3, btnSmallWeight());
        presets.addView(p4, btnSmallWeight());
        presets.addView(p5, btnSmallWeight());
        cfg.addView(presets);
        aiUrlBox = aiField(sp.getString("aiUrl", "https://api.deepseek.com/v1/chat/completions"), "接口地址（…/chat/completions）");
        cfg.addView(aiUrlBox, aiFieldLp());
        aiModelBox = aiField(sp.getString("aiModel", "deepseek-flash"), "模型名（如 deepseek-flash）");
        LinearLayout mrow = row();
        mrow.addView(aiModelBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mrow.addView(btnSmall("选模型", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiPickModel();
            }
        }), new LinearLayout.LayoutParams(dp(66), dp(36)));
        cfg.addView(mrow, aiFieldLp());
        aiKeyBox = aiField(sp.getString("aiKey", ""), "API Key");
        aiKeyBox.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        cfg.addView(aiKeyBox, aiFieldLp());
        LinearLayout cbtn = row();
        cbtn.setPadding(0, dp(6), 0, 0);
        cbtn.addView(btnBox("保存配置", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                saveAiConfig();
            }
        }), btnWeight());
        cbtn.addView(btnBox("测试连接", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiTest();
            }
        }), btnWeight());
        cfg.addView(cbtn);

        cfg.addView(tv("思考强度（部分接口不支持该参数）", 11, C_MUTED, false));
        LinearLayout thinks = row();
        thinks.setPadding(0, dp(4), 0, 0);
        aiThinkChips = new TextView[3];
        final String[] thinkVals = { "low", "medium", "high" };
        final String[] thinkNames = { "低", "中", "高" };
        for (int i = 0; i < 3; i++)
        {
            final String v = thinkVals[i];
            aiThinkChips[i] = chip(thinkNames[i], new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    aiThink = v;
                    styleAiChips();
                    saveAiConfig();
                }
            });
            thinks.addView(aiThinkChips[i], btnSmallWeight());
        }
        cfg.addView(thinks);

        cfg.addView(tv("每批条数（汉化用）", 11, C_MUTED, false));
        LinearLayout batches = row();
        batches.setPadding(0, dp(4), 0, 0);
        aiBatchChips = new TextView[3];
        final int[] batchVals = { 15, 25, 40 };
        for (int i = 0; i < 3; i++)
        {
            final int v = batchVals[i];
            aiBatchChips[i] = chip(v + " 条", new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    aiBatch = v;
                    styleAiChips();
                    saveAiConfig();
                }
            });
            batches.addView(aiBatchChips[i], btnSmallWeight());
        }
        cfg.addView(batches);
        body.addView(cfg);

        aiStatus = tv("", 11, C_MUTED, false);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stp.topMargin = dp(4);
        body.addView(aiStatus, stp);

        LinearLayout trCard = card();
        trCard.addView(tv("智能汉化", 13, C_GOLD, true));
        trCard.addView(tv("扫描模组缺的简中词条 → AI 分批翻译 → 写回该模组的 Languages/ChineseSimplified/Port17_AI_*.xml（进游戏生效）", 11, C_MUTED, false));
        LinearLayout trRow = row();
        trRow.setPadding(0, dp(8), 0, 0);
        trRow.addView(btnBox("扫描缺失", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiScanMissing();
            }
        }), btnWeight());
        trRow.addView(btnBox("开始汉化", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiTranslateAll();
            }
        }), btnWeight());
        trRow.addView(btnBox("清除译文", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiConfirmClear();
            }
        }), btnWeight());
        trCard.addView(trRow);
        aiTransStatus = tv("", 11, C_MUTED, false);
        LinearLayout.LayoutParams tsp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tsp.topMargin = dp(4);
        trCard.addView(aiTransStatus, tsp);
        body.addView(trCard);
        return scroll;
    }

    private View aiPageErrors()
    {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(10), dp(2), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(tv("读 Logs/Player.log 与 Port17.log 的尾部，让 AI 找红字原因（接口在「智能汉化」页设置）。", 11, C_MUTED, false));
        LinearLayout err = card();
        err.addView(tv("红字排错", 13, C_GOLD, true));
        LinearLayout errModes = row();
        errModes.setPadding(0, dp(6), 0, 0);
        aiErrChips = new TextView[2];
        final String[] modeVals = { "advice", "edit" };
        final String[] modeNames = { "只给建议", "直接修改" };
        for (int i = 0; i < 2; i++)
        {
            final String v = modeVals[i];
            aiErrChips[i] = chip(modeNames[i], new View.OnClickListener()
            {
                @Override
                public void onClick(View view)
                {
                    aiErrMode = v;
                    styleAiChips();
                }
            });
            errModes.addView(aiErrChips[i], btnWeight());
        }
        err.addView(errModes);
        TextView errGo = btnPrimary("分析最近日志", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiAnalyzeLog();
            }
        });
        LinearLayout.LayoutParams egp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        egp.topMargin = dp(8);
        err.addView(errGo, egp);
        TextView errOff = btnBox("离线归因（不用 AI）", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiOfflineScan();
            }
        });
        LinearLayout.LayoutParams ogp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        ogp.topMargin = dp(6);
        err.addView(errOff, ogp);
        body.addView(err);
        return scroll;
    }

    private View aiPageSort()
    {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(10), dp(2), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(tv("把已启用模组和依赖声明交给 AI，请它给加载顺序（写入草稿）。", 11, C_MUTED, false));
        LinearLayout sortCard = card();
        sortCard.addView(tv("AI 排序", 13, C_GOLD, true));
        TextView sortGo = btnPrimary("让 AI 排序", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                aiSortRequest();
            }
        });
        LinearLayout.LayoutParams sgp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        sgp.topMargin = dp(8);
        sortCard.addView(sortGo, sgp);
        body.addView(sortCard);
        return scroll;
    }

    private View aiPageEdit()
    {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(10), dp(2), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(tv("手动修改 / 撤回已生成译文、重译单条与维护术语词典", 11, C_MUTED, false));

        LinearLayout top = card();
        LinearLayout head = row();
        head.addView(tv("译文精修与术语", 14, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        trTermsBtn = pillText("术语词典 (0)", C_CARD2, C_GOLD, C_LINE2, 12);
        trTermsBtn.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                trOpenTerms();
            }
        });
        head.addView(trTermsBtn);
        top.addView(head);
        trStats = tv("", 11, C_MUTED, false);
        top.addView(trStats);
        LinearLayout frow = row();
        frow.setPadding(0, dp(6), 0, 0);
        LinearLayout fcol = new LinearLayout(this);
        fcol.setOrientation(LinearLayout.VERTICAL);
        fcol.addView(tv("筛选模组", 12, C_TEXT, false));
        trFilterText = tv("", 11, C_MUTED, false);
        fcol.addView(trFilterText);
        frow.addView(fcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        frow.addView(btnSmall("选定模组", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                trPickMod();
            }
        }), new LinearLayout.LayoutParams(dp(78), dp(34)));
        top.addView(frow);
        trSearch = new EditText(this);
        trSearch.setHint("搜 Key / 中文译文 / 英文原文 / 模组名，多个词用空格分隔");
        trSearch.setSingleLine(true);
        trSearch.setTextSize(13);
        trSearch.setTextColor(C_TEXT);
        trSearch.setHintTextColor(0xFF6A7480);
        trSearch.setBackground(frame(C_CARD2, C_LINE, 4, false));
        trSearch.setPadding(dp(10), 0, dp(10), 0);
        trSearch.setText(trQuery);
        trSearch.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a2, int b2, int c2)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a2, int b2, int c2)
            {
                trQuery = s.toString().trim();
                renderTrList();
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        tlp.topMargin = dp(6);
        top.addView(trSearch, tlp);
        LinearLayout brow = row();
        brow.setPadding(0, dp(6), 0, 0);
        brow.addView(btnSmall("检索词条", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                renderTrList();
            }
        }), btnSmallWeight());
        brow.addView(btnSmall("清空", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (trSearch != null)
                {
                    trSearch.setText("");
                }
                trQuery = "";
                trModFilter = null;
                renderTrList();
            }
        }), btnSmallWeight());
        brow.addView(btnSmall("+ 手动词条", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                trAddManual();
            }
        }), btnSmallWeight());
        top.addView(brow);
        trTermsLine = tv("", 11, C_MUTED, false);
        LinearLayout.LayoutParams tllp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tllp.topMargin = dp(4);
        top.addView(trTermsLine, tllp);
        body.addView(top);

        LinearLayout listCard = card();
        LinearLayout lrow = row();
        trCount = tv("匹配词条 (0)", 13, C_GOLD, true);
        lrow.addView(trCount, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lrow.addView(btnSmall("刷新", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                loadTrAll();
                renderTrList();
            }
        }), new LinearLayout.LayoutParams(dp(64), dp(34)));
        listCard.addView(lrow);
        trListBox = new LinearLayout(this);
        trListBox.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(trListBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(listCard);

        loadTrAll();
        renderTrList();
        return scroll;
    }

    private static final class TrRow
    {
        File file;
        String key;
        String zh;
        String mod;
        String rel;
    }

    private List<String[]> trTerms()
    {
        List<String[]> out = new ArrayList<String[]>();
        try
        {
            File f = new File(ext, "ai-terms.txt");
            if (f.isFile())
            {
                for (String l : read(f).split("\n"))
                {
                    String s = l.trim();
                    int eq = s.indexOf('=');
                    if (eq > 0)
                    {
                        out.add(new String[] { s.substring(0, eq).trim(), s.substring(eq + 1).trim() });
                    }
                }
            }
        }
        catch (Exception ignored)
        {
        }
        return out;
    }

    private String termsPrompt()
    {
        List<String[]> t = trTerms();
        if (t.isEmpty())
        {
            return "";
        }
        StringBuilder b = new StringBuilder("\n\n术语（必须照用）：\n");
        for (String[] x : t)
        {
            b.append(x[0]).append(" = ").append(x[1]).append("\n");
        }
        return b.toString();
    }

    private void loadTrAll()
    {
        trAll = new ArrayList<TrRow>();
        for (File f : aiTranslationFiles())
        {
            String p = f.getAbsolutePath().replace('\\', '/');
            String mod = "";
            String rel = "";
            int mi = p.indexOf("/Mods/");
            if (mi >= 0)
            {
                String r = p.substring(mi + 6);
                int sl = r.indexOf('/');
                mod = sl >= 0 ? r.substring(0, sl) : r;
                int li = r.indexOf("/Languages/");
                if (li >= 0)
                {
                    String q = r.substring(li + 11);
                    int sl2 = q.indexOf('/');
                    q = sl2 >= 0 ? q.substring(sl2 + 1) : q;
                    int sl3 = q.lastIndexOf('/');
                    rel = sl3 >= 0 ? q.substring(0, sl3) : q;
                }
            }
            for (String[] e : parseLangXml(read(f)))
            {
                TrRow row = new TrRow();
                row.file = f;
                row.key = e[0];
                row.zh = unesc(e[1]);
                row.mod = mod;
                row.rel = rel;
                trAll.add(row);
            }
        }
    }

    private List<TrRow> trFiltered()
    {
        List<TrRow> out = new ArrayList<TrRow>();
        String q = trQuery == null ? "" : trQuery.toLowerCase(Locale.US).trim();
        String[] words = q.length() == 0 ? new String[0] : q.split("\\s+");
        for (TrRow r : trAll)
        {
            if (trModFilter != null && !trModFilter.equals(r.mod))
            {
                continue;
            }
            boolean ok = true;
            for (String w : words)
            {
                if (w.length() == 0)
                {
                    continue;
                }
                if (!(r.key.toLowerCase(Locale.US).contains(w) || r.zh.toLowerCase(Locale.US).contains(w)
                    || r.mod.toLowerCase(Locale.US).contains(w)))
                {
                    ok = false;
                    break;
                }
            }
            if (ok)
            {
                out.add(r);
            }
        }
        return out;
    }

    private void renderTrList()
    {
        if (trListBox == null)
        {
            return;
        }
        trListBox.removeAllViews();
        List<TrRow> list = trFiltered();
        List<String> modNames = new ArrayList<String>();
        for (TrRow r : trAll)
        {
            if (!modNames.contains(r.mod))
            {
                modNames.add(r.mod);
            }
        }
        if (trCount != null)
        {
            trCount.setText("匹配词条 (" + list.size() + ")");
        }
        if (trStats != null)
        {
            trStats.setText("已找到 " + trAll.size() + " 条 · 跨模组 " + modNames.size() + " 个 · 仅 AI 补充");
        }
        if (trFilterText != null)
        {
            trFilterText.setText(trModFilter == null ? ("跨模组检索（全部 Port17_AI_*.xml，可选定单模组）") : ("只查看：" + trModFilter));
        }
        if (trTermsBtn != null)
        {
            trTermsBtn.setText("术语词典 (" + trTerms().size() + ")");
        }
        if (trTermsLine != null)
        {
            int n = trTerms().size();
            trTermsLine.setText(n == 0 ? "词汇规范：暂未设置术语，建议加入固定专有名词（点右上「术语词典」）"
                : ("词汇规范：已设 " + n + " 条术语，汉化时会提供给 AI"));
        }
        int shown = 0;
        for (TrRow r : list)
        {
            if (shown >= 200)
            {
                trListBox.addView(tv("… 还有 " + (list.size() - shown) + " 条（用搜索缩小范围）", 11, C_MUTED, false));
                break;
            }
            shown++;
            final TrRow fr = r;
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.VERTICAL);
            line.setPadding(dp(2), dp(6), dp(2), dp(6));
            line.addView(tv(r.key, 13, C_TEXT, true));
            line.addView(tv(r.mod + " · " + r.rel, 11, C_MUTED, false));
            line.addView(tv(r.zh, 12, C_TEXT, false));
            line.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    trEditEntry(fr);
                }
            });
            trListBox.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            trListBox.addView(divider());
        }
    }

    private void trEditEntry(final TrRow r)
    {
        final EditText input = new EditText(this);
        input.setTextSize(14);
        input.setText(r.zh);
        input.setSingleLine(false);
        input.setPadding(dp(10), dp(8), dp(10), dp(8));
        new AlertDialog.Builder(this)
            .setTitle(r.key)
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (saveTranslationEntry(r.file, r.key, input.getText().toString().trim()))
                    {
                        toast("已保存（进游戏生效）");
                    }
                    loadTrAll();
                    renderTrList();
                }
            })
            .setNeutralButton("删除词条", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (saveTranslationEntry(r.file, r.key, null))
                    {
                        toast("已删除该词条");
                    }
                    loadTrAll();
                    renderTrList();
                }
            })
            .show();
    }

    private void trPickMod()
    {
        final List<String> modsList = new ArrayList<String>();
        for (TrRow r : trAll)
        {
            if (!modsList.contains(r.mod))
            {
                modsList.add(r.mod);
            }
        }
        modsList.add(0, "全部模组");
        new AlertDialog.Builder(this)
            .setTitle("筛选模组")
            .setItems(modsList.toArray(new String[modsList.size()]), new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    trModFilter = w == 0 ? null : modsList.get(w);
                    renderTrList();
                }
            })
            .show();
    }

    private void trOpenTerms()
    {
        final List<String[]> terms = trTerms();
        StringBuilder b = new StringBuilder();
        for (String[] x : terms)
        {
            b.append(x[0]).append(" = ").append(x[1]).append("\n");
        }
        if (b.length() == 0)
        {
            b.append("（还没有术语）\n\n术语会在 AI 翻译时作为固定译名提示给 AI，比如专有名词、人名、种族名。");
        }
        new AlertDialog.Builder(this)
            .setTitle("术语词典（" + terms.size() + "）")
            .setMessage(b.toString())
            .setPositiveButton("添加术语", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    trAddTerm();
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void trAddTerm()
    {
        final EditText a = new EditText(this);
        a.setHint("原文（英文）");
        a.setSingleLine(true);
        a.setTextSize(13);
        a.setTextColor(C_TEXT);
        final EditText c = new EditText(this);
        c.setHint("译名（中文）");
        c.setSingleLine(true);
        c.setTextSize(13);
        c.setTextColor(C_TEXT);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(4));
        box.addView(a);
        box.addView(c);
        new AlertDialog.Builder(this)
            .setTitle("添加术语")
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    String from = a.getText().toString().trim();
                    String to = c.getText().toString().trim();
                    if (from.length() == 0 || to.length() == 0)
                    {
                        toast("原文和译名都要填");
                        return;
                    }
                    try
                    {
                        File f = new File(ext, "ai-terms.txt");
                        String old = f.isFile() ? read(f) : "";
                        write(f, old + (old.length() > 0 && !old.endsWith("\n") ? "\n" : "") + from + "=" + to + "\n");
                        toast("已添加术语");
                        renderTrList();
                    }
                    catch (Exception e)
                    {
                        toast("保存术语失败：" + e.getMessage());
                    }
                }
            })
            .show();
    }

    private void trAddManual()
    {
        final List<Mod> list = new ArrayList<Mod>();
        final List<String> labels = new ArrayList<String>();
        for (Mod m : mods)
        {
            if (m.dir != null && m.dir.isDirectory())
            {
                list.add(m);
                labels.add(m.name + "\n" + m.id);
            }
        }
        if (list.isEmpty())
        {
            toast("没有找到模组文件夹");
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("手动词条：选模组")
            .setItems(labels.toArray(new String[labels.size()]), new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    trAddManualFor(list.get(w));
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void trAddManualFor(final Mod mod)
    {
        final EditText a = new EditText(this);
        a.setHint("Key（例如 SomeDef.label）");
        a.setSingleLine(true);
        a.setTextSize(13);
        a.setTextColor(C_TEXT);
        final EditText c = new EditText(this);
        c.setHint("译文");
        c.setSingleLine(false);
        c.setTextSize(13);
        c.setTextColor(C_TEXT);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(4));
        box.addView(a);
        box.addView(c);
        new AlertDialog.Builder(this)
            .setTitle("手动词条 → " + mod.name)
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    String key = a.getText().toString().trim();
                    String zh = c.getText().toString().trim();
                    if (key.length() == 0 || zh.length() == 0)
                    {
                        toast("Key 和译文都要填");
                        return;
                    }
                    File f = new File(mod.dir, "Languages/ChineseSimplified/Keyed/Port17_AI_Keyed.xml");
                    File parent = f.getParentFile();
                    if (parent != null)
                    {
                        parent.mkdirs();
                    }
                    if (saveTranslationEntry(f, key, zh))
                    {
                        toast("已写入（进游戏生效）");
                        loadTrAll();
                        renderTrList();
                    }
                    else
                    {
                        toast("写入失败");
                    }
                }
            })
            .show();
    }

    private String aiProvider()
    {
        String url = aiUrlBox == null ? "" : aiUrlBox.getText().toString().toLowerCase(Locale.US);
        if (url.contains("deepseek.com"))
        {
            return "deepseek";
        }
        if (url.contains("siliconflow"))
        {
            return "siliconflow";
        }
        if (url.contains("openai.com"))
        {
            return "openai";
        }
        if (url.contains("anthropic.com"))
        {
            return "anthropic";
        }
        return "";
    }

    // 选模型：只列当前接口（按 URL 认出的供应商）自己的模型；通用接口才列出全部。
    private void aiPickModel()
    {
        final String prov = aiProvider();
        final String[] ids;
        final String[] labels;
        final String title;
        if ("deepseek".equals(prov))
        {
            ids = new String[] { "deepseek-flash", "deepseek-pro", "deepseek-chat" };
            labels = new String[] { "DeepSeek · Flash", "DeepSeek · Pro", "DeepSeek · Chat（旧）" };
            title = "选择模型（深度求索）";
        }
        else if ("siliconflow".equals(prov))
        {
            ids = new String[] { "deepseek-ai/DeepSeek-V3", "deepseek-ai/DeepSeek-R1" };
            labels = new String[] { "硅基流动 · DeepSeek-V3", "硅基流动 · DeepSeek-R1" };
            title = "选择模型（硅基流动）";
        }
        else if ("openai".equals(prov))
        {
            ids = new String[] { "gpt-6.3-astra", "gpt-6.2-sol", "gpt-6.1-sol", "gpt-4o-mini" };
            labels = new String[] { "GPT 6.3 Astra（最新）", "GPT 6.2 Sol", "GPT 6.1 Sol", "4o mini（旧）" };
            title = "选择模型（OpenAI）";
        }
        else if ("anthropic".equals(prov))
        {
            ids = new String[] { "claude-opus-5-6", "claude-fable-5-2", "claude-sonnet-4-5" };
            labels = new String[] { "Opus 5.6（最新）", "Fable 5.2", "Sonnet 4.5" };
            title = "选择模型（Anthropic）";
        }
        else
        {
            ids = new String[] {
                "gpt-6.3-astra", "gpt-6.2-sol", "gpt-6.1-sol",
                "claude-opus-5-6", "claude-fable-5-2", "claude-sonnet-4-5",
                "deepseek-flash", "deepseek-pro", "deepseek-ai/DeepSeek-V3",
                "gpt-4o-mini"
            };
            labels = new String[] {
                "OpenAI · GPT 6.3 Astra（最新）", "OpenAI · GPT 6.2 Sol", "OpenAI · GPT 6.1 Sol",
                "Anthropic · Opus 5.6（最新）", "Anthropic · Fable 5.2", "Anthropic · Sonnet 4.5",
                "DeepSeek · Flash", "DeepSeek · Pro", "硅基流动 · DeepSeek-V3",
                "OpenAI · 4o mini（旧）"
            };
            title = "选择模型（通用接口：全部列出）";
        }
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(labels, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (aiModelBox != null)
                    {
                        aiModelBox.setText(ids[w]);
                        toast("模型：" + ids[w]);
                    }
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private EditText aiField(String value, String hint)
    {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(13);
        e.setTextColor(C_TEXT);
        e.setHintTextColor(0xFF6A7480);
        e.setHint(hint);
        e.setText(value);
        e.setBackground(frame(C_CARD2, C_LINE, 4, false));
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        return e;
    }

    private LinearLayout.LayoutParams aiFieldLp()
    {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(6);
        return p;
    }

    private void setAiPreset(String url, String model)
    {
        if (aiUrlBox != null)
        {
            aiUrlBox.setText(url);
        }
        if (aiModelBox != null)
        {
            aiModelBox.setText(model);
        }
    }

    private void saveAiConfig()
    {
        getSharedPreferences("launcher", MODE_PRIVATE).edit()
            .putString("aiUrl", aiUrlBox == null ? "" : aiUrlBox.getText().toString().trim())
            .putString("aiModel", aiModelBox == null ? "" : aiModelBox.getText().toString().trim())
            .putString("aiKey", aiKeyBox == null ? "" : aiKeyBox.getText().toString().trim())
            .putInt("aiBatch", aiBatch)
            .putString("aiThink", aiThink)
            .apply();
        try
        {
            // 也给游戏里的悬浮窗一份（局内 AI 红字排错读 game/ai.txt）
            String url = aiUrlBox == null ? "" : aiUrlBox.getText().toString().trim();
            String model = aiModelBox == null ? "" : aiModelBox.getText().toString().trim();
            String key = aiKeyBox == null ? "" : aiKeyBox.getText().toString().trim();
            write(new File(game, "ai.txt"), "aiUrl=" + url + "\naiModel=" + model + "\naiKey=" + key + "\naiThink=" + aiThink + "\naiBatch=" + aiBatch + "\n");
        }
        catch (Exception ignored)
        {
        }
    }

    private void styleAiChips()
    {
        int[] bv = { 15, 25, 40 };
        if (aiBatchChips != null)
        {
            for (int i = 0; i < aiBatchChips.length; i++)
            {
                styleChip(aiBatchChips[i], i < bv.length && bv[i] == aiBatch);
            }
        }
        String[] tvv = { "low", "medium", "high" };
        if (aiThinkChips != null)
        {
            for (int i = 0; i < aiThinkChips.length; i++)
            {
                styleChip(aiThinkChips[i], tvv[i].equals(aiThink));
            }
        }
        String[] ev = { "advice", "edit" };
        if (aiErrChips != null)
        {
            for (int i = 0; i < aiErrChips.length; i++)
            {
                styleChip(aiErrChips[i], ev[i].equals(aiErrMode));
            }
        }
    }

    private void aiTest()
    {
        saveAiConfig();
        JSONArray msgs = new JSONArray();
        try
        {
            JSONObject m = new JSONObject();
            m.put("role", "user");
            m.put("content", "只回复：OK");
            msgs.put(m);
        }
        catch (Exception ignored)
        {
        }
        aiCall(msgs, "测试连接", false, new AiCb()
        {
            @Override
            public void ok(String content)
            {
                if (aiStatus != null)
                {
                    String s = content == null ? "" : content.trim();
                    if (s.length() > 100)
                    {
                        s = s.substring(0, 100);
                    }
                    aiStatus.setTextColor(0xFF7FD1A0);
                    aiStatus.setText("测试成功：" + (s.length() == 0 ? "（空回复）" : s));
                }
            }
        });
    }

    private void collectDllHints(File dir, String modName, Map<String, String> hints)
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                collectDllHints(f, modName, hints);
            }
            else
            {
                String nm = f.getName();
                if (nm.length() > 4 && nm.toLowerCase(Locale.US).endsWith(".dll"))
                {
                    String base = nm.substring(0, nm.length() - 4);
                    if (base.length() >= 4 && !hints.containsKey(base))
                    {
                        hints.put(base, modName);
                    }
                }
            }
        }
    }

    // 离线红字归因：不用 AI，只把 Player.log 尾部带 Exception / Error / Failed 的行拿出来，
    // 看里面出现了哪个模组的名字 / packageId / DLL 名，按次数列出来。
    private void aiOfflineScan()
    {
        try
        {
            File log = new File(ludeon, "Logs/Player.log");
            if (!log.isFile())
            {
                toast("没有 Player.log");
                return;
            }
            String text = tail(log, 60000, 500);
            Map<String, String> hints = new HashMap<String, String>();
            for (Mod m : mods)
            {
                if (m.dir == null || !m.dir.isDirectory())
                {
                    continue;
                }
                if (m.name != null && m.name.length() >= 3)
                {
                    hints.put(m.name, m.name);
                }
                if (m.id != null && m.id.length() >= 5)
                {
                    hints.put(m.id, m.name);
                }
                collectDllHints(m.dir, m.name, hints);
            }
            String[] lines = text.split("\n");
            int n = lines.length;
            int start = Math.max(0, n - 700);
            List<String> blocks = new ArrayList<String>();
            Map<String, Integer> counts = new HashMap<String, Integer>();
            int errs = 0;
            for (int i = start; i < n; i++)
            {
                String line = lines[i].trim();
                if (line.length() == 0)
                {
                    continue;
                }
                boolean err = line.contains("Exception") || line.contains("Error:") || line.contains("error:") || line.contains("ERROR")
                    || line.startsWith("Error") || line.contains("Could not") || line.contains("Missing ")
                    || line.startsWith("Failed") || line.startsWith("failed");
                if (!err)
                {
                    continue;
                }
                errs++;
                if (blocks.size() >= 24)
                {
                    continue;
                }
                StringBuilder blk = new StringBuilder();
                blk.append(line.length() > 180 ? line.substring(0, 180) : line);
                int j = i + 1;
                int taken = 0;
                while (j < n && taken < 6)
                {
                    String nl = lines[j].trim();
                    if (nl.length() == 0)
                    {
                        break;
                    }
                    if (nl.startsWith("at ") || nl.startsWith("---") || nl.startsWith("in ") || nl.startsWith("RimWorld")
                        || nl.startsWith("Unity") || nl.startsWith("[") || nl.startsWith("System."))
                    {
                        blk.append("\n     ").append(nl.length() > 140 ? nl.substring(0, 140) : nl);
                        j++;
                        taken++;
                        continue;
                    }
                    break;
                }
                String bl = blk.toString();
                List<String> hit = new ArrayList<String>();
                for (Map.Entry<String, String> e : hints.entrySet())
                {
                    if (bl.indexOf(e.getKey()) >= 0)
                    {
                        String mn = e.getValue();
                        if (!hit.contains(mn))
                        {
                            hit.add(mn);
                        }
                        Integer c = counts.get(mn);
                        counts.put(mn, c == null ? 1 : c + 1);
                    }
                }
                StringBuilder lb = new StringBuilder();
                lb.append("• ").append(line.length() > 170 ? line.substring(0, 170) : line);
                if (!hit.isEmpty())
                {
                    lb.append("\n     可能相关：");
                    for (int k = 0; k < hit.size(); k++)
                    {
                        if (k > 0)
                        {
                            lb.append("、");
                        }
                        lb.append(hit.get(k));
                    }
                }
                blocks.add(lb.toString());
            }
            StringBuilder out = new StringBuilder();
            out.append("离线红字归因（不用 AI）：读 Player.log 尾部，把报错里的模组名 / packageId / DLL 名找出来。只是字面猜测。\n\n");
            out.append("疑似错误行 ").append(errs).append(" 处");
            if (blocks.size() > 0)
            {
                out.append("，列出前 ").append(blocks.size()).append(" 条");
            }
            out.append("：\n\n");
            for (String b : blocks)
            {
                out.append(b).append("\n\n");
            }
            if (blocks.isEmpty())
            {
                out.append("（没在日志尾部找到带 Exception / Error / Failed 的行；如果游戏里看到红字，可以先用上面的「分析最近日志」。）\n");
            }
            if (!counts.isEmpty())
            {
                out.append("=== 可疑模组（按出现次数）===\n");
                List<Map.Entry<String, Integer>> ent = new ArrayList<Map.Entry<String, Integer>>(counts.entrySet());
                Collections.sort(ent, new Comparator<Map.Entry<String, Integer>>()
                {
                    @Override
                    public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b)
                    {
                        return b.getValue() - a.getValue();
                    }
                });
                for (int i = 0; i < ent.size() && i < 12; i++)
                {
                    out.append(ent.get(i).getKey()).append(" ×").append(ent.get(i).getValue()).append("\n");
                }
            }
            else if (!blocks.isEmpty())
            {
                out.append("没有匹配到任何模组名（可能是原版 / 引擎 / 模组之间冲突本身）。\n");
            }
            final String result = out.toString();
            TextView tvw = new TextView(this);
            tvw.setText(result);
            tvw.setTextSize(11);
            tvw.setTextColor(0xFFD8E1E8);
            tvw.setPadding(dp(10), dp(10), dp(10), dp(10));
            ScrollView scroll = new ScrollView(this);
            scroll.addView(tvw);
            new AlertDialog.Builder(this)
                .setTitle("离线红字归因")
                .setView(scroll)
                .setPositiveButton("好", null)
                .setNeutralButton("复制", new DialogInterface.OnClickListener()
                {
                    @Override
                    public void onClick(DialogInterface d, int w)
                    {
                        try
                        {
                            ClipboardManager cm = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null)
                            {
                                cm.setPrimaryClip(ClipData.newPlainText("offline", result));
                                toast("已复制");
                            }
                        }
                        catch (Exception ignored)
                        {
                        }
                    }
                })
                .show();
        }
        catch (Exception e)
        {
            toast("离线归因出错：" + e.getMessage());
        }
    }

    private void aiAnalyzeLog()
    {
        StringBuilder log = new StringBuilder();
        File pl = new File(ludeon, "Logs/Player.log");
        File pt = new File(ludeon, "Logs/Port17.log");
        if (pl.isFile())
        {
            log.append("=== Player.log 尾部 ===\n").append(tail(pl, 14000, 120)).append("\n");
        }
        if (pt.isFile())
        {
            log.append("=== Port17.log 尾部 ===\n").append(tail(pt, 6000, 120)).append("\n");
        }
        if (log.length() == 0)
        {
            toast("没找到日志文件（先启动一次游戏）");
            return;
        }
        aiChat = new JSONArray();
        try
        {
            JSONObject s = new JSONObject();
            s.put("role", "system");
            s.put("content", "你是 RimWorld 1.7 安卓移植版 Port17 的排错助手。只根据给定日志回答，用中文，条理清楚。");
            aiChat.put(s);
            JSONObject u = new JSONObject();
            u.put("role", "user");
            u.put("content", (aiErrMode.equals("edit")
                ? "下面是一份日志。请找出红字错误，并给出可以直接照着做的修改方案（要改哪个文件 / 配置项 / 模组顺序，怎么改）。\n\n"
                : "下面是一份日志。请找出红字错误的原因，并给出修复建议（只给建议，不要改文件）。\n\n") + log);
            aiChat.put(u);
        }
        catch (Exception ignored)
        {
        }
        aiCall(aiChat, "红字排错（" + (aiErrMode.equals("edit") ? "直接修改" : "只给建议") + "）", true, null);
    }

    private void aiSortRequest()
    {
        if (order.isEmpty())
        {
            toast("还没有启用的模组");
            return;
        }
        StringBuilder b = new StringBuilder();
        for (String id : order)
        {
            Mod m = byId(id);
            b.append(id).append(" | ").append(m == null ? "" : m.name);
            if (m != null)
            {
                if (!m.deps.isEmpty())
                {
                    b.append(" | deps=").append(join(m.deps));
                }
                if (!m.after.isEmpty())
                {
                    b.append(" | loadAfter=").append(join(m.after));
                }
                if (!m.before.isEmpty())
                {
                    b.append(" | loadBefore=").append(join(m.before));
                }
                if (!m.forceAfter.isEmpty())
                {
                    b.append(" | forceAfter=").append(join(m.forceAfter));
                }
                if (!m.forceBefore.isEmpty())
                {
                    b.append(" | forceBefore=").append(join(m.forceBefore));
                }
            }
            b.append("\n");
        }
        JSONArray msgs = new JSONArray();
        try
        {
            JSONObject s = new JSONObject();
            s.put("role", "system");
            s.put("content", "你是 RimWorld 模组加载顺序助手。只输出一个 JSON 字符串数组（packageId，按加载顺序），不要任何解释。"
                + "官方内容 ludeon.rimworld 在最前，然后其 DLC，Harmony 紧随其后（除非某模组明确 loadBefore/forceBefore Core）。遵守 deps/loadAfter/loadBefore。");
            msgs.put(s);
            JSONObject u = new JSONObject();
            u.put("role", "user");
            u.put("content", "当前启用的模组（每行 packageId | 名字 | 声明）：\n" + b);
            msgs.put(u);
        }
        catch (Exception ignored)
        {
        }
        aiCall(msgs, "AI 排序", false, new AiCb()
        {
            @Override
            public void ok(String content)
            {
                aiApplySort(content);
            }
        });
    }

    private void aiApplySort(String content)
    {
        int a = content.indexOf('[');
        int b = content.lastIndexOf(']');
        if (a < 0 || b <= a)
        {
            showAiText("AI 排序结果", content, false);
            return;
        }
        List<String> ids = new ArrayList<String>();
        try
        {
            JSONArray arr = new JSONArray(content.substring(a, b + 1));
            for (int i = 0; i < arr.length(); i++)
            {
                String id = arr.optString(i, "").trim();
                if (id.length() > 0 && byId(id) != null && !ids.contains(id))
                {
                    ids.add(id);
                }
            }
        }
        catch (Exception e)
        {
            showAiText("AI 排序结果", content, false);
            return;
        }
        if (ids.isEmpty())
        {
            showAiText("AI 排序结果", content, false);
            return;
        }
        for (String id : new ArrayList<String>(order))
        {
            if (!ids.contains(id))
            {
                ids.add(id);
            }
        }
        order.clear();
        order.addAll(ids);
        dirty = true;
        precheck();
        refreshLists();
        refreshHome();
        toast("AI 给的顺序已应用到草稿（" + order.size() + " 个）");
        showAiText("AI 排序", content, false);
    }

    private static boolean aiIsAnthropic(String url)
    {
        return url != null && url.toLowerCase(Locale.US).contains("anthropic.com");
    }

    // Claude's Messages API: system prompts go to their own field, headers are x-api-key + anthropic-version.
    private static String aiAnthropicBody(String model, JSONArray messages)
    {
        StringBuilder sys = new StringBuilder();
        JSONArray msgs = new JSONArray();
        for (int i = 0; messages != null && i < messages.length(); i++)
        {
            JSONObject m = messages.optJSONObject(i);
            if (m == null)
            {
                continue;
            }
            String role = m.optString("role", "user");
            String content = m.optString("content", "");
            if ("system".equals(role))
            {
                if (sys.length() > 0)
                {
                    sys.append("\n\n");
                }
                sys.append(content);
            }
            else
            {
                try
                {
                    JSONObject o = new JSONObject();
                    o.put("role", "assistant".equals(role) ? "assistant" : "user");
                    o.put("content", content);
                    msgs.put(o);
                }
                catch (Exception ignored)
                {
                }
            }
        }
        JSONObject body = new JSONObject();
        try
        {
            body.put("model", model);
            body.put("max_tokens", 4096);
            if (sys.length() > 0)
            {
                body.put("system", sys.toString());
            }
            body.put("messages", msgs);
        }
        catch (Exception ignored)
        {
        }
        return body.toString();
    }

    private static String aiAnthropicText(String resp) throws Exception
    {
        JSONObject j = new JSONObject(resp);
        JSONArray arr = j.optJSONArray("content");
        StringBuilder sb = new StringBuilder();
        if (arr != null)
        {
            for (int i = 0; i < arr.length(); i++)
            {
                JSONObject c = arr.optJSONObject(i);
                if (c != null && "text".equals(c.optString("type", "")))
                {
                    if (sb.length() > 0)
                    {
                        sb.append("\n");
                    }
                    sb.append(c.optString("text", ""));
                }
            }
        }
        return sb.toString();
    }

    private void aiCall(final JSONArray messages, final String what, final boolean record, final AiCb cb)
    {
        int g0 = Math.max(0, Math.min(3, aiTabIndex));
        String w0 = what == null ? "" : what;
        if (w0.indexOf("排序") >= 0)
        {
            g0 = 3;
        }
        else if (w0.indexOf("红字") >= 0)
        {
            g0 = 2;
        }
        else if (w0.indexOf("汉化") >= 0 || w0.indexOf("译") >= 0)
        {
            g0 = 0;
        }
        else if (w0.indexOf("编辑") >= 0)
        {
            g0 = 1;
        }
        final int aiGrp = g0;
        if (aiBusyTab[aiGrp])
        {
            toast("这个 AI 功能正在处理中，请稍候再试（避免重复消耗 token）");
            return;
        }
        aiBusyTab[aiGrp] = true;
        setAiTabBusyUi(aiGrp, true);
        toast("正在使用 AI：" + what + "…");

        final String url = aiUrlBox == null ? "" : aiUrlBox.getText().toString().trim();
        final String model = aiModelBox == null ? "" : aiModelBox.getText().toString().trim();
        final String key = aiKeyBox == null ? "" : aiKeyBox.getText().toString().trim();
        if (url.length() == 0 || model.length() == 0)
        {
            toast("先在「接口设置」里填接口地址和模型");
            return;
        }
        if (aiStatus != null)
        {
            aiStatus.setText("请求中…（" + what + "）");
        }
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                String content = null;
                String err = null;
                HttpURLConnection c = null;
                try
                {
                    boolean anth = aiIsAnthropic(url);
                    String bodyStr;
                    if (anth)
                    {
                        bodyStr = aiAnthropicBody(model, messages);
                    }
                    else
                    {
                        JSONObject req = new JSONObject();
                        req.put("model", model);
                        req.put("messages", messages);
                        req.put("stream", false);
                        if (aiThink != null && (aiThink.equals("low") || aiThink.equals("medium") || aiThink.equals("high")))
                        {
                            req.put("reasoning_effort", aiThink);
                        }
                        bodyStr = req.toString();
                    }
                    byte[] payload = bodyStr.getBytes(Charset.forName("UTF-8"));
                    URL u = new URL(url);
                    c = (HttpURLConnection)u.openConnection();
                    c.setConnectTimeout(20000);
                    c.setReadTimeout(180000);
                    c.setRequestMethod("POST");
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/json");
                    if (anth)
                    {
                        if (key.length() > 0)
                        {
                            c.setRequestProperty("x-api-key", key);
                        }
                        c.setRequestProperty("anthropic-version", "2023-06-01");
                    }
                    else if (key.length() > 0)
                    {
                        c.setRequestProperty("Authorization", "Bearer " + key);
                    }
                    OutputStream os = c.getOutputStream();
                    os.write(payload);
                    os.close();
                    int code = c.getResponseCode();
                    InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    if (is != null)
                    {
                        byte[] buf = new byte[8192];
                        int r;
                        while ((r = is.read(buf)) > 0)
                        {
                            bo.write(buf, 0, r);
                        }
                        is.close();
                    }
                    String resp = new String(bo.toByteArray(), Charset.forName("UTF-8"));
                    if (code < 200 || code >= 300)
                    {
                        err = "HTTP " + code + "：" + (resp.length() > 500 ? resp.substring(0, 500) : resp);
                    }
                    else
                    {
                        if (anth)
                        {
                            content = aiAnthropicText(resp);
                        }
                        else
                        {
                            JSONObject j = new JSONObject(resp);
                            JSONArray ch = j.optJSONArray("choices");
                            if (ch != null && ch.length() > 0)
                            {
                                JSONObject m = ch.getJSONObject(0).optJSONObject("message");
                                if (m != null)
                                {
                                    content = m.optString("content", "");
                                }
                            }
                        }
                        if (content == null)
                        {
                            content = "";
                        }
                        if (content.length() == 0)
                        {
                            content = resp;
                        }
                    }
                }
                catch (Exception e)
                {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                finally
                {
                    if (c != null)
                    {
                        c.disconnect();
                    }
                }
                final String fcontent = content;
                final String ferr = err;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        aiBusyTab[aiGrp] = false;
                        setAiTabBusyUi(aiGrp, false);
                        if (ferr != null)
                        {
                            if (aiStatus != null)
                            {
                                aiStatus.setTextColor(0xFFE06666);
                                aiStatus.setText("失败：" + what + " — " + (ferr.length() > 300 ? ferr.substring(0, 300) : ferr));
                            }
                            toast("AI 请求失败：" + ferr);
                            return;
                        }
                        aiBusyTab[aiGrp] = false;
                        setAiTabBusyUi(aiGrp, false);
                        if (aiStatus != null)
                        {
                            aiStatus.setTextColor(C_MUTED);
                            aiStatus.setText("完成：" + what);
                        }
                        try
                        {
                            if (what != null && (what.indexOf("排序") >= 0 || what.indexOf("红字") >= 0))
                            {
                                java.io.File dir = new java.io.File(game, "ai-records");
                                if (!dir.exists())
                                {
                                    dir.mkdirs();
                                }
                                String ts = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new java.util.Date());
                                java.io.File rf = new java.io.File(dir, ts + (what.indexOf("排序") >= 0 ? "_sort.txt" : "_error.txt"));
                                write(rf, fcontent);
                                java.io.File[] fl = dir.listFiles();
                                int cnt = fl == null ? 0 : fl.length;
                                if (cnt > 10)
                                {
                                    toast("AI 记录已有 " + cnt + " 条，可以把不需要的清理掉");
                                }
                            }
                        }
                        catch (Throwable ignored)
                        {
                        }
                        if (record)
                        {
                            try
                            {
                                JSONObject am = new JSONObject();
                                am.put("role", "assistant");
                                am.put("content", fcontent);
                                messages.put(am);
                            }
                            catch (Exception ignored)
                            {
                            }
                        }
                        if (cb != null)
                        {
                            cb.ok(fcontent);
                            return;
                        }
                        showAiText(what, fcontent, record && aiChat != null);
                    }
                });
            }
        }, "ai-call").start();
    }

    private void showAiText(final String what, final String content, final boolean followUp)
    {
        TextView text = tv(content, 12, C_TEXT, false);
        text.setLineSpacing(dp(2), 1f);
        text.setPadding(dp(14), dp(12), dp(14), dp(12));
        text.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(text);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle(what)
            .setView(sv)
            .setPositiveButton("关闭", null)
            .setNegativeButton("复制", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    copy(content);
                }
            });
        if (followUp)
        {
            b.setNeutralButton("追问", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    aiFollowUp();
                }
            });
        }
        b.show();
    }

    private void aiFollowUp()
    {
        final EditText input = new EditText(this);
        input.setSingleLine(false);
        input.setTextSize(14);
        input.setTextColor(C_TEXT);
        input.setPadding(dp(10), dp(8), dp(10), dp(8));
        new AlertDialog.Builder(this)
            .setTitle("继续问")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("发送", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    String text = input.getText().toString().trim();
                    if (text.length() == 0 || aiChat == null)
                    {
                        return;
                    }
                    try
                    {
                        JSONObject um = new JSONObject();
                        um.put("role", "user");
                        um.put("content", text);
                        aiChat.put(um);
                    }
                    catch (Exception ignored)
                    {
                    }
                    aiCall(aiChat, "红字排错 · 追问", true, null);
                }
            })
            .show();
    }

    private static final class TrItem
    {
        String key;
        String en;
        String rel;

        TrItem(String k, String e, String r)
        {
            key = k;
            en = e;
            rel = r;
        }
    }

    private File findLangDir(File langs, String prefix)
    {
        File[] fs = langs.listFiles();
        if (fs == null)
        {
            return null;
        }
        String low = prefix.toLowerCase(Locale.US);
        for (File f : fs)
        {
            if (f.isDirectory() && f.getName().toLowerCase(Locale.US).startsWith(low))
            {
                return f;
            }
        }
        return null;
    }

    private List<String[]> parseLangXml(String xml)
    {
        List<String[]> out = new ArrayList<String[]>();
        int a = xml.indexOf("<LanguageData");
        if (a < 0)
        {
            return out;
        }
        int gt = xml.indexOf('>', a);
        if (gt < 0)
        {
            return out;
        }
        int b = xml.indexOf("</LanguageData>", gt);
        String body = b > gt ? xml.substring(gt + 1, b) : xml.substring(gt + 1);
        int i = 0;
        while (true)
        {
            int s = body.indexOf('<', i);
            if (s < 0)
            {
                break;
            }
            int e = body.indexOf('>', s);
            if (e < 0)
            {
                break;
            }
            String tag = body.substring(s + 1, e).trim();
            if (tag.length() == 0 || tag.startsWith("/") || tag.startsWith("?") || tag.startsWith("!"))
            {
                i = e + 1;
                continue;
            }
            int sp = tag.indexOf(' ');
            if (sp >= 0)
            {
                tag = tag.substring(0, sp);
            }
            String close = "</" + tag + ">";
            int ce = body.indexOf(close, e + 1);
            if (ce < 0)
            {
                i = e + 1;
                continue;
            }
            out.add(new String[] { tag, body.substring(e + 1, ce) });
            i = ce + close.length();
        }
        return out;
    }

    private String relPath(File root, File f)
    {
        try
        {
            String r = root.getCanonicalPath();
            String p = f.getCanonicalPath();
            if (!p.startsWith(r + File.separator))
            {
                return null;
            }
            return p.substring(r.length() + 1).replace('\\', '/');
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private void collectLangKeys(File dir, Set<String> keys)
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                collectLangKeys(f, keys);
                continue;
            }
            if (!f.getName().toLowerCase(Locale.US).endsWith(".xml"))
            {
                continue;
            }
            for (String[] e : parseLangXml(read(f)))
            {
                keys.add(e[0]);
            }
        }
    }

    private void collectMissing(File rootEn, File dir, Set<String> have, List<TrItem> out)
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                collectMissing(rootEn, f, have, out);
                continue;
            }
            if (!f.getName().toLowerCase(Locale.US).endsWith(".xml"))
            {
                continue;
            }
            String rel = relPath(rootEn, f);
            if (rel == null)
            {
                continue;
            }
            for (String[] e : parseLangXml(read(f)))
            {
                if (have.contains(e[0]))
                {
                    continue;
                }
                String plainText = e[1].replaceAll("<[^>]+>", "").trim();
                if (plainText.length() == 0)
                {
                    continue;
                }
                if (plainText.length() > 600)
                {
                    plainText = plainText.substring(0, 600);
                }
                out.add(new TrItem(e[0], plainText, rel));
            }
        }
    }

    private Map<Mod, List<TrItem>> scanMissingTranslations(List<Mod> modsCopy)
    {
        Map<Mod, List<TrItem>> out = new java.util.LinkedHashMap<Mod, List<TrItem>>();
        for (Mod mod : modsCopy)
        {
            if (mod.dir == null || !mod.dir.isDirectory())
            {
                continue;
            }
            File langs = new File(mod.dir, "Languages");
            if (!langs.isDirectory())
            {
                continue;
            }
            File en = findLangDir(langs, "English");
            if (en == null)
            {
                continue;
            }
            File zh = findLangDir(langs, "ChineseSimplified");
            Set<String> have = new HashSet<String>();
            if (zh != null)
            {
                collectLangKeys(zh, have);
            }
            List<TrItem> missing = new ArrayList<TrItem>();
            collectMissing(en, en, have, missing);
            if (!missing.isEmpty())
            {
                out.put(mod, missing);
            }
        }
        return out;
    }

    private void aiScanMissing()
    {
        final List<Mod> copy = new ArrayList<Mod>(mods);
        if (aiTransStatus != null)
        {
            aiTransStatus.setText("扫描中…");
        }
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final Map<Mod, List<TrItem>> miss = scanMissingTranslations(copy);
                final StringBuilder sb = new StringBuilder();
                int total = 0;
                for (Map.Entry<Mod, List<TrItem>> e : miss.entrySet())
                {
                    sb.append("· ").append(e.getKey().name).append("：").append(e.getValue().size()).append("\n");
                    total += e.getValue().size();
                }
                final int tot = total;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        if (aiTransStatus != null)
                        {
                            aiTransStatus.setText("缺 " + tot + " 条（" + miss.size() + " 个模组）");
                        }
                        String msg = tot == 0 ? "没有发现缺失的简中词条（有 Languages/English 的模组都齐了，或者这些模组没有英文语言文件）。"
                            : sb.toString();
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("扫描缺失（" + tot + " 条）")
                            .setMessage(msg)
                            .setPositiveButton("好", null)
                            .show();
                    }
                });
            }
        }, "ai-scan").start();
    }

    private String aiPost(String url, String model, String key, String think, JSONArray messages) throws Exception
    {
        boolean anth = aiIsAnthropic(url);
        String bodyStr;
        if (anth)
        {
            bodyStr = aiAnthropicBody(model, messages);
        }
        else
        {
            JSONObject req = new JSONObject();
            req.put("model", model);
            req.put("messages", messages);
            req.put("stream", false);
            if (think != null && (think.equals("low") || think.equals("medium") || think.equals("high")))
            {
                req.put("reasoning_effort", think);
            }
            bodyStr = req.toString();
        }
        HttpURLConnection c = null;
        try
        {
            URL u = new URL(url);
            c = (HttpURLConnection)u.openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(180000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            if (anth)
            {
                if (key.length() > 0)
                {
                    c.setRequestProperty("x-api-key", key);
                }
                c.setRequestProperty("anthropic-version", "2023-06-01");
            }
            else if (key.length() > 0)
            {
                c.setRequestProperty("Authorization", "Bearer " + key);
            }
            OutputStream os = c.getOutputStream();
            os.write(bodyStr.getBytes(Charset.forName("UTF-8")));
            os.close();
            int code = c.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (is != null)
            {
                byte[] buf = new byte[8192];
                int r;
                while ((r = is.read(buf)) > 0)
                {
                    bo.write(buf, 0, r);
                }
                is.close();
            }
            String resp = new String(bo.toByteArray(), Charset.forName("UTF-8"));
            if (code < 200 || code >= 300)
            {
                throw new Exception("HTTP " + code + " " + (resp.length() > 300 ? resp.substring(0, 300) : resp));
            }
            if (anth)
            {
                String ap = aiAnthropicText(resp);
                if (ap.length() > 0)
                {
                    return ap;
                }
                return resp;
            }
            JSONObject j = new JSONObject(resp);
            JSONArray ch = j.optJSONArray("choices");
            if (ch != null && ch.length() > 0)
            {
                JSONObject m = ch.getJSONObject(0).optJSONObject("message");
                if (m != null)
                {
                    String content = m.optString("content", "");
                    if (content.length() > 0)
                    {
                        return content;
                    }
                }
            }
            return resp;
        }
        finally
        {
            if (c != null)
            {
                c.disconnect();
            }
        }
    }

    private JSONObject parseJsonObjectLoose(String text)
    {
        int a = text.indexOf('{');
        int b = text.lastIndexOf('}');
        if (a < 0 || b <= a)
        {
            return null;
        }
        try
        {
            return new JSONObject(text.substring(a, b + 1));
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private void aiTranslateAll()
    {
        final String url = aiUrlBox == null ? "" : aiUrlBox.getText().toString().trim();
        final String model = aiModelBox == null ? "" : aiModelBox.getText().toString().trim();
        final String key = aiKeyBox == null ? "" : aiKeyBox.getText().toString().trim();
        final String think = aiThink;
        final int batchSz = Math.max(1, aiBatch);
        if (url.length() == 0 || model.length() == 0)
        {
            toast("先在「接口设置」里填接口地址和模型");
            return;
        }
        final List<Mod> copy = new ArrayList<Mod>(mods);
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final Map<Mod, List<TrItem>> miss = scanMissingTranslations(copy);
                final int totalMods = miss.size();
                int doneEntries = 0;
                int doneMods = 0;
                final StringBuilder errs = new StringBuilder();
                for (Map.Entry<Mod, List<TrItem>> e : miss.entrySet())
                {
                    final Mod mod = e.getKey();
                    final List<TrItem> items = e.getValue();
                    final Map<String, TrItem> byKey = new java.util.LinkedHashMap<String, TrItem>();
                    for (TrItem it : items)
                    {
                        if (!byKey.containsKey(it.key))
                        {
                            byKey.put(it.key, it);
                        }
                    }
                    final List<TrItem> list = new ArrayList<TrItem>(byKey.values());
                    final Map<String, TrItem> done = new java.util.LinkedHashMap<String, TrItem>();
                    for (int start = 0; start < list.size(); start += batchSz)
                    {
                        List<TrItem> batch = list.subList(start, Math.min(list.size(), start + batchSz));
                        JSONObject req = new JSONObject();
                        try
                        {
                            for (TrItem it : batch)
                            {
                                req.put(it.key, it.en);
                            }
                        }
                        catch (Exception ex)
                        {
                            continue;
                        }
                        final int cur = doneEntries + done.size();
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                if (aiTransStatus != null)
                                {
                                    aiTransStatus.setText("汉化中：" + mod.name + "（已译 " + cur + " 条）");
                                }
                            }
                        });
                        try
                        {
                            JSONArray msgs = new JSONArray();
                            JSONObject s = new JSONObject();
                            s.put("role", "system");
                            s.put("content", "你是 RimWorld 模组汉化助手。把用户给的 JSON（key → English 文本）翻译成简体中文。只输出一个 JSON 对象（key 保持不变，value 是中文译文），不要任何解释。保留占位符如 {0}、%s。" + termsPrompt());
                            msgs.put(s);
                            JSONObject u = new JSONObject();
                            u.put("role", "user");
                            u.put("content", req.toString());
                            msgs.put(u);
                            String resp = aiPost(url, model, key, think, msgs);
                            JSONObject ans = parseJsonObjectLoose(resp);
                            if (ans == null)
                            {
                                errs.append(mod.name).append("：返回不是 JSON\n");
                                continue;
                            }
                            for (TrItem it : batch)
                            {
                                String zh = ans.optString(it.key, "");
                                if (zh.trim().length() > 0)
                                {
                                    done.put(it.key, new TrItem(it.key, zh.trim(), it.rel));
                                }
                            }
                        }
                        catch (Exception ex)
                        {
                            errs.append(mod.name).append("：").append(ex.getMessage()).append("\n");
                        }
                    }
                    if (!done.isEmpty())
                    {
                        if (writeTranslations(mod, done))
                        {
                            doneMods++;
                            doneEntries += done.size();
                        }
                    }
                }
                final int df = doneEntries;
                final int dm = doneMods;
                final String errText = errs.toString();
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        if (aiTransStatus != null)
                        {
                            aiTransStatus.setText("已写入 " + df + " 条（" + dm + "/" + totalMods + " 个模组），进游戏后生效");
                        }
                        String msg = "已写入 " + df + " 条译文（" + dm + "/" + totalMods + " 个模组）。\n\n文件在各模组的 Languages/ChineseSimplified/Port17_AI_*.xml；进游戏后生效，不满意可以点「清除译文」。"
                            + (errText.length() > 0 ? "\n\n问题：\n" + errText : "");
                        new AlertDialog.Builder(LauncherActivity.this)
                            .setTitle("智能汉化")
                            .setMessage(msg)
                            .setPositiveButton("好", null)
                            .show();
                    }
                });
            }
        }, "ai-translate").start();
    }

    private boolean writeTranslations(Mod mod, Map<String, TrItem> done)
    {
        try
        {
            File langs = new File(mod.dir, "Languages");
            File zh = findLangDir(langs, "ChineseSimplified");
            if (zh == null)
            {
                zh = new File(langs, "ChineseSimplified");
                zh.mkdirs();
            }
            Map<String, StringBuilder> bodies = new java.util.LinkedHashMap<String, StringBuilder>();
            Map<String, Boolean> written = new java.util.HashMap<String, Boolean>();
            for (TrItem it : done.values())
            {
                String rel = it.rel;
                int sl = rel.lastIndexOf('/');
                String dirPart = sl >= 0 ? rel.substring(0, sl) : "";
                String base = sl >= 0 ? rel.substring(sl + 1) : rel;
                String outRel = (dirPart.length() > 0 ? dirPart + "/" : "") + "Port17_AI_" + base;
                if (!bodies.containsKey(outRel))
                {
                    bodies.put(outRel, new StringBuilder());
                }
                StringBuilder sb = bodies.get(outRel);
                sb.append("  <").append(it.key).append(">").append(esc(it.en)).append("</").append(it.key).append(">\n");
            }
            boolean any = false;
            for (Map.Entry<String, StringBuilder> e : bodies.entrySet())
            {
                String outRel = e.getKey();
                File out = new File(zh, outRel);
                File parent = out.getParentFile();
                if (parent != null)
                {
                    parent.mkdirs();
                }
                String xml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<LanguageData>\n" + e.getValue() + "</LanguageData>\n";
                if (write(out, xml))
                {
                    any = true;
                }
            }
            return any;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    private void aiConfirmClear()
    {
        new AlertDialog.Builder(this)
            .setTitle("清除 AI 译文")
            .setMessage("会删掉所有模组 Languages/ChineseSimplified 里以 Port17_AI_ 开头的文件（我们自己生成的译文）。")
            .setNegativeButton("取消", null)
            .setPositiveButton("清除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    aiClearTranslations();
                }
            })
            .show();
    }

    private void aiClearTranslations()
    {
        final List<Mod> copy = new ArrayList<Mod>(mods);
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                int n = 0;
                for (Mod mod : copy)
                {
                    if (mod.dir == null)
                    {
                        continue;
                    }
                    File langs = new File(mod.dir, "Languages");
                    if (!langs.isDirectory())
                    {
                        continue;
                    }
                    for (File zh : langs.listFiles())
                    {
                        if (zh.isDirectory() && zh.getName().toLowerCase(Locale.US).startsWith("chinesesimplified"))
                        {
                            n += clearAiFiles(zh);
                        }
                    }
                }
                final int nf = n;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        toast("已清除 " + nf + " 个 AI 译文文件");
                        if (aiTransStatus != null)
                        {
                            aiTransStatus.setText("已清除 " + nf + " 个 AI 译文文件");
                        }
                    }
                });
            }
        }, "ai-clear").start();
    }

    private int clearAiFiles(File dir)
    {
        int n = 0;
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return 0;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                n += clearAiFiles(f);
            }
            else if (f.getName().startsWith("Port17_AI_"))
            {
                if (f.delete())
                {
                    n++;
                }
            }
        }
        return n;
    }

    private String unesc(String s)
    {
        if (s == null)
        {
            return "";
        }
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    private String trunc(String s, int max)
    {
        if (s == null)
        {
            return "";
        }
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    private void collectAiFiles(File dir, List<File> out)
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                collectAiFiles(f, out);
            }
            else if (f.getName().startsWith("Port17_AI_") && f.getName().toLowerCase(Locale.US).endsWith(".xml"))
            {
                out.add(f);
            }
        }
    }

    private List<File> aiTranslationFiles()
    {
        List<File> out = new ArrayList<File>();
        for (Mod mod : new ArrayList<Mod>(mods))
        {
            if (mod.dir == null)
            {
                continue;
            }
            File langs = new File(mod.dir, "Languages");
            if (!langs.isDirectory())
            {
                continue;
            }
            File[] ls = langs.listFiles();
            if (ls == null)
            {
                continue;
            }
            for (File zh : ls)
            {
                if (zh.isDirectory() && zh.getName().toLowerCase(Locale.US).startsWith("chinesesimplified"))
                {
                    collectAiFiles(zh, out);
                }
            }
        }
        return out;
    }

    private void aiShowTranslations()
    {
        final List<File> files = aiTranslationFiles();
        if (files.isEmpty())
        {
            toast("还没有 AI 译文（先点「开始汉化」）");
            return;
        }
        final String[] labels = new String[files.size()];
        for (int i = 0; i < files.size(); i++)
        {
            File f = files.get(i);
            int n = parseLangXml(read(f)).size();
            String p = f.getAbsolutePath();
            int idx = p.indexOf("/Mods/");
            String rel = idx >= 0 ? p.substring(idx + 6) : f.getName();
            rel = rel.replace("Languages/ChineseSimplified/", "");
            labels[i] = rel + "\n" + n + " 条";
        }
        new AlertDialog.Builder(this)
            .setTitle("译文编辑（选一个文件）")
            .setItems(labels, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    editTranslationFile(files.get(w));
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void editTranslationFile(final File f)
    {
        final List<String[]> entries = parseLangXml(read(f));
        if (entries.isEmpty())
        {
            toast("这个文件里没有词条");
            return;
        }
        final String[] labels = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++)
        {
            labels[i] = entries.get(i)[0] + "\n" + trunc(unesc(entries.get(i)[1]), 60);
        }
        new AlertDialog.Builder(this)
            .setTitle(f.getName() + "（点一条修改）")
            .setItems(labels, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    editTranslationEntry(f, entries.get(w)[0], unesc(entries.get(w)[1]));
                }
            })
            .setNegativeButton("返回", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    aiShowTranslations();
                }
            })
            .show();
    }

    private void editTranslationEntry(final File f, final String key, final String current)
    {
        final EditText input = new EditText(this);
        input.setTextSize(14);
        input.setText(current);
        input.setSingleLine(false);
        input.setPadding(dp(10), dp(8), dp(10), dp(8));
        new AlertDialog.Builder(this)
            .setTitle(key)
            .setView(input)
            .setNegativeButton("取消", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    editTranslationFile(f);
                }
            })
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (saveTranslationEntry(f, key, input.getText().toString().trim()))
                    {
                        toast("已保存（进游戏生效）");
                    }
                    else
                    {
                        toast("保存失败");
                    }
                    editTranslationFile(f);
                }
            })
            .setNeutralButton("删除词条", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (saveTranslationEntry(f, key, null))
                    {
                        toast("已删除该词条");
                    }
                    editTranslationFile(f);
                }
            })
            .show();
    }

    private boolean saveTranslationEntry(File f, String key, String value)
    {
        List<String[]> entries = parseLangXml(read(f));
        StringBuilder body = new StringBuilder();
        boolean found = false;
        for (String[] e : entries)
        {
            if (e[0].equals(key))
            {
                found = true;
                if (value == null)
                {
                    continue;
                }
                body.append("  <").append(key).append(">").append(esc(value)).append("</").append(key).append(">\n");
            }
            else
            {
                body.append("  <").append(e[0]).append(">").append(e[1]).append("</").append(e[0]).append(">\n");
            }
        }
        if (!found && value != null)
        {
            body.append("  <").append(key).append(">").append(esc(value)).append("</").append(key).append(">\n");
        }
        String xml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<LanguageData>\n" + body + "</LanguageData>\n";
        return write(f, xml);
    }

    private float readUiScale()
    {
        try
        {
            File f = new File(game, "mobile.txt");
            if (f.isFile())
            {
                String[] lines = read(f).split("\n");
                for (String l : lines)
                {
                    String s = l.trim();
                    if (s.startsWith("uiScale="))
                    {
                        return Float.parseFloat(s.substring(8).trim());
                    }
                }
            }
        }
        catch (Exception ignored)
        {
        }
        return 1.85f;
    }

    private void refreshLauncherDp()
    {
        if (launcherDpChips == null)
        {
            return;
        }
        float[] vs = { 0.85f, 0.92f, 1.00f, 1.10f, 1.20f };
        for (int i = 0; i < launcherDpChips.length; i++)
        {
            styleChip(launcherDpChips[i], Math.abs(vs[i] - uiDp) < 0.005f);
        }
        if (orientPortraitChip != null)
        {
            styleChip(orientPortraitChip, !uiOrientLandscape);
        }
        if (orientLandscapeChip != null)
        {
            styleChip(orientLandscapeChip, uiOrientLandscape);
        }
    }

    private void setLauncherOrient(boolean landscape)
    {
        if (landscape == uiOrientLandscape)
        {
            return;
        }
        uiOrientLandscape = landscape;
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putInt("uiOrient", landscape ? 1 : 0).apply();
        toast(landscape ? "启动器改为横屏，正在重新载入…" : "启动器改为竖屏，正在重新载入…");
        recreate();
    }

    private void setLauncherDp(float v)
    {
        if (Math.abs(v - uiDp) < 0.005f)
        {
            return;
        }
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putFloat("uiDp", v).apply();
        toast("启动器界面大小：" + Math.round(v * 100f) + "%，正在重新载入…");
        recreate();
    }

    private void updatePreview()
    {
        float us = readUiScale();
        float g = portUiValue("hudGlobal", 1f);
        float m = portUiValue("hudMain", 1f);
        float rr = portUiValue("hudRes", 1f);
        boolean sy = portUiValue("hudSync", 0f) > 0.5f;
        if (uiPreview != null)
        {
            uiPreview.update(us, g, m, rr, sy);
        }
        if (hudPreview != null)
        {
            hudPreview.update(us, g, m, rr, sy);
        }
    }

    private void refreshUiScaleUi()
    {
        float cur = readUiScale();
        uiScaleVal = cur;
        if (uiScaleNow != null)
        {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int sw = Math.max(dm.widthPixels, dm.heightPixels);
            int sh = Math.min(dm.widthPixels, dm.heightPixels);
            uiScaleNow.setText("当前 " + padFmt(cur) + "x（" + Math.round(sw / cur) + "×" + Math.round(sh / cur) + " 界面单位）· 改完下次启动游戏生效");
        }
        uiSettingUp = true;
        if (uiScaleNum != null && !uiScaleNum.isFocused())
        {
            uiScaleNum.setText(padFmt(cur));
        }
        if (uiScaleBar != null)
        {
            int p = Math.round((cur - 0.80f) / 0.05f);
            uiScaleBar.setProgress(Math.max(0, Math.min(32, p)));
        }
        uiSettingUp = false;
        if (uiScaleChips != null)
        {
            float[] vs = { 1.25f, 1.40f, 1.60f, 1.85f, 2.00f };
            for (int i = 0; i < uiScaleChips.length; i++)
            {
                styleChip(uiScaleChips[i], Math.abs(vs[i] - cur) < 0.005f);
            }
        }
        updatePreview();
    }

    private void setUiScale(float v)
    {
        try
        {
            v = Math.max(0.50f, Math.min(3.00f, v));
            v = Math.round(v * 20f) / 20f;
            File f = new File(game, "mobile.txt");
            StringBuilder b = new StringBuilder();
            boolean had = false;
            if (f.isFile())
            {
                String[] lines = read(f).split("\n");
                for (String l : lines)
                {
                    String s = l.trim();
                    if (s.length() == 0)
                    {
                        continue;
                    }
                    if (s.startsWith("uiScale="))
                    {
                        b.append("uiScale=").append(padFmt(v)).append("\n");
                        had = true;
                    }
                    else
                    {
                        b.append(s).append("\n");
                    }
                }
            }
            if (!had)
            {
                b.append("uiScale=").append(padFmt(v)).append("\n");
            }
            if (write(f, b.toString()))
            {
                refreshUiScaleUi();
            }
            else
            {
                toast("写 mobile.txt 失败");
            }
        }
        catch (Exception e)
        {
            toast("失败：" + e.getMessage());
        }
    }

    private void setHudAll(float g, float m, float rr, float arch, boolean sy)
    {
        setPortUiValue("hudGlobal", padFmt(g));
        setPortUiValue("hudMain", padFmt(m));
        setPortUiValue("hudRes", padFmt(rr));
        setPortUiValue("hudArch", padFmt(arch));
        setPortUiValue("hudSync", sy ? "1" : "0");
        uiSettingUp = true;
        float[] vs = { g, m, rr, arch };
        for (int i = 0; i < 4; i++)
        {
            int pct = Math.round(vs[i] * 100f);
            if (hudBars != null && i < hudBars.length && hudBars[i] != null)
            {
                hudBars[i].setProgress(Math.max(0, Math.min(100, pct - 50)));
            }
            if (hudNums != null && i < hudNums.length && hudNums[i] != null && !hudNums[i].isFocused())
            {
                hudNums[i].setText(String.valueOf(pct));
            }
            if (hudVals != null && i < hudVals.length && hudVals[i] != null)
            {
                hudVals[i].setText(pct + "%");
            }
        }
        if (hudSyncBox != null)
        {
            hudSyncBox.setChecked(sy);
        }
        uiSettingUp = false;
        updatePreview();
    }

    private void setHudValue(String key, int pct, int idx, boolean fromNum)
    {
        pct = Math.max(50, Math.min(150, pct));
        setPortUiValue(key, padFmt(pct / 100f));
        uiSettingUp = true;
        if (hudBars != null && idx >= 0 && idx < hudBars.length && hudBars[idx] != null)
        {
            hudBars[idx].setProgress(pct - 50);
        }
        if (hudNums != null && idx >= 0 && idx < hudNums.length && hudNums[idx] != null && !fromNum && !hudNums[idx].isFocused())
        {
            hudNums[idx].setText(String.valueOf(pct));
        }
        if (hudVals != null && idx >= 0 && idx < hudVals.length && hudVals[idx] != null)
        {
            hudVals[idx].setText(pct + "%");
        }
        uiSettingUp = false;
        updatePreview();
    }

    private float portUiValue(String key, float defVal)
    {
        try
        {
            File f = new File(game, "portui.txt");
            if (f.isFile())
            {
                String[] lines = read(f).split("\n");
                for (String l : lines)
                {
                    String s = l.trim();
                    if (s.startsWith(key + "="))
                    {
                        return Float.parseFloat(s.substring(key.length() + 1).trim());
                    }
                }
            }
        }
        catch (Exception ignored)
        {
        }
        return defVal;
    }

    private void setPortUiValue(String key, String val)
    {
        try
        {
            File f = new File(game, "portui.txt");
            StringBuilder b = new StringBuilder();
            boolean had = false;
            if (f.isFile())
            {
                String[] lines = read(f).split("\n");
                for (String l : lines)
                {
                    String s = l.trim();
                    if (s.length() == 0)
                    {
                        continue;
                    }
                    if (s.startsWith(key + "="))
                    {
                        b.append(key).append("=").append(val).append("\n");
                        had = true;
                    }
                    else
                    {
                        b.append(s).append("\n");
                    }
                }
            }
            if (!had)
            {
                b.append(key).append("=").append(val).append("\n");
            }
            write(f, b.toString());
        }
        catch (Exception e)
        {
            toast("写 portui.txt 失败：" + e.getMessage());
        }
    }

    private int zipTreeCount(ZipOutputStream zos, File dir, String prefix)
    {
        int n = 0;
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return 0;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                String nm = f.getName();
                if ("Logs".equals(nm) || "Crashes".equals(nm) || "ShaderCache".equals(nm) || "TextureCache".equals(nm)
                    || "HardwareProfile".equals(nm))
                {
                    continue;
                }
                n += zipTreeCount(zos, f, prefix + nm + "/");
            }
            else
            {
                try
                {
                    zos.putNextEntry(new ZipEntry(prefix + f.getName()));
                    InputStream in = new FileInputStream(f);
                    byte[] buf = new byte[16384];
                    int r;
                    while ((r = in.read(buf)) > 0)
                    {
                        zos.write(buf, 0, r);
                    }
                    in.close();
                    zos.closeEntry();
                    n++;
                }
                catch (Exception ignored)
                {
                }
            }
        }
        return n;
    }

    private File migrateTarget(String nm)
    {
        String s = nm.replace('\\', '/');
        if (s.startsWith("./"))
        {
            s = s.substring(2);
        }
        if (s.startsWith("files/"))
        {
            s = s.substring(6);
        }
        if (s.length() == 0 || s.startsWith("/") || s.contains(".."))
        {
            return null;
        }
        if (s.startsWith("game/"))
        {
            String r = s.substring(5);
            if (r.startsWith("Mods/") || r.startsWith("padborders/") || r.startsWith("padcursors/")
                || r.equals("portpad.json") || r.equals("mobile.txt") || r.equals("portui.txt"))
            {
                return new File(ext, s);
            }
            return null;
        }
        if (s.startsWith("home/"))
        {
            return new File(ext, s);
        }
        if (s.startsWith("Mods/"))
        {
            return new File(game, s);
        }
        if (s.equals("portpad.json") || s.equals("mobile.txt") || s.equals("portui.txt"))
        {
            return new File(game, s);
        }
        if (s.startsWith("padborders/") || s.startsWith("padcursors/"))
        {
            return new File(game, s);
        }
        int mi = s.indexOf("/Mods/");
        if (mi >= 0)
        {
            return new File(new File(game, "Mods"), s.substring(mi + 6));
        }
        if (s.startsWith("Saves/"))
        {
            return new File(ludeon, s);
        }
        int si = s.indexOf("/Saves/");
        if (si >= 0)
        {
            return new File(ludeon, "Saves/" + s.substring(si + 7));
        }
        if (s.startsWith("Config/"))
        {
            String r = s.substring(7);
            if (r.startsWith("Mod_") || r.indexOf('/') > 0)
            {
                return new File(ludeon, s);
            }
            return null;
        }
        int ci = s.indexOf("/Config/");
        if (ci >= 0)
        {
            return new File(ludeon, "Config/" + s.substring(ci + 8));
        }
        if (s.toLowerCase(Locale.US).endsWith(".rws"))
        {
            int sl = s.lastIndexOf('/');
            String base = sl >= 0 ? s.substring(sl + 1) : s;
            return uniqueSave(base);
        }
        return null;
    }

    private void migrateExport()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/zip");
            i.putExtra(Intent.EXTRA_TITLE, "port17-migrate-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".zip");
            startActivityForResult(i, REQ_MIGRATE_EXPORT);
        }
        catch (Exception e)
        {
            toast("打不开保存对话框：" + e.getMessage());
        }
    }

    private void migrateImport()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_MIGRATE_IMPORT);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    private List<Uri> pickedUris(Intent data)
    {
        List<Uri> uris = new ArrayList<Uri>();
        try
        {
            if (data.getClipData() != null)
            {
                android.content.ClipData cd = data.getClipData();
                for (int i = 0; i < cd.getItemCount(); i++)
                {
                    uris.add(cd.getItemAt(i).getUri());
                }
            }
            else if (data.getData() != null)
            {
                uris.add(data.getData());
            }
        }
        catch (Exception ignored)
        {
        }
        return uris;
    }

    // ---- RML (mod list file, the format RimSort uses) ----

    private String buildRml()
    {
        StringBuilder b = new StringBuilder();
        b.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<savedModList>\n\t<meta>\n");
        b.append("\t\t<gameVersion>").append(esc(gameVersion())).append("</gameVersion>\n");
        b.append("\t\t<modIds>\n");
        for (String id : order)
        {
            b.append("\t\t\t<li>").append(esc(id)).append("</li>\n");
        }
        b.append("\t\t</modIds>\n\t\t<modNames>\n");
        for (String id : order)
        {
            b.append("\t\t\t<li>").append(esc(modNameOf(id))).append("</li>\n");
        }
        b.append("\t\t</modNames>\n\t</meta>\n\t<modList>\n\t\t<ids>\n");
        for (String id : order)
        {
            b.append("\t\t\t<li>").append(esc(id)).append("</li>\n");
        }
        b.append("\t\t</ids>\n\t\t<names>\n");
        for (String id : order)
        {
            b.append("\t\t\t<li>").append(esc(modNameOf(id))).append("</li>\n");
        }
        b.append("\t\t</names>\n\t</modList>\n</savedModList>\n");
        return b.toString();
    }

    private String modNameOf(String id)
    {
        Mod m = byId(id);
        return m == null || m.name.length() == 0 ? id : m.name;
    }

    private static String esc(String s)
    {
        if (s == null)
        {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private List<String> parseRml(String xml)
    {
        if (xml == null)
        {
            return new ArrayList<String>();
        }
        // the game's own savedModList (.rml): <modList><ids><li>... ; <meta><modIds><li>...
        List<String> ids = liBlock(xml, "<modList>", "</modList>", "<ids>", "</ids>");
        if (!ids.isEmpty())
        {
            return ids;
        }
        ids = liBlock(xml, null, null, "<modIds>", "</modIds>");
        if (!ids.isEmpty())
        {
            return ids;
        }
        ids = liBlock(xml, null, null, "<Mods>", "</Mods>");
        if (!ids.isEmpty())
        {
            return ids;
        }
        return parseActive(xml);
    }

    private List<String> liBlock(String xml, String outerOpen, String outerClose, String open, String close)
    {
        String src = xml;
        if (outerOpen != null)
        {
            int a = xml.indexOf(outerOpen);
            if (a < 0)
            {
                return new ArrayList<String>();
            }
            int b = xml.indexOf(outerClose, a);
            src = b > a ? xml.substring(a, b) : xml.substring(a);
        }
        int i = src.indexOf(open);
        if (i < 0)
        {
            return new ArrayList<String>();
        }
        int j = src.indexOf(close, i);
        String block = j > i ? src.substring(i, j) : src.substring(i);
        List<String> ids = new ArrayList<String>();
        Matcher li = LI.matcher(block);
        while (li.find())
        {
            ids.add(li.group(1).trim());
        }
        return ids;
    }

    private void exportRml()
    {
        final String[] opts = { "导出为文件…（系统保存对话框）", "存到 ModLists（游戏内「模组」页能载入）" };
        new AlertDialog.Builder(this)
            .setTitle("导出当前排序（.rml）")
            .setItems(opts, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    if (w == 0)
                    {
                        exportRmlFile();
                    }
                    else
                    {
                        exportRmlToModLists();
                    }
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void exportRmlFile()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("text/xml");
            i.putExtra(Intent.EXTRA_TITLE, "port17-mods-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".rml");
            startActivityForResult(i, REQ_RML_EXPORT);
        }
        catch (Exception e)
        {
            toast("打不开保存对话框：" + e.getMessage());
        }
    }

    private void exportRmlToModLists()
    {
        File dir = new File(ludeon, "ModLists");
        if (!dir.isDirectory())
        {
            dir.mkdirs();
        }
        final String def = "port17-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(def);
        input.setTextSize(15);
        input.setTextColor(C_TEXT);
        LinearLayout box2 = new LinearLayout(this);
        box2.setOrientation(LinearLayout.VERTICAL);
        box2.setPadding(dp(16), dp(8), dp(16), dp(4));
        box2.addView(tv("列表名字（游戏里模组页的「载入」列表会显示它）", 12, C_MUTED, false));
        box2.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
            .setTitle("存到 ModLists")
            .setView(box2)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    String name = snapshotName(input.getText().toString(), def);
                    File f = new File(new File(ludeon, "ModLists"), name + ".rml");
                    if (write(f, buildRml()))
                    {
                        toast("已存到 ModLists：" + name + ".rml（游戏里模组页 → 载入能看到）");
                    }
                    else
                    {
                        toast("保存失败");
                    }
                }
            })
            .show();
    }

    private void importRml()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_RML_IMPORT);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    // ---- saves (Saves/*.rws) export / import ----

    private File uniqueSave(String name)
    {
        File dir = new File(ludeon, "Saves");
        if (!dir.isDirectory())
        {
            dir.mkdirs();
        }
        String base = name;
        String ext = "";
        int dot = base.lastIndexOf('.');
        if (dot > 0)
        {
            ext = base.substring(dot);
            base = base.substring(0, dot);
        }
        File f = new File(dir, base + ext);
        int n = 2;
        while (f.exists())
        {
            f = new File(dir, base + " (" + n + ")" + ext);
            n++;
        }
        return f;
    }

    private void refreshSaveStatsAsync()
    {
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final long[] saves = saveInfo();
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        saveCount = (int)saves[0];
                        saveBytes = saves[1];
                        if (statVal[1] != null)
                        {
                            statVal[1].setText(saveCount + " 份");
                            statSub[1].setText(saveBytes > 0 ? sizeText(saveBytes) : "还没有存档");
                        }
                    }
                });
            }
        }, "save-stats").start();
    }

    private void exportSaves()
    {
        File[] fs = new File(ludeon, "Saves").listFiles();
        boolean any = false;
        if (fs != null)
        {
            for (File f : fs)
            {
                if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".rws"))
                {
                    any = true;
                    break;
                }
            }
        }
        if (!any)
        {
            toast("还没有存档");
            return;
        }
        try
        {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/zip");
            i.putExtra(Intent.EXTRA_TITLE, "port17-saves-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".zip");
            startActivityForResult(i, REQ_SAVE_EXPORT);
        }
        catch (Exception e)
        {
            toast("打不开保存对话框：" + e.getMessage());
        }
    }

    private void importSaves()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, REQ_SAVE_IMPORT);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    private static final String[] MODDATA_DIRS = { "CharacterEditor", "Xenotypes", "RimTalk" };

    private boolean modDataPathAllowed(String nm)
    {
        for (String d : MODDATA_DIRS)
        {
            if (nm.startsWith(d + "/"))
            {
                return true;
            }
        }
        if (!nm.startsWith("Config/"))
        {
            return false;
        }
        String rest = nm.substring(7);
        int sl = rest.indexOf('/');
        if (sl < 0)
        {
            return rest.startsWith("Mod_") && rest.endsWith(".xml");
        }
        return !rest.startsWith("snapshots/");
    }

    private void addZipDir(ZipOutputStream zos, File dir, String prefix, int[] count) throws Exception
    {
        File[] fs = dir.listFiles();
        if (fs == null)
        {
            return;
        }
        for (File f : fs)
        {
            if (f.isDirectory())
            {
                addZipDir(zos, f, prefix + f.getName() + "/", count);
            }
            else
            {
                addZipFile(zos, f, prefix + f.getName(), count);
            }
        }
    }

    private void addZipFile(ZipOutputStream zos, File f, String name, int[] count) throws Exception
    {
        if (!f.isFile())
        {
            return;
        }
        zos.putNextEntry(new ZipEntry(name));
        InputStream in = new FileInputStream(f);
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) > 0)
        {
            zos.write(buf, 0, r);
        }
        in.close();
        zos.closeEntry();
        count[0]++;
    }

    private void exportModData()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/zip");
            i.putExtra(Intent.EXTRA_TITLE, "port17-moddata-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".zip");
            startActivityForResult(i, REQ_MODDATA_EXPORT);
        }
        catch (Exception e)
        {
            toast("打不开保存对话框：" + e.getMessage());
        }
    }

    private void importModData()
    {
        try
        {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_MODDATA_IMPORT);
        }
        catch (Exception e)
        {
            toast("打不开文件选择器：" + e.getMessage());
        }
    }

    private void exportSingleSave()
    {
        File dir = new File(ludeon, "Saves");
        File[] fs = dir.listFiles();
        final List<File> list = new ArrayList<File>();
        if (fs != null)
        {
            for (File f : fs)
            {
                if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".rws"))
                {
                    list.add(f);
                }
            }
        }
        if (list.isEmpty())
        {
            toast("还没有存档");
            return;
        }
        Collections.sort(list, new Comparator<File>()
        {
            @Override
            public int compare(File a, File b)
            {
                return a.lastModified() == b.lastModified() ? a.getName().compareTo(b.getName())
                    : (a.lastModified() < b.lastModified() ? 1 : -1);
            }
        });
        final String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++)
        {
            names[i] = list.get(i).getName() + "\n"
                + new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(list.get(i).lastModified()))
                + " · " + sizeText(list.get(i).length());
        }
        new AlertDialog.Builder(this)
            .setTitle("选择要导出的存档")
            .setItems(names, new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    File f = list.get(w);
                    pendingSaveExport = f.getName();
                    try
                    {
                        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.setType("application/octet-stream");
                        i.putExtra(Intent.EXTRA_TITLE, f.getName());
                        startActivityForResult(i, REQ_SAVE_EXPORT_ONE);
                    }
                    catch (Exception e)
                    {
                        pendingSaveExport = null;
                        toast("打不开保存对话框：" + e.getMessage());
                    }
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private final class ModAdapter extends BaseAdapter
    {
        private final int which;

        ModAdapter(int w)
        {
            which = w;
        }

        int tabIndex()
        {
            return which < 0 ? modTab : which;
        }

        @Override
        public int getCount()
        {
            return (tabIndex() == 0 ? activeView : inactiveView).size();
        }

        @Override
        public Object getItem(int position)
        {
            return (tabIndex() == 0 ? activeView : inactiveView).get(position);
        }

        @Override
        public long getItemId(int position)
        {
            return position;
        }

        @Override
        public View getView(final int position, View reuse, ViewGroup parent)
        {
            final boolean active = tabIndex() == 0;
            final Mod mod = (Mod)getItem(position);
            final boolean picked = mod.id.equals(pickModId);
            final boolean checked = sel.contains(mod.id);
            LinearLayout row = new LinearLayout(LauncherActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(active ? (selMode && checked ? 0xFF233A2E : (picked ? 0xFF3A3320 : 0xFF1E242C)) : (selMode && checked ? 0xFF233A2E : 0xFF181D24));
            row.setPadding(dp(6), dp(6), dp(6), dp(6));
            row.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    if (selMode)
                    {
                        toggleSel(mod);
                        return;
                    }
                    if (moveId != null)
                    {
                        return;
                    }
                    if (rowTapHandler == null)
                    {
                        rowTapHandler = new android.os.Handler(android.os.Looper.getMainLooper());
                    }
                    if (rowTapRun != null && mod.id.equals(rowTapId))
                    {
                        rowTapHandler.removeCallbacks(rowTapRun);
                        rowTapRun = null;
                        rowTapId = null;
                        if (!isCore(mod.id))
                        {
                            toggle(active, position);
                        }
                        else
                        {
                            toast(mod.name + " 是游戏本体，不能关闭");
                        }
                        return;
                    }
                    rowTapId = mod.id;
                    rowTapRun = new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            rowTapRun = null;
                            rowTapId = null;
                            details(mod);
                        }
                    };
                    rowTapHandler.postDelayed(rowTapRun, 300);
                }
            });

            // leftmost status icon: version (1.6 yellow ?, below 1.6 red ?), incompat (red !), load order (yellow !)
            String sup = mod.supported == null ? "" : mod.supported;
            boolean ok17 = sup.contains("1.7");
            boolean has16 = sup.contains("1.6");
            boolean warn16 = !ok17 && has16;
            boolean warnOld = !ok17 && !has16 && sup.trim().length() > 0;
            boolean redBang = !mod.present;
            boolean yellowBang = false;
            for (String iss : issues)
            {
                if (iss.endsWith(mod.id) || iss.endsWith(mod.name))
                {
                    if (iss.startsWith("缺文件夹") || iss.startsWith("缺依赖"))
                    {
                        redBang = true;
                    }
                    else if (iss.startsWith("未标 1.7"))
                    {
                        yellowBang = true;
                    }
                }
            }
            if (active && order.contains(mod.id))
            {
                int me = order.indexOf(mod.id);
                for (int k = 0; k < mod.after.size(); k++)
                {
                    int di = orderIndexCi(mod.after.get(k));
                    if (di >= 0 && di > me)
                    {
                        yellowBang = true;
                    }
                }
                for (int k = 0; k < mod.before.size(); k++)
                {
                    int di = orderIndexCi(mod.before.get(k));
                    if (di >= 0 && di < me)
                    {
                        yellowBang = true;
                    }
                }
                if (isOfficial(mod.id))
                {
                    // 官方内容必须是 Core → Royalty → Ideology → Biotech → Anomaly → Odyssey 这个顺序
                    int myIdx = officialCanon(mod.id);
                    for (int k = 0; k < order.size(); k++)
                    {
                        int c = officialCanon(order.get(k));
                        if (c < 0)
                        {
                            continue;
                        }
                        if (c < myIdx && k > me)
                        {
                            yellowBang = true;
                            break;
                        }
                        if (c > myIdx && k < me)
                        {
                            yellowBang = true;
                            break;
                        }
                    }
                }
            }
            boolean orangeBang = false;
            boolean orangeQ = false;
            try
            {
                org.json.JSONObject crules = communityRulesCached();
                if (crules != null && active && order.contains(mod.id))
                {
                    org.json.JSONObject rr = crules.optJSONObject(mod.id.toLowerCase(Locale.US));
                    if (rr == null)
                    {
                        rr = crules.optJSONObject(mod.id);
                    }
                    if (rr != null)
                    {
                        org.json.JSONObject inc = rr.optJSONObject("incompatibleWith");
                        if (inc != null && inc.length() > 0)
                        {
                            redBang = true;
                        }
                        int mi = order.indexOf(mod.id);
                        if (rr.has("loadTop") && mi > 0)
                        {
                            orangeBang = true;
                        }
                        if (rr.has("loadBottom") && mi < order.size() - 1)
                        {
                            orangeBang = true;
                        }
                        org.json.JSONObject la = rr.optJSONObject("loadAfter");
                        if (la != null)
                        {
                            java.util.Iterator<String> tg = la.keys();
                            while (tg.hasNext())
                            {
                                int ti = orderIndexCi(tg.next());
                                if (ti >= 0 && ti > mi)
                                {
                                    orangeQ = true;
                                }
                            }
                        }
                        org.json.JSONObject lb = rr.optJSONObject("loadBefore");
                        if (lb != null)
                        {
                            java.util.Iterator<String> tg = lb.keys();
                            while (tg.hasNext())
                            {
                                int ti = orderIndexCi(tg.next());
                                if (ti >= 0 && ti < mi)
                                {
                                    orangeQ = true;
                                }
                            }
                        }
                    }
                }
                if (active && order.contains(mod.id))
                {
                    int mi = order.indexOf(mod.id);
                    List<String[]> crs = customRules();
                    for (int ci = 0; ci < crs.size(); ci++)
                    {
                        String[] r = crs.get(ci);
                        if (r == null || r.length < 3 || !r[1].equalsIgnoreCase(mod.id))
                        {
                            continue;
                        }
                        int ti = orderIndexCi(r[2]);
                        if (ti < 0)
                        {
                            continue;
                        }
                        if ("before".equals(r[0]) && ti < mi)
                        {
                            orangeQ = true;
                        }
                        else if ("after".equals(r[0]) && ti > mi)
                        {
                            orangeQ = true;
                        }
                    }
                }
            }
            catch (Throwable ignored)
            {
            }
            String mark = null;
            int markColor = 0;
            if (redBang)
            {
                mark = "!";
                markColor = C_BAD;
            }
            else if (yellowBang)
            {
                mark = "!";
                markColor = C_WARN;
            }
            else if (orangeBang)
            {
                mark = "!";
                markColor = 0xFFE08A3C;
            }
            else if (orangeQ)
            {
                mark = "?";
                markColor = 0xFFE08A3C;
            }
            else if (warnOld)
            {
                mark = "?";
                markColor = C_BAD;
            }
            else if (warn16)
            {
                mark = "?";
                markColor = C_WARN;
            }
            android.view.View tynanArrow = new android.view.View(LauncherActivity.this)
            {
                @Override
                protected void onDraw(android.graphics.Canvas canvas)
                {
                    float w = getWidth();
                    float h = getHeight();
                    if (w < 2f || h < 2f)
                    {
                        return;
                    }
                    android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                    p.setShader(new android.graphics.LinearGradient(0, h, w, 0, 0xFF8A6A1F, 0xFFF6DA6E, android.graphics.Shader.TileMode.CLAMP));
                    android.graphics.Path path = new android.graphics.Path();
                    path.moveTo(w * 0.90f, h * 0.5f);
                    path.lineTo(w * 0.10f, h * 0.08f);
                    path.lineTo(w * 0.10f, h * 0.92f);
                    path.close();
                    canvas.drawPath(path, p);
                    p.setShader(null);
                    p.setStyle(android.graphics.Paint.Style.STROKE);
                    p.setStrokeWidth(1.2f);
                    p.setColor(0xFF3A2E10);
                    canvas.drawPath(path, p);
                }
            };
            tynanArrow.setTag("tynanArrow");
            tynanArrow.setVisibility(View.GONE);
            row.addView(tynanArrow, new LinearLayout.LayoutParams(dp(14), dp(14)));

            TextView num = tv(selMode ? (checked ? "☑" : "☐") : ("#" + pad3(position + 1)), selMode ? 15 : 11,
                selMode ? (checked ? C_GOLD : C_MUTED) : (picked ? C_GOLD : C_MUTED), selMode ? checked : picked);
            num.setGravity(Gravity.CENTER_VERTICAL);
            num.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    if (selMode)
                    {
                        toggleSel(mod);
                    }
                    else if (active)
                    {
                        pickByNumber(mod, position, true);
                    }
                }
            });
            row.addView(num, new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.MATCH_PARENT));

            FrameLayout iconBox = new FrameLayout(LauncherActivity.this);
            Bitmap bmp = iconOf(mod);
            if (bmp != null)
            {
                android.widget.ImageView iv = new android.widget.ImageView(LauncherActivity.this);
                iv.setImageBitmap(bmp);
                iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundColor(colorFor(mod.id));
                iconBox.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            else
            {
                TextView letter = tv(letterOf(mod), 16, 0xFFFFFFFF, true);
                letter.setGravity(Gravity.CENTER);
                letter.setBackground(round(colorFor(mod.id), 0, 4));
                iconBox.addView(letter, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            row.addView(iconBox, new LinearLayout.LayoutParams(dp(36), dp(36)));

            LinearLayout col = new LinearLayout(LauncherActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(8), 0, dp(4), 0);
            col.addView(tv(mod.name, 15, active ? C_TEXT : C_MUTED, active));
            StringBuilder sub = new StringBuilder(mod.id);
            if (mod.dir != null)
            {
                String wsfn = mod.dir.getName();
                boolean wsDigits = wsfn.length() >= 5;
                for (int wi = 0; wi < wsfn.length() && wsDigits; wi++)
                {
                    if (wsfn.charAt(wi) < '0' || wsfn.charAt(wi) > '9')
                    {
                        wsDigits = false;
                    }
                }
                if (wsDigits)
                {
                    sub.append(" · 工坊#").append(wsfn);
                }
            }
            if (!mod.present)
            {
                sub.append(" · 缺文件夹");
            }
            col.addView(tv(sub.toString(), 11, C_MUTED, false));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // supported version tag: 1.7 green / 1.6 yellow / older red (official content green)
            TextView verTag = pillText(modVersionLabel(mod), C_CARD2, modVersionColor(mod), C_LINE2, 4);
            verTag.setTextSize(10);
            verTag.setPadding(dp(6), dp(2), dp(6), dp(2));
            LinearLayout.LayoutParams vtp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vtp.leftMargin = dp(2);
            vtp.rightMargin = dp(2);
            row.addView(verTag, vtp);
            if (mark != null)
            {
                final String fmark = mark;
                final int fcolor = markColor;
                android.view.View warn = new android.view.View(LauncherActivity.this)
                {
                    @Override
                    protected void onDraw(android.graphics.Canvas canvas)
                    {
                        float w = getWidth();
                        float h = getHeight();
                        if (w < 2f || h < 2f)
                        {
                            return;
                        }
                        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                        p.setColor(fcolor);
                        p.setStyle(android.graphics.Paint.Style.STROKE);
                        p.setStrokeWidth(Math.max(1f, h * 0.08f));
                        p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                        android.graphics.Path path = new android.graphics.Path();
                        path.moveTo(w * 0.5f, h * 0.08f);
                        path.lineTo(w * 0.95f, h * 0.92f);
                        path.lineTo(w * 0.05f, h * 0.92f);
                        path.close();
                        canvas.drawPath(path, p);
                        p.setStyle(android.graphics.Paint.Style.FILL);
                        p.setTextSize(h * 0.56f);
                        p.setTextAlign(android.graphics.Paint.Align.CENTER);
                        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                        canvas.drawText(fmark, w * 0.5f, h * 0.86f, p);
                    }
                };
                LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(dp(18), dp(18));
                stp.leftMargin = dp(3);
                row.addView(warn, stp);
            }

            if (active && !selMode && moveId != null)
            {
                if (moveId.equals(mod.id))
                {
                    TextView mt = tv("移动中", 11, C_GOLD, true);
                    row.addView(mt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    TextView cx = tv("取消", 12, C_BAD, true);
                    cx.setPadding(dp(6), dp(4), dp(6), dp(4));
                    cx.setOnClickListener(new View.OnClickListener()
                    {
                        @Override
                        public void onClick(View v)
                        {
                            moveId = null;
                            refreshLists();
                        }
                    });
                    row.addView(cx, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                else
                {
                    TextView up = tv("放上面", 11, C_GOLD, true);
                    up.setPadding(dp(4), dp(4), dp(4), dp(4));
                    up.setOnClickListener(new View.OnClickListener()
                    {
                        @Override
                        public void onClick(View v)
                        {
                            movePlace(mod.id, true);
                        }
                    });
                    row.addView(up, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    TextView dn = tv("放下面", 11, C_GOLD, true);
                    dn.setPadding(dp(4), dp(4), dp(4), dp(4));
                    dn.setOnClickListener(new View.OnClickListener()
                    {
                        @Override
                        public void onClick(View v)
                        {
                            movePlace(mod.id, false);
                        }
                    });
                    row.addView(dn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
            }
            else if (active && !selMode && false)
            {
                TextView x = tv("✕", 16, C_BAD, true);
                x.setGravity(Gravity.CENTER);
                x.setOnClickListener(new View.OnClickListener()
                {
                    @Override
                    public void onClick(View v)
                    {
                        toggle(true, position);
                    }
                });
                row.addView(x, new LinearLayout.LayoutParams(dp(36), dp(36)));

                TextView handle = tv("☰", 18, C_MUTED, false);
                handle.setGravity(Gravity.CENTER);
                final float[] dragDownY = new float[] { 0f };
                final boolean[] dragMoving = new boolean[] { false };
                handle.setOnTouchListener(new View.OnTouchListener()
                {
                    @Override
                    public boolean onTouch(View v, android.view.MotionEvent ev)
                    {
                        int action = ev.getActionMasked();
                        if (action == android.view.MotionEvent.ACTION_DOWN)
                        {
                            dragDownY[0] = ev.getRawY();
                            dragMoving[0] = false;
                            if (v.getParent() != null)
                            {
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                            return true;
                        }
                        if (action == android.view.MotionEvent.ACTION_MOVE)
                        {
                            if (!dragMoving[0] && Math.abs(ev.getRawY() - dragDownY[0]) > dp(8))
                            {
                                dragMoving[0] = true;
                                dragModId = mod.id;
                            }
                            if (dragMoving[0])
                            {
                                dragHover(ev.getRawX(), ev.getRawY());
                            }
                            return true;
                        }
                        if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL)
                        {
                            if (v.getParent() != null)
                            {
                                v.getParent().requestDisallowInterceptTouchEvent(false);
                            }
                            if (dragMoving[0])
                            {
                                dragMoving[0] = false;
                                if (action == android.view.MotionEvent.ACTION_UP)
                                {
                                    finishDragAt(ev.getRawX(), ev.getRawY());
                                }
                                else
                                {
                                    dragModId = null;
                                    dragHoverView = null;
                                    refreshLists();
                                }
                            }
                            else if (action == android.view.MotionEvent.ACTION_UP)
                            {
                                moveMenu(position);
                            }
                            return true;
                        }
                        return false;
                    }
                });
                row.addView(handle, new LinearLayout.LayoutParams(dp(36), dp(36)));
            }
            else if (!selMode && false)
            {
                TextView add = tv("＋", 16, C_GOLD, true);
                add.setGravity(Gravity.CENTER);
                add.setOnClickListener(new View.OnClickListener()
                {
                    @Override
                    public void onClick(View v)
                    {
                        toggle(false, position);
                    }
                });
                row.addView(add, new LinearLayout.LayoutParams(dp(36), dp(36)));
            }
            if (dragMode && !selMode && (active || landTwoLists))
            {
                if (landTwoLists)
                {
                    attachLandRowDrag(row, mod, active ? 0 : 1, position);
                }
                else
                {
                    attachRowDrag(row, mod, position);
                }
            }
            else
            {
                row.setOnClickListener(new View.OnClickListener()
                {
                    @Override
                    public void onClick(View v)
                    {
                        if (selMode)
                        {
                            toggleSel(mod);
                            return;
                        }
                        if (moveId != null)
                        {
                            return;
                        }
                        if (rowTapHandler == null)
                        {
                            rowTapHandler = new android.os.Handler(android.os.Looper.getMainLooper());
                        }
                        if (rowTapRun != null && mod.id.equals(rowTapId))
                        {
                            rowTapHandler.removeCallbacks(rowTapRun);
                            rowTapRun = null;
                            rowTapId = null;
                            if (!isCore(mod.id))
                            {
                                toggle(active, position);
                            }
                            else
                            {
                                toast(mod.name + " 是游戏本体，不能关闭");
                            }
                            return;
                        }
                        rowTapId = mod.id;
                        rowTapRun = new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                rowTapRun = null;
                                rowTapId = null;
                                details(mod);
                            }
                        };
                        rowTapHandler.postDelayed(rowTapRun, 300);
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener()
                {
                    @Override
                    public boolean onLongClick(View v)
                    {
                        if (selMode)
                        {
                            return false;
                        }
                        return longPress(active, position);
                    }
                });
            }
            return row;
        }
    }


    // ---- launcher-side virtual pad editor: game/portpad.json ----

    private float clamp01(float v)
    {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private float round3(float v)
    {
        return Math.round(v * 1000f) / 1000f;
    }

    private String padFmt(float v)
    {
        if (Math.abs(v - Math.round(v)) < 0.0005f)
        {
            return String.valueOf((int)Math.round(v));
        }
        return String.format(Locale.US, "%.2f", v);
    }

    private float padGameW()
    {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.max(dm.widthPixels, dm.heightPixels);
    }

    private float padAspect()
    {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int a = Math.max(dm.widthPixels, dm.heightPixels);
        int b = Math.max(1, Math.min(dm.widthPixels, dm.heightPixels));
        return (float)a / (float)b;
    }

    // One UI unit in preview pixels: the game keeps controls at 1.35x fixed pixels by default.
    private float padUnit(float previewW)
    {
        return (padFixed ? 1.35f : 1.6f) * previewW / padGameW();
    }

    private void padLoad()
    {
        padCtls.clear();
        padRoot = null;
        padDirty = false;
        padSel = -1;
        if (pendingPadJson != null)
        {
            try
            {
                padRoot = new JSONObject(pendingPadJson);
            }
            catch (Exception e)
            {
                padRoot = null;
            }
            padLoaded = true;
            padSel = pendingPadSel;
            padDirty = pendingPadDirty;
            pendingPadJson = null;
            if (padRoot != null)
            {
                padParseCtls();
                padSyncCache();
            }
            padRefreshViews();
            return;
        }
        File f = new File(game, "portpad.json");
        if (f.isFile())
        {
            try
            {
                padRoot = new JSONObject(read(f));
            }
            catch (Exception e)
            {
                padRoot = null;
            }
        }
        if (padRoot != null)
        {
            padParseCtls();
            padSyncCache();
        }
        padLoaded = true;
        padRefreshViews();
    }

    private void padParseCtls()
    {
        padCtls.clear();
        if (padRoot == null)
        {
            return;
        }
        JSONArray arr = padRoot.optJSONArray("controls");
        if (arr == null)
        {
            return;
        }
        for (int i = 0; i < arr.length(); i++)
        {
            JSONObject o = arr.optJSONObject(i);
            if (o == null)
            {
                continue;
            }
            PadCtl c = new PadCtl();
            c.index = i;
            c.obj = o;
            padCtlSync(c);
            padCtls.add(c);
        }
    }

    private void padCtlSync(PadCtl c)
    {
        JSONObject o = c.obj;
        c.id = o.optString("id", "");
        c.label = o.optString("label", "");
        c.keyName = o.optString("keyName", "");
        c.kind = o.optInt("kind", 3);
        c.style = o.optInt("style", 0);
        c.sides = (int)Math.round(o.optDouble("sides", 4));
        c.tint = o.optInt("tint", 0);
        c.nx = (float)o.optDouble("nx", 0.5);
        c.ny = (float)o.optDouble("ny", 0.5);
        c.scale = (float)o.optDouble("scale", 1);
        c.wScale = (float)o.optDouble("wScale", 1);
        c.hScale = (float)o.optDouble("hScale", 1);
        c.rot = (float)o.optDouble("rot", 0);
        c.alpha = (float)o.optDouble("alpha", 1);
        c.customColor = o.optBoolean("customColor", false);
        c.cr = o.optInt("cr", 38);
        c.cg = o.optInt("cg", 87);
        c.cb = o.optInt("cb", 153);
        c.ca = o.optInt("ca", 140);
        c.borderOn = o.optBoolean("borderOn", false);
        c.borderW = (float)o.optDouble("borderW", 2);
        c.borderR = o.optInt("borderR", 255);
        c.borderG = o.optInt("borderG", 255);
        c.borderB = o.optInt("borderB", 255);
        c.borderA = o.optInt("borderA", 200);
        c.borderMode = o.optInt("borderMode", 0);
        c.borderStyle = o.optString("borderStyle", "");
        c.knobTint = o.optInt("knobTint", 0);
        c.knobCustom = o.optBoolean("knobCustom", false);
        c.kcr = o.optInt("kcr", 255);
        c.kcg = o.optInt("kcg", 255);
        c.kcb = o.optInt("kcb", 255);
        c.kca = o.optInt("kca", 61);
        c.tap = o.optBoolean("tap", true);
    }

    private void padSyncCache()
    {
        if (padRoot == null)
        {
            return;
        }
        padChipNX = (float)padRoot.optDouble("chipNX", 0.5);
        padChipNY = (float)padRoot.optDouble("chipNY", 0.03);
        padChipScale = (float)padRoot.optDouble("chipScale", 1);
        padChipW = (float)padRoot.optDouble("chipW", 1);
        padChipH = (float)padRoot.optDouble("chipH", 1);
        padChipAlpha = (float)padRoot.optDouble("chipAlpha", 1);
        padFixed = padRoot.optBoolean("fixedSize", true);
    }

    private void padInvalidate()
    {
        if (padBig != null)
        {
            padBig.invalidate();
        }
        if (padMini != null)
        {
            padMini.invalidate();
        }
        if (padSim != null)
        {
            padSim.invalidate();
        }
    }

    private void padRefreshViews()
    {
        if (padSub != null)
        {
            padSub.setText(padRoot == null ? "还没有设置（进一次游戏就有 portpad.json）" : "共 " + padCtls.size() + " 个按键 · 点开编辑版面与设置");
        }
        if (padPageBox != null)
        {
            padBuildModes();
        }
        padInvalidate();
    }

    private void padSave()
    {
        if (padRoot == null)
        {
            return;
        }
        if (write(new File(game, "portpad.json"), padRoot.toString()))
        {
            padDirty = false;
            toast("已保存到 portpad.json（进游戏后生效）");
        }
        else
        {
            toast("保存失败");
        }
    }

    private void leaveEditor()
    {
        if (!padDirty)
        {
            switchTab(0);
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("保存修改？")
            .setPositiveButton("保存并退出", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    padSave();
                    switchTab(0);
                }
            })
            .setNeutralButton("不保存", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    padLoad();
                    switchTab(0);
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private String padControlName(PadCtl c)
    {
        String text = c.label.trim();
        if (text.length() > 0)
        {
            return text.replace('\n', ' ');
        }
        switch (c.kind)
        {
            case 0:
                return "摇杆";
            case 1:
                return "左键";
            case 2:
                return "右键";
            case 4:
                return "拉近";
            case 5:
                return "拉远";
            default:
                return "按键 " + c.keyName;
        }
    }

    private String padLabel(PadCtl c)
    {
        String text = c.label.trim();
        if (text.length() > 0)
        {
            int nl = text.indexOf('\n');
            return nl > 0 ? text.substring(0, nl) : text;
        }
        switch (c.kind)
        {
            case 0:
                return "VIEW";
            case 1:
                return "LMB";
            case 2:
                return "RMB";
            case 4:
                return "ZOOM+";
            case 5:
                return "ZOOM-";
            default:
                return c.keyName.length() > 6 ? c.keyName.substring(0, 6) : c.keyName;
        }
    }

    private String[] padStyleNames(String key)
    {
        List<String> out = new ArrayList<String>();
        JSONArray a = padRoot == null ? null : padRoot.optJSONArray(key);
        if (a != null)
        {
            for (int i = 0; i < a.length(); i++)
            {
                JSONObject o = a.optJSONObject(i);
                if (o != null)
                {
                    out.add(o.optString("name", ""));
                }
            }
        }
        return out.toArray(new String[out.size()]);
    }

    private View buildPadEditor()
    {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(10), dp(12), dp(8));

        LinearLayout bar = row();
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bar.addView(btnBox("‹ 退出", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                leaveEditor();
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        bar.addView(tv("虚拟按键", 16, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] modes = { "版面", "设置", "模拟" };
        for (int m = 0; m < modes.length; m++)
        {
            final int mi = m;
            TextView tb = btnBox(modes[m], new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    padMode = mi;
                    applyPadMode();
                }
            });
            padModeBtns[m] = tb;
            LinearLayout.LayoutParams bm = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
            bm.leftMargin = dp(6);
            bar.addView(tb, bm);
        }
        padSaveBtn = btnPrimary("保存", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                padSave();
            }
        });
        LinearLayout.LayoutParams bs = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        bs.leftMargin = dp(6);
        bar.addView(padSaveBtn, bs);

        padPageBox = new FrameLayout(this);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        bp.topMargin = dp(6);
        root.addView(padPageBox, bp);
        padBuildModes();
        return root;
    }

    private void padBuildModes()
    {
        if (padPageBox == null)
        {
            return;
        }
        padBig = null;
        padSelName = null;
        padFloat = null;
        padFloatBody = null;
        padSim = null;
        padPageBox.removeAllViews();
        padLayoutView = buildPadLayoutMode();
        padSettingsView = buildPadSettingsMode();
        padSimView = buildPadSimMode();
        padPageBox.addView(padLayoutView);
        padPageBox.addView(padSettingsView);
        padPageBox.addView(padSimView);
        if (padOverlay != null)
        {
            padOverlay.removeAllViews();
            padFloat = buildPadFloat();
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(dp(300), dp(260));
            fp.leftMargin = dp(10);
            fp.topMargin = dp(10);
            padFloat.setVisibility(View.GONE);
            padOverlay.addView(padFloat, fp);
        }
        applyPadMode();
        padRefreshSelection();
    }

    private void applyPadMode()
    {
        if (padLayoutView != null)
        {
            padLayoutView.setVisibility(padMode == 0 ? View.VISIBLE : View.GONE);
        }
        if (padSettingsView != null)
        {
            padSettingsView.setVisibility(padMode == 1 ? View.VISIBLE : View.GONE);
        }
        if (padSimView != null)
        {
            padSimView.setVisibility(padMode == 2 ? View.VISIBLE : View.GONE);
        }
        for (int k = 0; k < padModeBtns.length; k++)
        {
            if (padModeBtns[k] != null)
            {
                styleTab(padModeBtns[k], k == padMode);
            }
        }
        if (padMode == 0)
        {
            padRefreshSelection();
        }
        else if (padFloat != null)
        {
            padFloat.setVisibility(View.GONE);
        }
    }

    private View buildPadLayoutMode()
    {
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(C_BG);
        if (padRoot == null)
        {
            box.addView(tv("还没有 portpad.json：进一次游戏，打开「选项 → 按键 → 调整…」保存一次，这里就能编辑了。", 13, C_MUTED, false));
            return box;
        }
        padBig = new PadPreview(true);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        bp.gravity = Gravity.CENTER;
        box.addView(padBig, bp);

        // 左右两边的「添加按键」列（版面就是整块预览区）
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(dp(4), dp(4), 0, dp(4));
        addPadAddBtn(left, "＋摇杆", 0);
        addPadAddBtn(left, "＋方向键", 6);
        addPadAddBtn(left, "＋左键", 1);
        addPadAddBtn(left, "＋右键", 2);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
        box.addView(left, lp);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(0, dp(4), dp(4), dp(4));
        addPadAddBtn(right, "＋按键", 3);
        addPadAddBtn(right, "＋放大", 4);
        addPadAddBtn(right, "＋缩小", 5);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
        box.addView(right, rp);
        return box;
    }

    private void addPadAddBtn(LinearLayout col, String text, final int kind)
    {
        TextView b = btnBox(text, new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                padAddCtl(kind);
            }
        });
        b.setTextSize(12);
        b.setPadding(dp(8), dp(5), dp(8), dp(5));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(5);
        col.addView(b, p);
    }

    private static String padKindId(int kind)
    {
        if (kind == 0) return "stick";
        if (kind == 1) return "lmb";
        if (kind == 2) return "rmb";
        if (kind == 6) return "dpad";
        if (kind == 4) return "zoomIn";
        if (kind == 5) return "zoomOut";
        return "key";
    }

    private static String padKindName(int kind)
    {
        if (kind == 0) return "摇杆";
        if (kind == 1) return "左键";
        if (kind == 2) return "右键";
        if (kind == 6) return "方向键";
        if (kind == 4) return "放大";
        if (kind == 5) return "缩小";
        return "按键";
    }

    // 在 portpad.json 的 controls 里新增一个按键（位置按种类给个不重叠的默认位，可再拖）
    private void padAddCtl(int kind)
    {
        if (padRoot == null)
        {
            toast("还没有 portpad.json：先进一次游戏保存一次");
            return;
        }
        try
        {
            JSONArray arr = padRoot.optJSONArray("controls");
            if (arr == null)
            {
                arr = new JSONArray();
                padRoot.put("controls", arr);
            }
            String base = padKindId(kind);
            String id = base;
            int n = 2;
            while (true)
            {
                boolean used = false;
                for (int i = 0; i < arr.length(); i++)
                {
                    JSONObject x = arr.optJSONObject(i);
                    if (x != null && id.equals(x.optString("id", "")))
                    {
                        used = true;
                        break;
                    }
                }
                if (!used)
                {
                    break;
                }
                id = base + n;
                n++;
            }
            int same = 0;
            for (int i = 0; i < arr.length(); i++)
            {
                JSONObject x = arr.optJSONObject(i);
                if (x != null && x.optInt("kind", 3) == kind)
                {
                    same++;
                }
            }
            float nx, ny;
            if (kind == 0)
            {
                nx = 0.065f; ny = 0.74f;
            }
            else if (kind == 1)
            {
                nx = 0.964f; ny = 0.58f;
            }
            else if (kind == 2)
            {
                nx = 0.964f; ny = 0.40f;
            }
            else if (kind == 6)
            {
                nx = 0.30f; ny = 0.74f;
            }
            else if (kind == 4)
            {
                nx = 0.90f; ny = 0.24f;
            }
            else if (kind == 5)
            {
                nx = 0.90f; ny = 0.14f;
            }
            else
            {
                nx = 0.88f; ny = 0.30f + same * 0.075f;
                if (ny > 0.88f)
                {
                    ny = 0.88f - (same % 4) * 0.075f;
                }
            }
            if (kind != 3 && same > 0)
            {
                ny = Math.min(0.9f, ny + same * 0.08f);
            }
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("kind", kind);
            o.put("label", "");
            o.put("keyName", kind == 3 ? "Escape" : "");
            o.put("nx", nx);
            o.put("ny", ny);
            o.put("scale", 1);
            o.put("wScale", 1);
            o.put("hScale", 1);
            o.put("style", 0);
            o.put("sides", 4);
            o.put("tint", 0);
            o.put("rot", 0);
            o.put("alpha", 1);
            o.put("tap", true);
            // 「恢复默认」要用的 def*
            o.put("defLabel", "");
            o.put("defTap", true);
            o.put("defStyle", 0);
            o.put("defTint", 0);
            o.put("defSides", 4);
            o.put("defW", 1);
            o.put("defH", 1);
            o.put("defRot", 0);
            o.put("defNX", nx);
            o.put("defNY", ny);
            o.put("defScale", 1);
            o.put("defKeyName", "Escape");
            arr.put(o);
            padParseCtls();
            padSel = padCtls.size() - 1;
            padDirty = true;
            padInvalidate();
            padRefreshSelection();
            toast("已添加 " + padKindName(kind) + "（#" + id + "），拖到合适位置后点保存");
        }
        catch (Exception e)
        {
            toast("添加失败：" + e.getMessage());
        }
    }

    private FrameLayout buildPadFloat()
    {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(frame(C_CARD, C_GOLD, 6, false));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(8), dp(6), dp(8), dp(6));
        TextView head = tv("按键设置 · 按住拖动", 12, C_GOLD, true);
        padFloatTitle = head;
        head.setPadding(dp(4), dp(6), dp(4), dp(6));
        head.setMinHeight(dp(26));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(frame(C_CARD2, C_LINE2, 4, false));
        head.setOnTouchListener(new View.OnTouchListener()
        {
            float dx, dy;

            @Override
            public boolean onTouch(View v, MotionEvent e)
            {
                if (padFloat == null)
                {
                    return false;
                }
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)padFloat.getLayoutParams();
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN)
                {
                    dx = e.getRawX() - lp.leftMargin;
                    dy = e.getRawY() - lp.topMargin;
                    return true;
                }
                if (action == MotionEvent.ACTION_MOVE)
                {
                    lp.leftMargin = (int)(e.getRawX() - dx);
                    lp.topMargin = (int)(e.getRawY() - dy);
                    padFloat.setLayoutParams(lp);
                    return true;
                }
                return true;
            }
        });
        inner.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView sv = new ScrollView(this);
        padFloatBody = new LinearLayout(this);
        padFloatBody.setOrientation(LinearLayout.VERTICAL);
        sv.addView(padFloatBody, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        inner.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        f.addView(inner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 四个角：拖动改悬浮窗大小
        String[] glyph = { "◤", "◥", "◣", "◢" };
        int[] grav = { Gravity.TOP | Gravity.LEFT, Gravity.TOP | Gravity.RIGHT, Gravity.BOTTOM | Gravity.LEFT, Gravity.BOTTOM | Gravity.RIGHT };
        for (int k = 0; k < 4; k++)
        {
            final int corner = k;
            TextView g = tv(glyph[k], 14, C_GOLD, true);
            g.setPadding(dp(3), dp(1), dp(3), dp(1));
            g.setOnTouchListener(new View.OnTouchListener()
            {
                float sx, sy;
                int sw, sh, sl, st;

                @Override
                public boolean onTouch(View v, MotionEvent e)
                {
                    if (padFloat == null)
                    {
                        return false;
                    }
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)padFloat.getLayoutParams();
                    int a = e.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN)
                    {
                        sx = e.getRawX();
                        sy = e.getRawY();
                        sw = lp.width;
                        sh = lp.height;
                        sl = lp.leftMargin;
                        st = lp.topMargin;
                        return true;
                    }
                    if (a == MotionEvent.ACTION_MOVE)
                    {
                        int dx = Math.round(e.getRawX() - sx);
                        int dy = Math.round(e.getRawY() - sy);
                        boolean left = corner == 0 || corner == 2;
                        boolean top = corner == 0 || corner == 1;
                        int minW = dp(170);
                        int minH = dp(150);
                        int nw = left ? sw - dx : sw + dx;
                        int nh = top ? sh - dy : sh + dy;
                        int nl = sl;
                        int nt = st;
                        if (left)
                        {
                            if (nw >= minW)
                            {
                                nl = sl + dx;
                            }
                            else
                            {
                                nl = sl + (sw - minW);
                                nw = minW;
                            }
                        }
                        if (top)
                        {
                            if (nh >= minH)
                            {
                                nt = st + dy;
                            }
                            else
                            {
                                nt = st + (sh - minH);
                                nh = minH;
                            }
                        }
                        lp.width = Math.max(minW, nw);
                        lp.height = Math.max(minH, nh);
                        lp.leftMargin = nl;
                        lp.topMargin = nt;
                        padFloat.setLayoutParams(lp);
                        return true;
                    }
                    return true;
                }
            });
            FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gp.gravity = grav[k];
            f.addView(g, gp);
        }
        return f;
    }

    private void padPlaceFloat()
    {
        if (padFloat == null || padBig == null)
        {
            return;
        }
        int W = padBig.getWidth();
        int H = padBig.getHeight();
        if (W <= 0 || H <= 0 || padSel < 0 || padSel >= padCtls.size())
        {
            return;
        }
        PadCtl c = padCtls.get(padSel);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)padFloat.getLayoutParams();
        int pw = lp.width > 0 ? lp.width : dp(300);
        int ph = lp.height > 0 ? lp.height : dp(260);
        int[] pb = new int[2];
        int[] po = new int[2];
        padBig.getLocationInWindow(pb);
        if (padFloat.getParent() instanceof View)
        {
            ((View)padFloat.getParent()).getLocationInWindow(po);
        }
        int bx = pb[0] - po[0];
        int by = pb[1] - po[1];
        int px = c.nx < 0.5f ? bx + W - pw - dp(6) : bx + dp(6);
        int py = by + Math.round(c.ny * H - ph / 2f);
        py = Math.max(by + dp(4), Math.min(by + H - ph - dp(4), py));
        lp.leftMargin = px;
        lp.topMargin = py;
        padFloat.setLayoutParams(lp);
    }

    private final String[] padTintKeys = { "0", "1", "2", "3", "4", "5", "6", "7" };
    private final String[] padTintNames = { "蓝", "绿", "灰", "橙", "红", "紫", "白", "黑" };

    private PadCtl padCtl()
    {
        if (padSel < 0 || padSel >= padCtls.size())
        {
            return null;
        }
        return padCtls.get(padSel);
    }

    private void padFloatRebuild()
    {
        if (padFloatBody == null)
        {
            return;
        }
        padFloatBody.removeAllViews();
        PadCtl c = padCtl();
        if (c == null)
        {
            return;
        }
        padSettingUp = true;
        padFloatTitle.setText("按键：" + padControlName(c) + " · 按住拖动");
        padCtlText(padFloatBody, "名称", c, "label");
        padCtlSeek(padFloatBody, "大小", c, "scale", 0.5f, 2.4f);
        padCtlSeek(padFloatBody, "位置 X", c, "nx", 0f, 1f);
        padCtlSeek(padFloatBody, "位置 Y", c, "ny", 0f, 1f);
        if (c.kind != 0 && c.kind != 6)
        {
            padCtlSeek(padFloatBody, "宽", c, "wScale", 0.5f, 2f);
            padCtlSeek(padFloatBody, "高", c, "hScale", 0.5f, 2f);
        }
        padCtlCycle(padFloatBody, "外观", c, "style", new String[] { "0", "1", "2", "3" },
            new String[] { "方形", "圆形", "圆角", "多边形" }, true);
        if (c.style == 3)
        {
            padCtlIntSeek(padFloatBody, "边数", c, "sides", 3, 8);
            padCtlIntSeek(padFloatBody, "旋转", c, "rot", 0, 360);
        }
        padCtlCycle(padFloatBody, "颜色", c, "tint", padTintKeys, padTintNames, true);
        padCtlCheck(padFloatBody, "自定义颜色", c, "customColor", false);
        if (c.customColor)
        {
            padCtlIntSeek(padFloatBody, "红", c, "cr", 0, 255);
            padCtlIntSeek(padFloatBody, "绿", c, "cg", 0, 255);
            padCtlIntSeek(padFloatBody, "蓝", c, "cb", 0, 255);
            padCtlIntSeek(padFloatBody, "颜色透明度", c, "ca", 0, 255);
        }
        padCtlSeek(padFloatBody, "整体透明度", c, "alpha", 0f, 1f);
        padCtlCheck(padFloatBody, "默认圆框", c, "borderOn", false);
        if (c.borderOn)
        {
            padCtlSeek(padFloatBody, "框粗细", c, "borderW", 1f, 10f);
            padCtlIntSeek(padFloatBody, "框红", c, "borderR", 0, 255);
            padCtlIntSeek(padFloatBody, "框绿", c, "borderG", 0, 255);
            padCtlIntSeek(padFloatBody, "框蓝", c, "borderB", 0, 255);
            padCtlIntSeek(padFloatBody, "框透明度", c, "borderA", 0, 255);
        }
        padCtlCycle(padFloatBody, "自定义边框", c, "borderMode", new String[] { "0", "1", "2" },
            new String[] { "跟随全局", "不使用", "选型号" }, true);
        if (c.borderMode == 2)
        {
            String[] names = padStyleNames("borderStyles");
            if (names.length > 0)
            {
                padCtlCycle(padFloatBody, "边框型号", c, "borderStyle", names, names, false);
            }
        }
        if (c.kind == 0 || c.kind == 6)
        {
            padCtlCycle(padFloatBody, "摇杆头颜色", c, "knobTint", padTintKeys, padTintNames, true);
            padCtlCheck(padFloatBody, "摇杆头自定义", c, "knobCustom", false);
            if (c.knobCustom)
            {
                padCtlIntSeek(padFloatBody, "头红", c, "kcr", 0, 255);
                padCtlIntSeek(padFloatBody, "头绿", c, "kcg", 0, 255);
                padCtlIntSeek(padFloatBody, "头蓝", c, "kcb", 0, 255);
                padCtlIntSeek(padFloatBody, "头透明度", c, "kca", 0, 255);
            }
        }
        if (c.kind == 3)
        {
            final PadCtl cc = c;
            LinearLayout kr = row();
            kr.setPadding(0, dp(3), 0, dp(3));
            kr.addView(tv("按键", 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView kb = tv(c.keyName.length() == 0 ? "（未选）" : c.keyName, 13, C_TEXT, false);
            kb.setPadding(dp(8), dp(6), dp(8), dp(6));
            kb.setBackground(option(false));
            kb.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    padPickKey(cc);
                }
            });
            kr.addView(kb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            padFloatBody.addView(kr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            padCtlCheck(padFloatBody, "点按（不按住）", c, "tap", true);
        }
        LinearLayout acts = row();
        acts.setPadding(0, dp(8), 0, 0);
        acts.addView(btnBox("恢复默认", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                padCtlDefaults(padCtl());
            }
        }), new LinearLayout.LayoutParams(0, dp(38), 1f));
        acts.addView(btnBox("移除按键", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                padRemoveCtl(padCtl());
            }
        }), new LinearLayout.LayoutParams(0, dp(38), 1f));
        padFloatBody.addView(acts, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        padSettingUp = false;
    }

    private void padCtlText(LinearLayout parent, String label, final PadCtl c, final String key)
    {
        LinearLayout r = row();
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(tv(label, 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        final EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(13);
        e.setTextColor(C_TEXT);
        e.setBackground(frame(C_CARD2, C_LINE, 4, false));
        e.setPadding(dp(8), dp(4), dp(8), dp(4));
        e.setText(c.obj.optString(key, ""));
        e.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int cc)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int cc)
            {
                if (padSettingUp)
                {
                    return;
                }
                try
                {
                    c.obj.put(key, s.toString());
                }
                catch (Exception ignored)
                {
                }
                padCtlSync(c);
                padDirty = true;
                padInvalidate();
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        r.addView(e, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void padCtlSeek(LinearLayout parent, String label, final PadCtl c, final String key, final float min, final float max)
    {
        LinearLayout r = row();
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(tv(label, 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        final SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        float v = (float)c.obj.optDouble(key, min);
        v = Math.max(min, Math.min(max, v));
        bar.setProgress(Math.round((v - min) / (max - min) * 1000f));
        final TextView val = tv(padFmt(v), 11, C_MUTED, false);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser)
            {
                float nv = Math.round((min + (max - min) * progress / 1000f) * 1000f) / 1000f;
                val.setText(padFmt(nv));
                if (!fromUser || padSettingUp)
                {
                    return;
                }
                try
                {
                    c.obj.put(key, nv);
                }
                catch (Exception ignored)
                {
                }
                padCtlSync(c);
                padDirty = true;
                padInvalidate();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s)
            {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s)
            {
            }
        });
        r.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(val, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void padCtlIntSeek(LinearLayout parent, String label, final PadCtl c, final String key, final int min, final int max)
    {
        LinearLayout r = row();
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(tv(label, 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        final SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        int iv = Math.max(min, Math.min(max, c.obj.optInt(key, min)));
        bar.setProgress(Math.round((iv - min) / (float)(max - min) * 1000f));
        final TextView val = tv(String.valueOf(iv), 11, C_MUTED, false);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser)
            {
                int nv = min + Math.round((max - min) * progress / 1000f);
                val.setText(String.valueOf(nv));
                if (!fromUser || padSettingUp)
                {
                    return;
                }
                try
                {
                    c.obj.put(key, nv);
                }
                catch (Exception ignored)
                {
                }
                padCtlSync(c);
                padDirty = true;
                padInvalidate();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s)
            {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s)
            {
            }
        });
        r.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(val, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void padCtlCheck(LinearLayout parent, String label, final PadCtl c, final String key, boolean def)
    {
        final CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(C_TEXT);
        cb.setTextSize(12);
        cb.setChecked(c.obj.optBoolean(key, def));
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                if (padSettingUp || c.obj == null)
                {
                    return;
                }
                try
                {
                    c.obj.put(key, on);
                }
                catch (Exception ignored)
                {
                }
                padCtlSync(c);
                padDirty = true;
                padInvalidate();
                padFloatRebuild();
            }
        });
        parent.addView(cb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void padCtlCycle(LinearLayout parent, String label, final PadCtl c, final String key, final String[] keys, final String[] labels, final boolean asInt)
    {
        String cur = asInt ? String.valueOf(c.obj.optInt(key, 0)) : c.obj.optString(key, "");
        int idx = 0;
        for (int i = 0; i < keys.length; i++)
        {
            if (keys[i].equals(cur))
            {
                idx = i;
                break;
            }
        }
        final TextView b = tv(label + "：" + labels[idx], 12, C_TEXT, false);
        b.setPadding(dp(8), dp(7), dp(8), dp(7));
        b.setBackground(option(false));
        b.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                String now = asInt ? String.valueOf(c.obj.optInt(key, 0)) : c.obj.optString(key, "");
                int at = 0;
                for (int i = 0; i < keys.length; i++)
                {
                    if (keys[i].equals(now))
                    {
                        at = i;
                        break;
                    }
                }
                at = (at + 1) % keys.length;
                try
                {
                    if (asInt)
                    {
                        c.obj.put(key, Integer.parseInt(keys[at]));
                    }
                    else
                    {
                        c.obj.put(key, keys[at]);
                    }
                }
                catch (Exception ignored)
                {
                }
                padCtlSync(c);
                padDirty = true;
                padInvalidate();
                padFloatRebuild();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(3);
        parent.addView(b, lp);
    }

    private String padKeyLabel(String name)
    {
        if (name.equals("Escape")) return "Esc";
        if (name.equals("LeftShift")) return "Shift";
        if (name.equals("RightShift")) return "RShift";
        if (name.equals("LeftControl")) return "Ctrl";
        if (name.equals("LeftAlt")) return "Alt";
        if (name.equals("Space")) return "空格";
        if (name.equals("Return")) return "回车";
        if (name.equals("Backspace")) return "退格";
        if (name.equals("Delete")) return "Del";
        if (name.equals("PageUp")) return "PgUp";
        if (name.equals("PageDown")) return "PgDn";
        if (name.equals("UpArrow")) return "↑";
        if (name.equals("DownArrow")) return "↓";
        if (name.equals("LeftArrow")) return "←";
        if (name.equals("RightArrow")) return "→";
        if (name.startsWith("Alpha")) return name.substring(5);
        return name;
    }

    // A 26-key keyboard laid out like a real one, plus the keys a RimWorld hotkey needs.
    private void padPickKey(final PadCtl c)
    {
        final String[][] rows = {
            { "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P" },
            { "A", "S", "D", "F", "G", "H", "J", "K", "L" },
            { "Z", "X", "C", "V", "B", "N", "M" },
            { "Alpha1", "Alpha2", "Alpha3", "Alpha4", "Alpha5", "Alpha6", "Alpha7", "Alpha8", "Alpha9", "Alpha0" },
            { "Escape", "Tab", "Space", "Return", "Backspace", "LeftShift", "LeftControl", "LeftAlt" },
            { "UpArrow", "DownArrow", "LeftArrow", "RightArrow", "Delete", "Home", "End", "PageUp", "PageDown" },
            { "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12" }
        };
        ScrollView sv = new ScrollView(this);
        LinearLayout kb = new LinearLayout(this);
        kb.setOrientation(LinearLayout.VERTICAL);
        kb.setPadding(dp(12), dp(10), dp(12), dp(6));
        final AlertDialog[] holder = new AlertDialog[1];
        for (int r = 0; r < rows.length; r++)
        {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < rows[r].length; k++)
            {
                final String keyName = rows[r][k];
                TextView key = tv(padKeyLabel(keyName), 13, C_TEXT, false);
                key.setGravity(Gravity.CENTER);
                key.setPadding(dp(4), dp(8), dp(4), dp(8));
                key.setBackground(press(C_OPT_FILL, C_OPT_LINE, 4));
                key.setOnClickListener(new View.OnClickListener()
                {
                    @Override
                    public void onClick(View v)
                    {
                        try
                        {
                            c.obj.put("keyName", keyName);
                        }
                        catch (Exception ignored)
                        {
                        }
                        padCtlSync(c);
                        padDirty = true;
                        padInvalidate();
                        padFloatRebuild();
                        if (holder[0] != null)
                        {
                            holder[0].dismiss();
                        }
                    }
                });
                LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                kp.setMargins(dp(2), dp(2), dp(2), dp(2));
                line.addView(key, kp);
            }
            kb.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sv.addView(kb, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dlg = new AlertDialog.Builder(this)
            .setTitle("选择按键（点一个就用它）")
            .setView(sv)
            .setNegativeButton("关闭", null)
            .show();
        holder[0] = dlg;
    }

    private void padCtlDefaults(PadCtl c)
    {
        if (c == null || c.obj == null)
        {
            return;
        }
        String[][] pairs = { { "label", "defLabel" }, { "tap", "defTap" }, { "style", "defStyle" }, { "tint", "defTint" },
            { "sides", "defSides" }, { "wScale", "defW" }, { "hScale", "defH" }, { "customColor", "defCustomColor" },
            { "cr", "defCr" }, { "cg", "defCg" }, { "cb", "defCb" }, { "ca", "defCa" }, { "knobTint", "defKnobTint" },
            { "knobCustom", "defKnobCustom" }, { "kcr", "defKcr" }, { "kcg", "defKcg" }, { "kcb", "defKcb" }, { "kca", "defKca" },
            { "borderOn", "defBorderOn" }, { "borderW", "defBorderW" }, { "borderR", "defBorderR" }, { "borderG", "defBorderG" },
            { "borderB", "defBorderB" }, { "borderA", "defBorderA" }, { "rot", "defRot" }, { "nx", "defNX" }, { "ny", "defNY" },
            { "scale", "defScale" }, { "keyName", "defKeyName" } };
        try
        {
            for (String[] pair : pairs)
            {
                if (c.obj.has(pair[1]))
                {
                    c.obj.put(pair[0], c.obj.get(pair[1]));
                }
            }
        }
        catch (Exception ignored)
        {
        }
        padCtlSync(c);
        padDirty = true;
        padInvalidate();
        padFloatRebuild();
    }

    private void padRemoveCtl(final PadCtl c)
    {
        if (c == null || padRoot == null)
        {
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("移除 " + padControlName(c) + "？")
            .setMessage("会从 portpad.json 的按键列表里删掉它（保存后生效）。")
            .setPositiveButton("移除", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int w)
                {
                    try
                    {
                        JSONArray arr = padRoot.optJSONArray("controls");
                        if (arr != null && c.index >= 0 && c.index < arr.length())
                        {
                            arr.remove(c.index);
                        }
                    }
                    catch (Exception ignored)
                    {
                    }
                    padParseCtls();
                    padSel = -1;
                    padDirty = true;
                    padInvalidate();
                    padRefreshSelection();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private View buildPadSimMode()
    {
        FrameLayout box = new FrameLayout(this);
        if (padRoot == null)
        {
            box.addView(tv("还没有 portpad.json。", 13, C_MUTED, false));
            return box;
        }
        padSim = new PadPreview(false);
        padSim.sim = true;
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        sp.gravity = Gravity.CENTER;
        box.addView(padSim, sp);

        // 左上：贴纸开关 / 选贴纸 / 十字居中
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setBackground(frame(C_CARD, C_GOLD, 6, false));
        left.setPadding(dp(8), dp(6), dp(8), dp(6));
        FrameLayout.LayoutParams lpLeft = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLeft.gravity = Gravity.TOP | Gravity.LEFT;
        lpLeft.leftMargin = dp(8);
        lpLeft.topMargin = dp(8);
        box.addView(left, lpLeft);
        final CheckBox cb = new CheckBox(this);
        cb.setText("使用自定义鼠标贴纸");
        cb.setTextColor(C_TEXT);
        cb.setTextSize(12);
        cb.setChecked(padRoot.optBoolean("useCursor", false));
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                if (padSettingUp || padRoot == null)
                {
                    return;
                }
                try
                {
                    padRoot.put("useCursor", on);
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                padSyncCache();
                padInvalidate();
            }
        });
        left.addView(cb);
        final CheckBox cbMouse = new CheckBox(this);
        cbMouse.setText("蓝牙/物理鼠标也用这个贴纸");
        cbMouse.setTextColor(C_TEXT);
        cbMouse.setTextSize(12);
        cbMouse.setChecked(padRoot.optBoolean("cursorOnMouse", false));
        cbMouse.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                if (padSettingUp || padRoot == null)
                {
                    return;
                }
                try
                {
                    padRoot.put("cursorOnMouse", on);
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                padSyncCache();
                padInvalidate();
            }
        });
        left.addView(cbMouse);
        final ImageView pickThumb = new ImageView(this);
        pickThumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pickThumb.setBackground(option(false));
        setStyleThumb(pickThumb, "cursorStyles", padRoot.optString("cursorStyle", ""));
        final TextView pick = tv("贴纸：" + padCursorName(), 12, C_TEXT, false);
        pick.setPadding(dp(8), dp(4), dp(8), dp(4));
        pick.setBackground(option(false));
        pick.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View x)
            {
                final String[] names = padStyleNames("cursorStyles");
                if (names.length == 0)
                {
                    toast("还没有导入鼠标贴纸（工具 → 鼠标贴纸…）");
                    return;
                }
                new AlertDialog.Builder(LauncherActivity.this).setTitle("贴纸").setItems(names, new DialogInterface.OnClickListener()
                {
                    @Override
                    public void onClick(DialogInterface d, int w)
                    {
                        try
                        {
                            padRoot.put("cursorStyle", names[w]);
                        }
                        catch (Exception ignored)
                        {
                        }
                        padDirty = true;
                        padSyncCache();
                        pick.setText("贴纸：" + names[w]);
                        setStyleThumb(pickThumb, "cursorStyles", names[w]);
                        padInvalidate();
                    }
                }).show();
            }
        });
        LinearLayout pickRow = row();
        LinearLayout.LayoutParams pkp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkp.topMargin = dp(4);
        pickRow.addView(pick, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams ptp = new LinearLayout.LayoutParams(dp(34), dp(34));
        ptp.leftMargin = dp(6);
        pickRow.addView(pickThumb, ptp);
        left.addView(pickRow, pkp);
        TextView apply = btnBox("十字居中", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (padSim != null)
                {
                    padSim.invalidate();
                }
                toast("十字（实际点击点）在屏幕中心：拖动贴纸对齐它");
            }
        });
        LinearLayout.LayoutParams a2p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        a2p.topMargin = dp(4);
        left.addView(apply, a2p);

        // 右上：贴纸大小 [-] [数字] [+]
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setBackground(frame(C_CARD, C_GOLD, 6, false));
        right.setPadding(dp(8), dp(6), dp(8), dp(6));
        FrameLayout.LayoutParams lpRight = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRight.gravity = Gravity.TOP | Gravity.RIGHT;
        lpRight.rightMargin = dp(8);
        lpRight.topMargin = dp(8);
        box.addView(right, lpRight);
        right.addView(tv("贴纸大小", 12, C_TEXT, false));
        LinearLayout r2 = row();
        r2.setPadding(0, dp(4), 0, 0);
        TextView minus = btnBox("－", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                simStepSize(-2f);
            }
        });
        r2.addView(minus, new LinearLayout.LayoutParams(dp(40), dp(32)));
        simSizeNum = new EditText(this);
        simSizeNum.setSingleLine(true);
        simSizeNum.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        simSizeNum.setTextSize(13);
        simSizeNum.setTextColor(C_TEXT);
        simSizeNum.setGravity(Gravity.CENTER);
        simSizeNum.setPadding(dp(4), dp(4), dp(4), dp(4));
        simSizeNum.setBackground(frame(C_CARD2, C_LINE, 4, false));
        simSizeNum.setText(padFmt((float)padRoot.optDouble("cursorSize", 48)));
        simSizeNum.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int cc)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int cc)
            {
                if (padSettingUp || padRoot == null)
                {
                    return;
                }
                try
                {
                    float v = Float.parseFloat(s.toString().trim());
                    v = Math.max(8f, Math.min(300f, v));
                    padRoot.put("cursorSize", round3(v));
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                padInvalidate();
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(64), dp(32));
        np.leftMargin = dp(4);
        np.rightMargin = dp(4);
        r2.addView(simSizeNum, np);
        TextView plus = btnBox("＋", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                simStepSize(2f);
            }
        });
        r2.addView(plus, new LinearLayout.LayoutParams(dp(40), dp(32)));
        right.addView(r2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 下方：X / Y 偏移滑条
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackground(frame(C_CARD, C_GOLD, 6, false));
        bottom.setPadding(dp(10), dp(4), dp(10), dp(4));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.BOTTOM;
        bp.leftMargin = dp(8);
        bp.rightMargin = dp(8);
        bp.bottomMargin = dp(6);
        box.addView(bottom, bp);

        LinearLayout r3 = row();
        r3.setPadding(0, dp(2), 0, 0);
        r3.addView(tv("X 偏移", 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView mx = btnBox("－", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                simStepOffset("cursorX", -1f);
            }
        });
        r3.addView(mx, new LinearLayout.LayoutParams(dp(34), dp(30)));
        simNumX = padNumField("cursorX", -200f, 200f);
        LinearLayout.LayoutParams nxp = new LinearLayout.LayoutParams(dp(56), dp(30));
        nxp.leftMargin = dp(3);
        nxp.rightMargin = dp(3);
        r3.addView(simNumX, nxp);
        TextView px = btnBox("＋", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                simStepOffset("cursorX", 1f);
            }
        });
        r3.addView(px, new LinearLayout.LayoutParams(dp(34), dp(30)));
        LinearLayout.LayoutParams xsp = new LinearLayout.LayoutParams(dp(6), 1);
        r3.addView(new View(this), xsp);
        simBarX = new SeekBar(this);
        simBarX.setMax(1000);
        simBarX.setProgress(Math.round(((float)padRoot.optDouble("cursorX", 0) + 200f) / 400f * 1000f));
        simValX = tv(padFmt((float)padRoot.optDouble("cursorX", 0)), 12, C_MUTED, false);
        simBarX.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser)
            {
                if (!fromUser || padSettingUp)
                {
                    return;
                }
                simSetOffset("cursorX", -200f + 400f * progress / 1000f, false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s)
            {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s)
            {
            }
        });
        r3.addView(simBarX, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r3.addView(simValX, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        bottom.addView(r3, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout r4 = row();
        r4.setPadding(0, dp(2), 0, 0);
        r4.addView(tv("Y 偏移", 12, C_TEXT, false), new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView my = btnBox("－", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                simStepOffset("cursorY", -1f);
            }
        });
        r4.addView(my, new LinearLayout.LayoutParams(dp(34), dp(30)));
        simNumY = padNumField("cursorY", -200f, 200f);
        LinearLayout.LayoutParams nyp = new LinearLayout.LayoutParams(dp(56), dp(30));
        nyp.leftMargin = dp(3);
        nyp.rightMargin = dp(3);
        r4.addView(simNumY, nyp);
        TextView py = btnBox("＋", new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                simStepOffset("cursorY", 1f);
            }
        });
        r4.addView(py, new LinearLayout.LayoutParams(dp(34), dp(30)));
        r4.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        simBarY = new SeekBar(this);
        simBarY.setMax(1000);
        simBarY.setProgress(Math.round(((float)padRoot.optDouble("cursorY", 0) + 200f) / 400f * 1000f));
        simValY = tv(padFmt((float)padRoot.optDouble("cursorY", 0)), 12, C_MUTED, false);
        simBarY.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser)
            {
                if (!fromUser || padSettingUp)
                {
                    return;
                }
                simSetOffset("cursorY", -200f + 400f * progress / 1000f, false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s)
            {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s)
            {
            }
        });
        r4.addView(simBarY, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r4.addView(simValY, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        bottom.addView(r4, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private void simStepSize(float delta)
    {
        if (padRoot == null)
        {
            return;
        }
        float v = (float)padRoot.optDouble("cursorSize", 48) + delta;
        v = Math.max(8f, Math.min(300f, v));
        try
        {
            padRoot.put("cursorSize", round3(v));
        }
        catch (Exception ignored)
        {
        }
        padDirty = true;
        if (simSizeNum != null)
        {
            padSettingUp = true;
            simSizeNum.setText(padFmt(v));
            padSettingUp = false;
        }
        padInvalidate();
    }

    private void simStepOffset(String key, float delta)
    {
        if (padRoot == null)
        {
            return;
        }
        float v = (float)padRoot.optDouble(key, 0) + delta;
        v = Math.max(-200f, Math.min(200f, v));
        simSetOffset(key, v, false);
    }

    private EditText padNumField(final String key, final float min, final float max)
    {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTextSize(12);
        e.setTextColor(C_TEXT);
        e.setGravity(Gravity.CENTER);
        e.setPadding(dp(4), dp(4), dp(4), dp(4));
        e.setBackground(frame(C_CARD2, C_LINE, 4, false));
        e.setText(padFmt((float)padRoot.optDouble(key, 0)));
        e.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int cc)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int cc)
            {
                if (padSettingUp || padRoot == null)
                {
                    return;
                }
                try
                {
                    float v = Float.parseFloat(s.toString().trim());
                    v = Math.max(min, Math.min(max, v));
                    simSetOffset(key, v, true);
                }
                catch (Exception ignored)
                {
                }
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });
        return e;
    }

    private void simSetOffset(String key, float value, boolean fromNum)
    {
        if (padRoot == null)
        {
            return;
        }
        value = Math.round(value * 10f) / 10f;
        try
        {
            padRoot.put(key, round3(value));
        }
        catch (Exception ignored)
        {
        }
        padDirty = true;
        padSettingUp = true;
        if ("cursorX".equals(key))
        {
            if (simBarX != null)
            {
                simBarX.setProgress(Math.round((value + 200f) / 400f * 1000f));
            }
            if (simValX != null)
            {
                simValX.setText(padFmt(value));
            }
            if (!fromNum && simNumX != null && !simNumX.isFocused())
            {
                simNumX.setText(padFmt(value));
            }
        }
        else
        {
            if (simBarY != null)
            {
                simBarY.setProgress(Math.round((value + 200f) / 400f * 1000f));
            }
            if (simValY != null)
            {
                simValY.setText(padFmt(value));
            }
            if (!fromNum && simNumY != null && !simNumY.isFocused())
            {
                simNumY.setText(padFmt(value));
            }
        }
        padSettingUp = false;
        padInvalidate();
    }

    private String padCursorName()
    {
        if (padRoot == null)
        {
            return "";
        }
        return padRoot.optString("cursorStyle", "");
    }

    private void padRefreshSelection()
    {
        if (padFloat == null)
        {
            return;
        }
        if (padSel >= 0 && padSel < padCtls.size())
        {
            boolean was = padFloat.getVisibility() == View.VISIBLE;
            padFloatRebuild();
            padFloat.setVisibility(View.VISIBLE);
            if (!was)
            {
                padFloat.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        padPlaceFloat();
                    }
                });
            }
        }
        else
        {
            padFloat.setVisibility(View.GONE);
        }
    }

    private void padApplyBar(int idx, float nv)
    {
        if (padRoot == null)
        {
            return;
        }
        try
        {
            if (padSel == -2)
            {
                if (idx == 0)
                {
                    padChipW = nv;
                    padRoot.put("chipW", round3(nv));
                }
                else if (idx == 1)
                {
                    padChipH = nv;
                    padRoot.put("chipH", round3(nv));
                }
                else
                {
                    padChipScale = nv;
                    padRoot.put("chipScale", round3(nv));
                }
            }
            else if (padSel >= 0 && padSel < padCtls.size())
            {
                PadCtl c = padCtls.get(padSel);
                if (idx == 0)
                {
                    c.scale = nv;
                    c.obj.put("scale", round3(nv));
                }
                else if (idx == 1)
                {
                    c.nx = nv;
                    c.obj.put("nx", round3(nv));
                }
                else
                {
                    c.ny = nv;
                    c.obj.put("ny", round3(nv));
                }
            }
        }
        catch (Exception ignored)
        {
        }
        padDirty = true;
        padInvalidate();
    }

    private View buildPadSettingsMode()
    {
        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(4), dp(4), dp(4), dp(16));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (padRoot == null)
        {
            body.addView(tv("还没有 portpad.json。", 13, C_MUTED, false));
            return sv;
        }
        body.addView(tv("操作", 13, C_GOLD, true));
        padSeekRow(body, "鼠标灵敏度", "sensitivity", 0.3f, 3f);
        padSeekRow(body, "平移速度", "panFactor", 0.2f, 4f);
        padSeekRow(body, "Shift 加速", "shiftBoost", 1f, 4f);
        padSeekRow(body, "缩放速度", "zoomSpeed", 0.2f, 3f);
        padCycleRow(body, "摇杆移动方式", "panMode", new String[] { "0", "1", "2", "3" },
            new String[] { "全部格数移动", "格数（Shift 比例）", "比例（Shift 格数）", "全部比例移动" }, true);
        padCheckRow(body, "世界地图按比例移动", "worldProportional", true);

        body.addView(tv("外观", 13, C_GOLD, true));
        padCheckRow(body, "固定物理尺寸（不随界面缩放）", "fixedSize", true);
        padSeekRow(body, "状态条大小", "chipScale", 0.6f, 2.2f);
        padSeekRow(body, "状态条宽", "chipW", 0.3f, 3f);
        padSeekRow(body, "状态条高", "chipH", 0.3f, 3f);
        padSeekRow(body, "状态条透明度", "chipAlpha", 0f, 1f);
        padCheckRow(body, "使用自定义边框", "useCustomBorder", false);
        String[] borders = padStyleNames("borderStyles");
        if (borders.length > 0)
        {
            String[] bk = new String[borders.length + 1];
            String[] bl2 = new String[borders.length + 1];
            bk[0] = "";
            bl2[0] = "不使用";
            for (int i = 0; i < borders.length; i++)
            {
                bk[i + 1] = borders[i];
                bl2[i + 1] = borders[i];
            }
            padCycleThumb(body, "边框型号", "borderStyle", bk, bl2, false, "borderStyles");
            padCycleThumb(body, "状态条边框", "chipBorderStyle", bk, bl2, false, "borderStyles");
        }
        else
        {
            body.addView(tv("（还没有导入自定义边框）", 11, C_MUTED, false));
        }
        body.addView(tv("鼠标贴纸", 13, C_GOLD, true));
        padCheckRow(body, "使用自定义鼠标贴纸", "useCursor", false);
        String[] cursors = padStyleNames("cursorStyles");
        if (cursors.length > 0)
        {
            padCycleThumb(body, "贴纸", "cursorStyle", cursors, cursors, false, "cursorStyles");
        }
        else
        {
            body.addView(tv("（还没有导入鼠标贴纸）", 11, C_MUTED, false));
        }
        padSeekRow(body, "贴纸大小", "cursorSize", 16f, 160f);
        padSeekRow(body, "贴纸 X 偏移", "cursorX", -200f, 200f);
        padSeekRow(body, "贴纸 Y 偏移", "cursorY", -200f, 200f);

        body.addView(tv("对齐", 13, C_GOLD, true));
        padCheckRow(body, "编辑时自动对齐", "snap", true);
        padCheckRow(body, "中心对齐", "snapCenter", true);
        padCheckRow(body, "边缘对齐", "snapEdges", true);
        padSeekRow(body, "对齐距离", "snapDist", 0f, 40f);
        return sv;
    }

    private void padSeekRow(LinearLayout parent, String label, final String key, final float min, final float max)
    {
        final LinearLayout r = row();
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(tv(label, 13, C_TEXT, false), new LinearLayout.LayoutParams(dp(128), ViewGroup.LayoutParams.WRAP_CONTENT));
        final SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        float v = (float)padRoot.optDouble(key, min);
        v = Math.max(min, Math.min(max, v));
        bar.setProgress(Math.round((v - min) / (max - min) * 1000f));
        final TextView val = tv(padFmt(v), 12, C_MUTED, false);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser)
            {
                float nv = Math.round((min + (max - min) * progress / 1000f) * 1000f) / 1000f;
                val.setText(padFmt(nv));
                if (!fromUser || padSettingUp)
                {
                    return;
                }
                try
                {
                    padRoot.put(key, nv);
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                padSyncCache();
                padInvalidate();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s)
            {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s)
            {
            }
        });
        r.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(val, new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void padCheckRow(LinearLayout parent, String label, final String key, final boolean def)
    {
        final CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(C_TEXT);
        cb.setTextSize(13);
        cb.setChecked(padRoot.optBoolean(key, def));
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
        {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on)
            {
                if (padSettingUp || padRoot == null)
                {
                    return;
                }
                try
                {
                    padRoot.put(key, on);
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                padSyncCache();
                padInvalidate();
            }
        });
        parent.addView(cb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void padCycleRow(LinearLayout parent, String label, final String key, final String[] keys, final String[] labels, final boolean asInt)
    {
        final String prefix = label + "：";
        final TextView b = tv(prefix + padCycleLabel(key, keys, labels, asInt), 13, C_TEXT, false);
        b.setPadding(dp(10), dp(9), dp(10), dp(9));
        b.setBackground(option(false));
        b.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                String cur = asInt ? String.valueOf(padRoot.optInt(key, 0)) : padRoot.optString(key, "");
                int idx = 0;
                for (int i = 0; i < keys.length; i++)
                {
                    if (keys[i].equals(cur))
                    {
                        idx = i;
                        break;
                    }
                }
                idx = (idx + 1) % keys.length;
                try
                {
                    if (asInt)
                    {
                        padRoot.put(key, Integer.parseInt(keys[idx]));
                    }
                    else
                    {
                        padRoot.put(key, keys[idx]);
                    }
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                b.setText(prefix + labels[idx]);
                padSyncCache();
                padInvalidate();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(b, lp);
    }

    private File padStyleFile(String arrayKey, String name)
    {
        if (padRoot == null || name == null || name.length() == 0)
        {
            return null;
        }
        JSONArray a = padRoot.optJSONArray(arrayKey);
        if (a == null)
        {
            return null;
        }
        for (int i = 0; i < a.length(); i++)
        {
            JSONObject o = a.optJSONObject(i);
            if (o == null || !name.equals(o.optString("name", "")))
            {
                continue;
            }
            String file = o.optString("file", "");
            if (file.length() == 0)
            {
                return null;
            }
            return new File("cursorStyles".equals(arrayKey) ? cursorDir() : borderDir(), file);
        }
        return null;
    }

    private void setStyleThumb(ImageView iv, String arrayKey, String name)
    {
        if (iv == null)
        {
            return;
        }
        File f = padStyleFile(arrayKey, name);
        Bitmap bmp = f == null ? null : thumbOf(f);
        if (bmp != null)
        {
            iv.setImageBitmap(bmp);
            iv.setVisibility(View.VISIBLE);
        }
        else
        {
            iv.setImageDrawable(null);
            iv.setVisibility(View.INVISIBLE);
        }
    }

    // A style picker row: "label：name" on the left, the PNG itself on the right.
    private void padCycleThumb(LinearLayout parent, final String label, final String key, final String[] keys, final String[] labels, final boolean asInt, final String arrayKey)
    {
        LinearLayout r = row();
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(4);
        final TextView b = tv(label + "：" + padCycleLabel(key, keys, labels, asInt), 13, C_TEXT, false);
        b.setPadding(dp(10), dp(9), dp(10), dp(9));
        b.setBackground(option(false));
        final ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        thumb.setBackground(option(false));
        setStyleThumb(thumb, arrayKey, padRoot.optString(key, ""));
        r.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(34), dp(34));
        tp.leftMargin = dp(6);
        r.addView(thumb, tp);
        b.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                String cur = asInt ? String.valueOf(padRoot.optInt(key, 0)) : padRoot.optString(key, "");
                int idx = 0;
                for (int i = 0; i < keys.length; i++)
                {
                    if (keys[i].equals(cur))
                    {
                        idx = i;
                        break;
                    }
                }
                idx = (idx + 1) % keys.length;
                try
                {
                    if (asInt)
                    {
                        padRoot.put(key, Integer.parseInt(keys[idx]));
                    }
                    else
                    {
                        padRoot.put(key, keys[idx]);
                    }
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                b.setText(label + "：" + labels[idx]);
                setStyleThumb(thumb, arrayKey, keys[idx]);
                padSyncCache();
                padInvalidate();
            }
        });
        parent.addView(r, rp);
    }

    private String padCycleLabel(String key, String[] keys, String[] labels, boolean asInt)
    {
        if (padRoot == null)
        {
            return "";
        }
        String cur = asInt ? String.valueOf(padRoot.optInt(key, 0)) : padRoot.optString(key, "");
        for (int i = 0; i < keys.length; i++)
        {
            if (keys[i].equals(cur))
            {
                return labels[i];
            }
        }
        return labels.length > 0 ? labels[0] : cur;
    }

    private float padCursorScale(float previewW)
    {
        return 1.6f * previewW / padGameW();
    }

    private Bitmap padCursorBitmap()
    {
        if (padRoot == null)
        {
            return null;
        }
        String want = padRoot.optString("cursorStyle", "");
        JSONArray arr = padRoot.optJSONArray("cursorStyles");
        if (arr == null)
        {
            return null;
        }
        for (int i = 0; i < arr.length(); i++)
        {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || !want.equals(o.optString("name", "")))
            {
                continue;
            }
            String file = o.optString("file", "");
            if (file.length() == 0)
            {
                return null;
            }
            if (padCursorCache.containsKey(file))
            {
                return padCursorCache.get(file);
            }
            Bitmap bmp = null;
            try
            {
                BitmapFactory.Options oo = new BitmapFactory.Options();
                oo.inSampleSize = 2;
                bmp = BitmapFactory.decodeFile(new File(cursorDir(), file).getAbsolutePath(), oo);
            }
            catch (Throwable t2)
            {
                bmp = null;
            }
            padCursorCache.put(file, bmp);
            return bmp;
        }
        return null;
    }

    private int[] versionParts(String v)
    {
        if (v == null)
        {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)").matcher(v);
        if (!m.find())
        {
            return null;
        }
        try
        {
            return new int[] { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) };
        }
        catch (Exception e)
        {
            return null;
        }
    }

    // The adapted range is shown under the game version; outside it a small triangle badge marks the state
    // (yellow "?" above the range, red "!" below it — e.g. 1.6 cannot run).
    private void refreshVersionNote()
    {
        if (verRange == null)
        {
            return;
        }
        String v = gameVersion();
        if (verPill != null)
        {
            verPill.setText(v);
        }
        String range = "适配 1.7." + GAME_MIN_BUILD + " – 1.7." + GAME_MAX_BUILD;
        int[] p = versionParts(v);
        if (p == null)
        {
            verRange.setText(range);
            verRange.setTextColor(C_MUTED);
            if (verBadge != null)
            {
                verBadge.setVisibility(View.GONE);
            }
            return;
        }
        boolean tooOld = p[0] < 1 || (p[0] == 1 && p[1] < 7) || (p[0] == 1 && p[1] == 7 && p[2] < GAME_MIN_BUILD);
        boolean tooNew = p[0] > 1 || (p[0] == 1 && p[1] > 7) || (p[0] == 1 && p[1] == 7 && p[2] > GAME_MAX_BUILD);
        if (tooOld)
        {
            verRange.setText(range + " · " + v + " 太旧，可能无法运行");
            verRange.setTextColor(C_BAD);
            if (verBadge != null)
            {
                verBadge.setBadge(0xFFC0473E, "!");
                verBadge.setVisibility(View.VISIBLE);
            }
        }
        else if (tooNew)
        {
            verRange.setText(range + " · " + v + " 在范围外（未验证，可反馈）");
            verRange.setTextColor(C_WARN);
            if (verBadge != null)
            {
                verBadge.setBadge(0xFFD8A93F, "?");
                verBadge.setVisibility(View.VISIBLE);
            }
        }
        else
        {
            verRange.setText(range + " · 已适配");
            verRange.setTextColor(C_MUTED);
            if (verBadge != null)
            {
                verBadge.setVisibility(View.GONE);
            }
        }
    }

    private static int memColor(float used)
    {
        float t = Math.max(0f, Math.min(1f, used));
        int a, b;
        float k;
        if (t < 0.5f)
        {
            a = 0xFF8FB66A;
            b = 0xFFE0B040;
            k = t / 0.5f;
        }
        else
        {
            a = 0xFFE0B040;
            b = 0xFFC0473E;
            k = (t - 0.5f) / 0.5f;
        }
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg2 = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * k);
        int g = Math.round(ag + (bg2 - ag) * k);
        int bl = Math.round(ab + (bb - ab) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // Memory usage bar: more used = longer and redder, more free = shorter and greener.
    private final class MemBar extends View
    {
        float frac = 0.5f;

        MemBar(Context c)
        {
            super(c);
        }

        void setFraction(float f)
        {
            frac = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas)
        {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0)
            {
                return;
            }
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(0xFF232A33);
            canvas.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, bg);
            Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
            fg.setColor(memColor(frac));
            float fw = Math.max(h, w * frac);
            canvas.drawRoundRect(new RectF(0, 0, fw, h), h / 2f, h / 2f, fg);
        }
    }

    // A small triangle with a glyph: yellow "?" above the adapted range, red "!" below it.
    private final class TriBadge extends View
    {
        int color = 0xFFD8A93F;
        String glyph = "?";

        TriBadge(Context c)
        {
            super(c);
        }

        void setBadge(int color, String glyph)
        {
            this.color = color;
            this.glyph = glyph;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas)
        {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0)
            {
                return;
            }
            Path p = new Path();
            p.moveTo(w * 0.5f, h * 0.06f);
            p.lineTo(w * 0.96f, h * 0.94f);
            p.lineTo(w * 0.04f, h * 0.94f);
            p.close();
            Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
            f.setColor(color);
            canvas.drawPath(p, f);
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
            s.setStyle(Paint.Style.STROKE);
            s.setStrokeWidth(Math.max(1.5f, (float)dp(1)));
            s.setColor(0xFF0A0C0F);
            canvas.drawPath(p, s);
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(0xFF101418);
            tp.setFakeBoldText(true);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTextSize(h * 0.42f);
            canvas.drawText(glyph, w * 0.5f, h * 0.84f, tp);
        }
    }

    private final class PadPreview extends View
    {
        final boolean interactive;
        boolean sim;
        int dragIdx = -100;
        float grabX, grabY;
        float simLastX, simLastY;
        float snapLineX = -1f, snapLineY = -1f;

        PadPreview(boolean interactive)
        {
            super(LauncherActivity.this);
            this.interactive = interactive;
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec)
        {
            int wSize = MeasureSpec.getSize(wSpec);
            int hSize = MeasureSpec.getSize(hSpec);
            int hMode = MeasureSpec.getMode(hSpec);
            float aspect = padAspect();
            int w, h;
            if (hMode == MeasureSpec.EXACTLY && hSize > 0)
            {
                w = Math.min(wSize, Math.round(hSize * aspect));
                h = Math.round(w / aspect);
            }
            else
            {
                w = wSize;
                h = Math.round(w / aspect);
            }
            setMeasuredDimension(Math.max(1, w), Math.max(1, h));
        }

        private int padPalette(int i)
        {
            int[] cols = { 0xFF265799, 0xFF2E8C4D, 0xFF525252, 0xFFB87024, 0xFF9E3333, 0xFF664099, 0xFFEBEBEB, 0xFF1A1A1A };
            if (i < 0 || i >= cols.length)
            {
                i = 0;
            }
            return cols[i];
        }

        private void drawPadShape(Canvas canvas, Paint p, PadCtl c, float x, float y, float rx, float ry)
        {
            if (c.style == 1)
            {
                canvas.drawOval(new RectF(x - rx, y - ry, x + rx, y + ry), p);
            }
            else if (c.style == 2)
            {
                float rad = Math.min(rx, ry) * 0.35f;
                canvas.drawRoundRect(new RectF(x - rx, y - ry, x + rx, y + ry), rad, rad, p);
            }
            else if (c.style == 3)
            {
                int n = Math.max(3, Math.min(8, c.sides <= 0 ? 4 : c.sides));
                Path path = new Path();
                for (int k = 0; k < n; k++)
                {
                    double ang = Math.toRadians(c.rot + 360.0 * k / n);
                    float px = x + (float)(Math.cos(ang) * rx);
                    float py = y + (float)(Math.sin(ang) * ry);
                    if (k == 0)
                    {
                        path.moveTo(px, py);
                    }
                    else
                    {
                        path.lineTo(px, py);
                    }
                }
                path.close();
                canvas.drawPath(path, p);
            }
            else
            {
                canvas.drawRect(x - rx, y - ry, x + rx, y + ry, p);
            }
        }

        @Override
        protected void onDraw(Canvas canvas)
        {
            float w = getWidth();
            float h = getHeight();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF0E1319);
            canvas.drawRect(0, 0, w, h, p);
            p.setColor(0xFF171F28);
            for (int i = 1; i < 10; i++)
            {
                canvas.drawRect(w * i / 10f, 0, w * i / 10f + 1f, h, p);
            }
            for (int i = 1; i < 5; i++)
            {
                canvas.drawRect(0, h * i / 5f, w, h * i / 5f + 1f, p);
            }
            float u = padUnit(w);

            // the status chip
            float cx = padChipNX * w;
            float cy = padChipNY * h;
            float cw = 72f * padChipScale * padChipW * u;
            float ch = 24f * padChipScale * padChipH * u;
            RectF chip = new RectF(cx - cw * 0.5f, cy - ch * 0.5f, cx + cw * 0.5f, cy + ch * 0.5f);
            p.setColor(Color.argb((int)(Math.max(0f, Math.min(1f, padChipAlpha)) * 200f), 40, 120, 60));
            canvas.drawRoundRect(chip, ch * 0.3f, ch * 0.3f, p);
            if (padSel == -2)
            {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.5f, dp(1)));
                p.setColor(C_GOLD);
                canvas.drawRoundRect(chip, ch * 0.3f, ch * 0.3f, p);
                p.setStyle(Paint.Style.FILL);
            }

            for (int i = 0; i < padCtls.size(); i++)
            {
                PadCtl c = padCtls.get(i);
                float x = c.nx * w;
                float y = c.ny * h;
                float r = ((c.kind == 0 || c.kind == 6) ? 78f : 40f) * Math.max(0.2f, c.scale) * u;
                float rx = r * Math.max(0.2f, c.wScale);
                float ry = r * Math.max(0.2f, c.hScale);
                int col = c.customColor ? Color.rgb(Math.max(0, Math.min(255, c.cr)), Math.max(0, Math.min(255, c.cg)), Math.max(0, Math.min(255, c.cb))) : padPalette(c.tint);
                int a = c.customColor ? c.ca : 110;
                a = (int)(a * Math.max(0f, Math.min(1f, c.alpha)));
                p.setColor(Color.argb(a, Color.red(col), Color.green(col), Color.blue(col)));
                drawPadShape(canvas, p, c, x, y, rx, ry);
                if (i == padSel)
                {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(Math.max(1.5f, dp(1)));
                    p.setColor(C_GOLD);
                    drawPadShape(canvas, p, c, x, y, rx + 1.5f, ry + 1.5f);
                    p.setStyle(Paint.Style.FILL);
                }
                String text = padLabel(c);
                if (text.length() > 0)
                {
                    p.setColor(0xFFF0E6D2);
                    p.setTextSize(Math.max(9f, Math.min(16f, Math.min(rx, ry) * 0.85f)));
                    p.setTextAlign(Paint.Align.CENTER);
                    canvas.drawText(text, x, y + p.getTextSize() * 0.35f, p);
                }
            }

            if (interactive && (snapLineX >= 0f || snapLineY >= 0f))
            {
                Paint sp = new Paint();
                if (snapLineX >= 0f)
                {
                    sp.setColor(0x734DFF99);
                    canvas.drawRect(snapLineX - 1.5f, 0f, snapLineX + 1.5f, h, sp);
                }
                if (snapLineY >= 0f)
                {
                    sp.setColor(0x734DCCFF);
                    canvas.drawRect(0f, snapLineY - 1.5f, w, snapLineY + 1.5f, sp);
                }
            }
            if (sim && padRoot != null)
            {
                // the click point (the crosshair) stays in the middle; the sticker is dragged around it
                float mx = w * 0.5f;
                float my = h * 0.5f;
                float cs = padCursorScale(w);
                if (padRoot.optBoolean("useCursor", false))
                {
                    Bitmap bmp = padCursorBitmap();
                    if (bmp != null)
                    {
                        float chh = Math.max(6f, (float)padRoot.optDouble("cursorSize", 48) * cs);
                        float cww = chh * ((float)bmp.getWidth() / Math.max(1, bmp.getHeight()));
                        float ox = (float)padRoot.optDouble("cursorX", 0) * cs;
                        float oy = (float)padRoot.optDouble("cursorY", 0) * cs;
                        RectF dr = new RectF(mx + ox - cww * 0.5f, my + oy - chh * 0.5f, mx + ox + cww * 0.5f, my + oy + chh * 0.5f);
                        canvas.drawBitmap(bmp, null, dr, null);
                    }
                }
                Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
                float armL = Math.max(14f, dp(7));
                cp.setColor(0xFF000000);
                cp.setStrokeWidth(Math.max(3f, (float)dp(2)));
                canvas.drawLine(mx - armL, my, mx + armL, my, cp);
                canvas.drawLine(mx, my - armL, mx, my + armL, cp);
                cp.setColor(0xFFFFFFFF);
                cp.setStrokeWidth(Math.max(1.2f, (float)dp(1)));
                canvas.drawLine(mx - armL, my, mx + armL, my, cp);
                canvas.drawLine(mx, my - armL, mx, my + armL, cp);
            }
        }

        private int hit(float x, float y, float w, float h)
        {
            float u = padUnit(w);
            for (int i = padCtls.size() - 1; i >= 0; i--)
            {
                PadCtl c = padCtls.get(i);
                float cx = c.nx * w;
                float cy = c.ny * h;
                float r = ((c.kind == 0 || c.kind == 6) ? 78f : 40f) * Math.max(0.2f, c.scale) * u;
                float rx = Math.max(18f, r * Math.max(0.2f, c.wScale));
                float ry = Math.max(18f, r * Math.max(0.2f, c.hScale));
                if (Math.abs(x - cx) <= rx && Math.abs(y - cy) <= ry)
                {
                    return i;
                }
            }
            float cw = Math.max(24f, 72f * padChipScale * padChipW * u) * 0.5f + 8f;
            float ch = Math.max(16f, 24f * padChipScale * padChipH * u) * 0.5f + 8f;
            if (Math.abs(x - padChipNX * w) <= cw && Math.abs(y - padChipNY * h) <= ch)
            {
                return -2;
            }
            return -100;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e)
        {
            if (padRoot == null)
            {
                return false;
            }
            float w = getWidth();
            float h = getHeight();
            float x = e.getX();
            float y = e.getY();
            int action = e.getActionMasked();
            if (sim)
            {
                if (action == MotionEvent.ACTION_DOWN)
                {
                    simLastX = x;
                    simLastY = y;
                    return true;
                }
                if (action == MotionEvent.ACTION_MOVE)
                {
                    float cs = padCursorScale(w);
                    float dx = (x - simLastX) / Math.max(0.01f, cs);
                    float dy = (y - simLastY) / Math.max(0.01f, cs);
                    simLastX = x;
                    simLastY = y;
                    if (Math.abs(dx) > 0.001f || Math.abs(dy) > 0.001f)
                    {
                        float nx = (float)padRoot.optDouble("cursorX", 0) + dx;
                        float ny = (float)padRoot.optDouble("cursorY", 0) + dy;
                        nx = Math.max(-200f, Math.min(200f, nx));
                        ny = Math.max(-200f, Math.min(200f, ny));
                        simSetOffset("cursorX", nx, false);
                        simSetOffset("cursorY", ny, false);
                    }
                    return true;
                }
                return true;
            }
            if (!interactive)
            {
                return false;
            }
            if (action == MotionEvent.ACTION_DOWN)
            {
                dragIdx = hit(x, y, w, h);
                if (dragIdx == -100)
                {
                    return false;
                }
                padSel = dragIdx;
                if (dragIdx == -2)
                {
                    grabX = x - padChipNX * w;
                    grabY = y - padChipNY * h;
                }
                else
                {
                    PadCtl c = padCtls.get(dragIdx);
                    grabX = x - c.nx * w;
                    grabY = y - c.ny * h;
                }
                padRefreshSelection();
                invalidate();
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE && dragIdx != -100)
            {
                float nx = clamp01((x - grabX) / w);
                float ny = clamp01((y - grabY) / h);
                // the alignment switches of the pad settings (same as the in-game edit mode)
                float rx = 0f, ry = 0f;
                if (dragIdx == -2)
                {
                    rx = 36f * padChipScale * padChipW * padUnit(w);
                    ry = 12f * padChipScale * padChipH * padUnit(w);
                }
                else
                {
                    PadCtl cc = padCtls.get(dragIdx);
                    float r0 = ((cc.kind == 0 || cc.kind == 6) ? 78f : 40f) * Math.max(0.2f, cc.scale) * padUnit(w);
                    rx = r0 * Math.max(0.2f, cc.wScale);
                    ry = r0 * Math.max(0.2f, cc.hScale);
                }
                snapLineX = -1f;
                snapLineY = -1f;
                if (padRoot.optBoolean("snap", true))
                {
                    float d = (float)Math.max(0.0, padRoot.optDouble("snapDist", 6f)) * padCursorScale(w);
                    d = Math.max(dp(6), d);
                    boolean sc = padRoot.optBoolean("snapCenter", true);
                    boolean se = padRoot.optBoolean("snapEdges", true);
                    float cx = nx * w, cy = ny * h;
                    float x1 = cx - rx, x2 = cx + rx, y1 = cy - ry, y2 = cy + ry;
                    float bestX = Float.MAX_VALUE, bestY = Float.MAX_VALUE;
                    float dx = 0f, dy = 0f;
                    float lineX = -1f, lineY = -1f;
                    float unit = padUnit(w);
                    for (int t2 = -1; t2 < padCtls.size(); t2++)
                    {
                        if (t2 == dragIdx)
                        {
                            continue;
                        }
                        float ocx, ocy, ox1, ox2, oy1, oy2;
                        if (t2 < 0)
                        {
                            ocx = padChipNX * w;
                            ocy = padChipNY * h;
                            float cw2 = 36f * padChipScale * padChipW * unit;
                            float ch2 = 12f * padChipScale * padChipH * unit;
                            ox1 = ocx - cw2;
                            ox2 = ocx + cw2;
                            oy1 = ocy - ch2;
                            oy2 = ocy + ch2;
                        }
                        else
                        {
                            PadCtl o = padCtls.get(t2);
                            ocx = o.nx * w;
                            ocy = o.ny * h;
                            float or = ((o.kind == 0 || o.kind == 6) ? 78f : 40f) * Math.max(0.2f, o.scale) * unit;
                            float orx = or * Math.max(0.2f, o.wScale);
                            float ory = or * Math.max(0.2f, o.hScale);
                            ox1 = ocx - orx;
                            ox2 = ocx + orx;
                            oy1 = ocy - ory;
                            oy2 = ocy + ory;
                        }
                        if (sc)
                        {
                            float ddx = ocx - cx;
                            if (Math.abs(ddx) <= d && Math.abs(ddx) < bestX)
                            {
                                bestX = Math.abs(ddx);
                                dx = ddx;
                                lineX = ocx;
                            }
                            float ddy = ocy - cy;
                            if (Math.abs(ddy) <= d && Math.abs(ddy) < bestY)
                            {
                                bestY = Math.abs(ddy);
                                dy = ddy;
                                lineY = ocy;
                            }
                        }
                        if (se)
                        {
                            float ex1 = ox1 - x1;
                            if (Math.abs(ex1) <= d && Math.abs(ex1) < bestX)
                            {
                                bestX = Math.abs(ex1);
                                dx = ex1;
                                lineX = ox1;
                            }
                            float ex2 = ox2 - x2;
                            if (Math.abs(ex2) <= d && Math.abs(ex2) < bestX)
                            {
                                bestX = Math.abs(ex2);
                                dx = ex2;
                                lineX = ox2;
                            }
                            float ey1 = oy1 - y1;
                            if (Math.abs(ey1) <= d && Math.abs(ey1) < bestY)
                            {
                                bestY = Math.abs(ey1);
                                dy = ey1;
                                lineY = oy1;
                            }
                            float ey2 = oy2 - y2;
                            if (Math.abs(ey2) <= d && Math.abs(ey2) < bestY)
                            {
                                bestY = Math.abs(ey2);
                                dy = ey2;
                                lineY = oy2;
                            }
                        }
                    }
                    if (bestX < Float.MAX_VALUE)
                    {
                        nx = clamp01((cx + dx) / w);
                        snapLineX = lineX;
                    }
                    if (bestY < Float.MAX_VALUE)
                    {
                        ny = clamp01((cy + dy) / h);
                        snapLineY = lineY;
                    }
                }
                try
                {
                    if (dragIdx == -2)
                    {
                        padChipNX = nx;
                        padChipNY = ny;
                        padRoot.put("chipNX", round3(nx));
                        padRoot.put("chipNY", round3(ny));
                    }
                    else
                    {
                        PadCtl c = padCtls.get(dragIdx);
                        c.nx = nx;
                        c.ny = ny;
                        c.obj.put("nx", round3(nx));
                        c.obj.put("ny", round3(ny));
                    }
                }
                catch (Exception ignored)
                {
                }
                padDirty = true;
                invalidate();
                if (padMini != null)
                {
                    padMini.invalidate();
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
            {
                dragIdx = -100;
                snapLineX = -1f;
                snapLineY = -1f;
                invalidate();
                return true;
            }
            return true;
        }
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
}
