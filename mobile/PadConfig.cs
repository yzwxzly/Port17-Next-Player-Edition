// Ported from VirtualPad 1.3.0 (MIT) VirtualPadSettings.cs + built-in PadStore (portpad.json).
using System;
using System.Collections.Generic;
using Verse;

namespace PortMobile
{
    public class LayoutProfile : IExposable
    {
        public string name = "layout";

        // New format: full control list snapshot.
        public List<PadControl> saved = new List<PadControl>();

        // Legacy (0.10 and older) fields, still read so old profiles keep working.
        public float joyNX, joyNY, joyScale;
        public float lmbNX, lmbNY, lmbScale;
        public float rmbNX, rmbNY, rmbScale;
        public float chipNX, chipNY, chipScale;

        public void ExposeData()
        {
            Scribe_Values.Look(ref name, "name", "layout");
            Scribe_Collections.Look(ref saved, "saved", LookMode.Deep);
            Scribe_Values.Look(ref joyNX, "joyNX", 0f);
            Scribe_Values.Look(ref joyNY, "joyNY", 0f);
            Scribe_Values.Look(ref joyScale, "joyScale", 1f);
            Scribe_Values.Look(ref lmbNX, "lmbNX", 0f);
            Scribe_Values.Look(ref lmbNY, "lmbNY", 0f);
            Scribe_Values.Look(ref lmbScale, "lmbScale", 1f);
            Scribe_Values.Look(ref rmbNX, "rmbNX", 0f);
            Scribe_Values.Look(ref rmbNY, "rmbNY", 0f);
            Scribe_Values.Look(ref rmbScale, "rmbScale", 1f);
            Scribe_Values.Look(ref chipNX, "chipNX", 0.5f);
            Scribe_Values.Look(ref chipNY, "chipNY", 0.03f);
            Scribe_Values.Look(ref chipScale, "chipScale", 1f);
            if (Scribe.mode == LoadSaveMode.PostLoadInit && saved == null)
                saved = new List<PadControl>();
        }

        public bool HasControls { get { return saved != null && saved.Count > 0; } }
    }

    public class PadSettings
    {
        public float sensitivity = 1.15f;
        public float panFactor = 1.8f;
        // 0 all cells, 1 cells + Shift proportional, 2 proportional + Shift cells,
        // 3 all proportional (default).
        public int panMode = 3;
        public float panCells = 60f;
        public bool worldProportional = true;
        public float shiftBoost = 2f;
        public float zoomSpeed = 1f; // used from M4 on

        // Controls. Everything on screen except the status chip lives here.
        public List<PadControl> controls = new List<PadControl>();
        public bool listMigrated;

        // Legacy layout fields: only used to migrate pre-0.12 settings.
        public float joyNX = 0.065f, joyNY = 0.74f, joyScale = 1f;
        public float lmbNX = 0.964f, lmbNY = 0.58f, lmbScale = 1f;
        public float rmbNX = 0.964f, rmbNY = 0.711f, rmbScale = 1f;
        public float chipNX = 0.5f, chipNY = 0.03f, chipScale = 1f;

        public bool snap = true;
        public float snapDist = 6f;
        public bool snapMigrated;
        public bool snapCenter = true;
        public bool snapEdges = true;
        public bool joyRound = true;
        public bool tapClicks = true; // tap on the trackpad = left click

        // Experimental: draw the pad inside the topmost window (above it), with a
        // manual calibration for that window's coordinate space.
        public bool pinchZoom = true;
        public bool doubleDrag = true; // double tap and hold = left drag
        public bool fixedSize = true;  // keep controls at a fixed pixel size

        // Status chip: width/height multipliers and opacity.
        public float chipW = 1f, chipH = 1f, chipAlpha = 1f;

        // Global label color.
        public int textTint = 6;          // palette index, 6 = white
        public bool textCustom;
        public float tcr = 255f, tcg = 255f, tcb = 255f, tca = 255f;
        public bool pinchPhoto = true; // spread = zoom in, like viewing a photo

        public bool winDraw = true;
        public float winCalX;
        public float winCalY;

        public List<LayoutProfile> profiles = new List<LayoutProfile>();

        public void ExposeData()
        {
            Scribe_Values.Look(ref sensitivity, "sensitivity", 1.15f);
            Scribe_Values.Look(ref panFactor, "panFactor", 1.8f);
            Scribe_Values.Look(ref panMode, "panMode", 3);
            Scribe_Values.Look(ref panCells, "panCells", 60f);
            Scribe_Values.Look(ref worldProportional, "worldProportional", true);
            Scribe_Values.Look(ref shiftBoost, "shiftBoost", 2f);
            Scribe_Values.Look(ref zoomSpeed, "zoomSpeed", 1f);

            Scribe_Collections.Look(ref controls, "controls", LookMode.Deep);
            Scribe_Values.Look(ref listMigrated, "listMigrated", false);

            Scribe_Values.Look(ref joyNX, "joyNX", 0.065f);
            Scribe_Values.Look(ref joyNY, "joyNY", 0.74f);
            Scribe_Values.Look(ref joyScale, "joyScale", 1f);
            Scribe_Values.Look(ref lmbNX, "lmbNX", 0.964f);
            Scribe_Values.Look(ref lmbNY, "lmbNY", 0.58f);
            Scribe_Values.Look(ref lmbScale, "lmbScale", 1f);
            Scribe_Values.Look(ref rmbNX, "rmbNX", 0.964f);
            Scribe_Values.Look(ref rmbNY, "rmbNY", 0.711f);
            Scribe_Values.Look(ref rmbScale, "rmbScale", 1f);
            Scribe_Values.Look(ref chipNX, "chipNX", 0.5f);
            Scribe_Values.Look(ref chipNY, "chipNY", 0.03f);
            Scribe_Values.Look(ref chipScale, "chipScale", 1f);

            Scribe_Values.Look(ref snap, "snap", true);
            Scribe_Values.Look(ref snapDist, "snapDist", 6f);
            Scribe_Values.Look(ref snapMigrated, "snapMigrated", false);
            Scribe_Values.Look(ref snapCenter, "snapCenter", true);
            Scribe_Values.Look(ref snapEdges, "snapEdges", true);
            Scribe_Values.Look(ref joyRound, "joyRound", true);
            Scribe_Values.Look(ref tapClicks, "tapClicks", true);
            Scribe_Values.Look(ref pinchZoom, "pinchZoom", true);
            Scribe_Values.Look(ref doubleDrag, "doubleDrag", true);
            Scribe_Values.Look(ref fixedSize, "fixedSize", true);
            Scribe_Values.Look(ref chipW, "chipW", 1f);
            Scribe_Values.Look(ref chipH, "chipH", 1f);
            Scribe_Values.Look(ref chipAlpha, "chipAlpha", 1f);
            Scribe_Values.Look(ref textTint, "textTint", 6);
            Scribe_Values.Look(ref textCustom, "textCustom", false);
            Scribe_Values.Look(ref tcr, "tcr", 255f);
            Scribe_Values.Look(ref tcg, "tcg", 255f);
            Scribe_Values.Look(ref tcb, "tcb", 255f);
            Scribe_Values.Look(ref tca, "tca", 255f);
            Scribe_Values.Look(ref pinchPhoto, "pinchPhoto", true);
            Scribe_Values.Look(ref winDraw, "winDraw", true);
            Scribe_Values.Look(ref winCalX, "winCalX", 0f);
            Scribe_Values.Look(ref winCalY, "winCalY", 0f);
            Scribe_Collections.Look(ref profiles, "layouts", LookMode.Deep);

            if (Scribe.mode == LoadSaveMode.PostLoadInit)
            {
                if (!snapMigrated)
                {
                    if (System.Math.Abs(snapDist - 12f) < 0.01f) snapDist = 6f;
                    snapMigrated = true;
                }
                if (profiles == null) profiles = new List<LayoutProfile>();
                EnsureControls();
            }
        }

        // Builds the control list on first use, migrating the old fixed layout.
        public void EnsureControls()
        {
            if (controls == null) controls = new List<PadControl>();
            if (controls.Count > 0)
            {
                listMigrated = true;
                return;
            }

            if (!listMigrated)
            {
                controls.Add(PadControl.Make(CtrlKind.Stick, "stick", "", joyNX, joyNY, joyScale));
                controls.Add(PadControl.Make(CtrlKind.MouseLeft, "lmb", "", lmbNX, lmbNY, lmbScale));
                controls.Add(PadControl.Make(CtrlKind.MouseRight, "rmb", "", rmbNX, rmbNY, rmbScale));
                listMigrated = true;
            }
            else
            {
                // The player removed everything (should not happen); never leave
                // the pad without at least a stick and a left button.
                AddCore(CtrlKind.Stick, "stick", "", 0.065f, 0.74f, 1f);
                AddCore(CtrlKind.MouseLeft, "lmb", "", 0.964f, 0.58f, 1f);
            }
        }

        void AddCore(CtrlKind k, string id, string key, float nx, float ny, float sc)
        {
            for (int i = 0; i < controls.Count; i++)
                if (controls[i] != null && controls[i].kind == (int)k) return;
            controls.Add(PadControl.Make(k, id, key, nx, ny, sc));
        }

        public string NewKeyId()
        {
            int n = 1;
            while (true)
            {
                string id = "key" + n;
                bool used = false;
                for (int i = 0; i < controls.Count; i++)
                    if (controls[i] != null && controls[i].id == id) { used = true; break; }
                if (!used) return id;
                n++;
            }
        }

        // New key controls are stacked a bit lower each time so they do not overlap.
        public PadControl AddKeyControl()
        {
            EnsureControls();
            int keys = 0;
            for (int i = 0; i < controls.Count; i++)
                if (controls[i] != null && controls[i].IsKey) keys++;

            float nx = 0.88f;
            float ny = 0.30f + keys * 0.075f;
            if (ny > 0.88f) ny = 0.88f - (keys % 4) * 0.075f;

            PadControl c = PadControl.Make(CtrlKind.Key, NewKeyId(), "Escape", nx, ny, 1f);
            controls.Add(c);
            return c;
        }

        public PadControl AddDpadControl()
        {
            EnsureControls();
            string id = "dpad";
            int n = 2;
            while (FindById(id) != null)
            {
                id = "dpad" + n;
                n++;
            }
            PadControl c = PadControl.Make(CtrlKind.Dpad, id, "", 0.30f, 0.74f, 1f);
            controls.Add(c);
            return c;
        }

        public void RemoveControl(int idx)
        {
            if (controls == null) return;
            if (idx < 0 || idx >= controls.Count) return;
            if (controls.Count <= 1) return;
            controls.RemoveAt(idx);
        }

        public int CountKind(CtrlKind k)
        {
            int n = 0;
            if (controls == null) return 0;
            for (int i = 0; i < controls.Count; i++)
                if (controls[i] != null && controls[i].kind == (int)k) n++;
            return n;
        }

        public PadControl FindById(string id)
        {
            if (controls == null) return null;
            for (int i = 0; i < controls.Count; i++)
                if (controls[i] != null && controls[i].id == id) return controls[i];
            return null;
        }

        // ---- layout profiles -------------------------------------------------

        public void CaptureLayout(string n)
        {
            LayoutProfile p = new LayoutProfile();
            p.name = n;
            p.saved = new List<PadControl>();
            EnsureControls();
            for (int i = 0; i < controls.Count; i++)
                if (controls[i] != null) p.saved.Add(controls[i].Copy());

            p.chipNX = chipNX; p.chipNY = chipNY; p.chipScale = chipScale;
            p.joyNX = joyNX; p.joyNY = joyNY; p.joyScale = joyScale;
            p.lmbNX = lmbNX; p.lmbNY = lmbNY; p.lmbScale = lmbScale;
            p.rmbNX = rmbNX; p.rmbNY = rmbNY; p.rmbScale = rmbScale;

            profiles.RemoveAll(x => x != null && x.name == n);
            profiles.Add(p);
        }

        public void ApplyLayout(LayoutProfile p)
        {
            if (p == null) return;

            if (p.HasControls)
            {
                controls = new List<PadControl>();
                for (int i = 0; i < p.saved.Count; i++)
                {
                    if (p.saved[i] == null) continue;
                    controls.Add(p.saved[i].Copy());
                }
                listMigrated = true;
            }
            else
            {
                // Legacy profile: apply the old fixed layout to matching kinds.
                EnsureControls();
                ApplyLegacy(p.joyNX, p.joyNY, p.joyScale, CtrlKind.Stick);
                ApplyLegacy(p.lmbNX, p.lmbNY, p.lmbScale, CtrlKind.MouseLeft);
                ApplyLegacy(p.rmbNX, p.rmbNY, p.rmbScale, CtrlKind.MouseRight);
            }

            chipNX = p.chipNX; chipNY = p.chipNY; chipScale = p.chipScale;
        }

        void ApplyLegacy(float nx, float ny, float sc, CtrlKind k)
        {
            for (int i = 0; i < controls.Count; i++)
            {
                PadControl c = controls[i];
                if (c == null || c.kind != (int)k) continue;
                c.nx = nx; c.ny = ny; c.scale = sc;
            }
        }

        public void ResetLayout()
        {
            EnsureControls();

            // Keep the player's own key controls, but put every control back to
            // the state it had when it was created.
            for (int i = 0; i < controls.Count; i++)
            {
                PadControl c = controls[i];
                if (c == null) continue;
                c.nx = c.defNX;
                c.ny = c.defNY;
                c.scale = c.defScale;
                c.keyName = c.defKeyName;
            }

            // The three core controls must exist after a reset.
            AddCore(CtrlKind.Stick, "stick", "", 0.065f, 0.74f, 1f);
            AddCore(CtrlKind.MouseLeft, "lmb", "", 0.964f, 0.58f, 1f);
            AddCore(CtrlKind.MouseRight, "rmb", "", 0.964f, 0.711f, 1f);

            chipNX = 0.5f; chipNY = 0.03f; chipScale = 1f;
        }

        // ---- built-in additions ------------------------------------------------

        // 虚拟按键总开关 (the in-game "Virtual Keys" option): on by default.
        public bool enabled = true;
        // 接了鼠标和键盘时也不自动隐藏虚拟按键（玩家手动打开过就置 true）
        public bool keepOnWithMouse;

        // 自定义边框 (stage 2): whether a custom border is used, which style, and the imported styles
        // (registered by the launcher, outside the game).
        public bool useCustomBorder;
        public string borderStyle = "";
        public List<PadBorderStyle> borderStyles = new List<PadBorderStyle>();

        // 状态条 (status chip) custom border: "" = none, otherwise a name from borderStyles.
        public string chipBorderStyle = "";

        // 自定义鼠标贴纸 (padcursors/*.png): drawn at the cursor, centred, with an offset and a height in UI units.
        public bool useCursor;
        public string cursorStyle = "";
        public float cursorX, cursorY;
        public float cursorSize = 48f;
        // 蓝牙/物理鼠标也用这个贴纸 (drawn at the hardware pointer when one is connected; not the pad's own cursor).
        public bool cursorOnMouse = false;
        public List<PadBorderStyle> cursorStyles = new List<PadBorderStyle>();
    }

    /// <summary>One imported custom border: a PNG frame plus its nine-slice margins (pixels).</summary>
    public class PadBorderStyle
    {
        public string name = "";
        public string file = "";
        public int sliceL, sliceT, sliceR, sliceB;
        public float inset;
    }

    /// <summary>Loads/saves the pad settings as portpad.json next to the game (same folder as the old pad.json).</summary>
    public static class PadStore
    {
        private const string FileName = "portpad.json";
        private static readonly System.Text.Json.JsonSerializerOptions Opt = new System.Text.Json.JsonSerializerOptions
        {
            IncludeFields = true,
            IgnoreReadOnlyProperties = true,
            WriteIndented = false,
        };

        public static PadSettings St;

        public static string FilePath
        {
            get { return System.IO.Path.Combine(AppContext.BaseDirectory, FileName); }
        }

        public static void Load()
        {
            PadSettings s = null;
            try
            {
                string path = FilePath;
                if (System.IO.File.Exists(path))
                {
                    string text = System.IO.File.ReadAllText(path);
                    s = System.Text.Json.JsonSerializer.Deserialize<PadSettings>(text, Opt);
                }
            }
            catch (Exception e)
            {
                Console.WriteLine("[mobile] pad: settings not read (" + e.GetType().Name + ": " + e.Message + "), defaults used");
                s = null;
            }
            bool fresh = s == null;
            if (s == null) s = new PadSettings();
            if (fresh)
            {
                // First run of the built-in pad: take over the old mod's layout and settings if there are any.
                try { PadMigrate.TryImportModSettings(s); } catch { }
            }
            if (s.controls == null) s.controls = new List<PadControl>();
            if (s.profiles == null) s.profiles = new List<LayoutProfile>();
            if (s.borderStyles == null) s.borderStyles = new List<PadBorderStyle>();
            if (s.cursorStyles == null) s.cursorStyles = new List<PadBorderStyle>();
            s.EnsureControls();
            ScanBorders(s);
            ScanCursors(s);
            St = s;
            Save();
        }

        /// <summary>Registers every PNG in padborders/ as a custom border style (the launcher imports files there).</summary>
        public static void ScanBorders(PadSettings s)
        {
            try
            {
                if (s.borderStyles == null) s.borderStyles = new List<PadBorderStyle>();
                string dir = System.IO.Path.Combine(AppContext.BaseDirectory, "padborders");
                if (!System.IO.Directory.Exists(dir)) return;
                string[] files = System.IO.Directory.GetFiles(dir, "*.png");
                Array.Sort(files, StringComparer.OrdinalIgnoreCase);
                for (int i = 0; i < files.Length; i++)
                {
                    string fn = System.IO.Path.GetFileName(files[i]);
                    bool known = false;
                    for (int j = 0; j < s.borderStyles.Count; j++)
                    {
                        if (s.borderStyles[j] != null && s.borderStyles[j].file == fn) { known = true; break; }
                    }
                    if (known) continue;
                    PadBorderStyle b = new PadBorderStyle();
                    b.name = System.IO.Path.GetFileNameWithoutExtension(fn);
                    b.file = fn;
                    // slices stay 0 = auto (a quarter of the shorter side, see PadRender.NineSlice)
                    string baseName = b.name;
                    int n = 2;
                    bool clash = true;
                    while (clash)
                    {
                        clash = false;
                        for (int j = 0; j < s.borderStyles.Count; j++)
                        {
                            if (s.borderStyles[j] != null && s.borderStyles[j].name == b.name) { clash = true; break; }
                        }
                        if (clash) b.name = baseName + " (" + (n++) + ")";
                    }
                    s.borderStyles.Add(b);
                    Console.WriteLine("[mobile] pad border style: " + b.name + " -> " + fn);
                }
            }
            catch (Exception e)
            {
                Console.WriteLine("[mobile] pad border scan: " + e.GetType().Name + ": " + e.Message);
            }
        }

        /// <summary>Registers every PNG in padcursors/ as a mouse sticker (imported by the launcher).</summary>
        public static void ScanCursors(PadSettings s)
        {
            try
            {
                if (s.cursorStyles == null) s.cursorStyles = new List<PadBorderStyle>();
                string dir = System.IO.Path.Combine(AppContext.BaseDirectory, "padcursors");
                if (!System.IO.Directory.Exists(dir)) return;
                string[] files = System.IO.Directory.GetFiles(dir, "*.png");
                Array.Sort(files, StringComparer.OrdinalIgnoreCase);
                for (int i = 0; i < files.Length; i++)
                {
                    string fn = System.IO.Path.GetFileName(files[i]);
                    bool known = false;
                    for (int j = 0; j < s.cursorStyles.Count; j++)
                    {
                        if (s.cursorStyles[j] != null && s.cursorStyles[j].file == fn) { known = true; break; }
                    }
                    if (known) continue;
                    PadBorderStyle b = new PadBorderStyle();
                    b.name = System.IO.Path.GetFileNameWithoutExtension(fn);
                    b.file = fn;
                    string baseName = b.name;
                    int n = 2;
                    bool clash = true;
                    while (clash)
                    {
                        clash = false;
                        for (int j = 0; j < s.cursorStyles.Count; j++)
                        {
                            if (s.cursorStyles[j] != null && s.cursorStyles[j].name == b.name) { clash = true; break; }
                        }
                        if (clash) b.name = baseName + " (" + (n++) + ")";
                    }
                    s.cursorStyles.Add(b);
                    Console.WriteLine("[mobile] pad cursor style: " + b.name + " -> " + fn);
                }
            }
            catch (Exception e)
            {
                Console.WriteLine("[mobile] pad cursor scan: " + e.GetType().Name + ": " + e.Message);
            }
        }

        public static void RefreshBorders()
        {
            try
            {
                if (St == null) Load();
                else { ScanBorders(St); ScanCursors(St); Save(); }
            }
            catch { }
        }

        public static void Save()
        {
            try
            {
                if (St == null) return;
                string path = FilePath;
                string text = System.Text.Json.JsonSerializer.Serialize(St, Opt);
                string tmp = path + ".tmp";
                System.IO.File.WriteAllText(tmp, text);
                if (System.IO.File.Exists(path)) System.IO.File.Delete(path);
                System.IO.File.Move(tmp, path);
            }
            catch (Exception e)
            {
                Console.WriteLine("[mobile] pad: settings not saved (" + e.GetType().Name + ": " + e.Message + ")");
            }
        }
    }
}
