// Ported from VirtualPad 1.3.0 (MIT) SettingsWindow.cs + built-in hosting window.
using System.Collections.Generic;
using UnityEngine;
using Verse;

namespace PortMobile
{
    /// <summary>The built-in "adjust pad" window: the mod's mod-settings page (speed / controls / layout tabs) in a
    /// window of its own, opened from the Virtual Keys row on the game's key bindings page.</summary>
    internal sealed class PadSettingsWindow : Window
    {
        public PadSettingsWindow()
        {
            layer = WindowLayer.Super;
            doCloseX = true;
            doCloseButton = false;
            draggable = true;
            resizeable = false;
            absorbInputAroundWindow = true;
            closeOnClickedOutside = false;
            closeOnCancel = false;
            closeOnAccept = false;
            forcePause = false;
            preventCameraMotion = false;
            focusWhenOpened = false;
            onlyOneOfTypeAllowed = true;
        }

        public override Vector2 InitialSize
        {
            get
            {
                return new Vector2(Mathf.Min(960f, Mathf.Max(320f, UI.screenWidth - 40f)), Mathf.Min(700f, Mathf.Max(240f, UI.screenHeight - 40f)));
            }
        }

        public override void DoWindowContents(Rect inRect)
        {
            SettingsWindow.Draw(inRect);
        }

        public override void PostClose()
        {
            PadStore.Save();
        }

        public static void Open()
        {
            if (Find.WindowStack == null) return;
            PadStore.RefreshBorders();
            SettingsWindow.ResetBatch();
            Find.WindowStack.Add(new PadSettingsWindow());
        }
    }

    public static class SettingsWindow
    {
        static int tab;          // 0 speeds, 1 controls, 2 layout
        static int sel;          // selected control index
        static bool pickingKey;
        static string keyBuf = "";
        static Vector2 scroll;

        /// <summary>选一个页签，下一次打开调整窗口时用（悬浮窗的「界面 / HUD 缩放」要直达「屏幕」页）。</summary>
        public static void SelectTab(int t)
        {
            tab = t;
            pickingKey = false;
            scroll = Vector2.zero;
        }

        static string bufSens, bufPan, bufBoost, bufZoom, bufCells, bufChip, bufChipX, bufChipY, bufSnap, bufScale, bufW, bufH, bufR, bufG, bufB, bufA, bufSides, bufKR, bufKG, bufKB, bufKA, bufBW, bufBR, bufBG, bufBB, bufBA, bufRot, bufChipW, bufChipH, bufChipA, bufTR, bufTG, bufTB, bufTA;
        static int bufScaleFor = -99;
        static string profileName = "";
        static string profileMsg;
        static float profileMsgAt = -10f;
        static bool msgBad = true;

        // 按键统一设置 (batch key settings): the values last shown, applied to every control on change.
        static float allScale = 1f, allAlpha = 1f;
        static int allStyle;
        static bool allRing;
        static bool batchInit;
        static string bufAllScale = "1.00", bufAllAlpha = "1.00";
        static string bufCursorSize, bufCursorX, bufCursorY;
        static string bufUiScale, bufHudG, bufHudM, bufHudR, bufHudA;

        static void Row(Listing_Standard list, string label, ref float value, ref string buffer,
            float min, float max, float step)
        {
            Rect r = list.GetRect(28f);
            Widgets.Label(new Rect(r.x, r.y + 4f, 150f, r.height), label);

            Rect minus = new Rect(r.x + 155f, r.y + 2f, 34f, 24f);
            if (Widgets.ButtonText(minus, "-"))
            {
                value = Mathf.Max(min, value - step);
                buffer = value.ToString("F2");
            }

            Rect slider = new Rect(r.x + 195f, r.y + 8f, Mathf.Max(80f, r.width - 195f - 34f - 86f - 34f - 18f), 16f);
            float beforeDrag = value;
            value = Widgets.HorizontalSlider(slider, value, min, max);
            // Keep the number box in sync while the slider is dragged, without
            // overwriting what the player is typing.
            if (Mathf.Abs(beforeDrag - value) > 0.00001f) buffer = value.ToString("F2");

            Rect field = new Rect(slider.xMax + 6f, r.y + 2f, 84f, 24f);
            Widgets.TextFieldNumeric(field, ref value, ref buffer, min, max);

            Rect plus = new Rect(field.xMax + 6f, r.y + 2f, 34f, 24f);
            if (Widgets.ButtonText(plus, "+"))
            {
                value = Mathf.Min(max, value + step);
                buffer = value.ToString("F2");
            }
        }

        static void TabButton(ref Rect r, int id, string label)
        {
            Rect b = new Rect(r.x, r.y, 110f, 28f);
            Color old = GUI.color;
            if (tab == id) GUI.color = new Color(0.55f, 0.8f, 1f);
            if (Widgets.ButtonText(b, label))
            {
                tab = id;
                pickingKey = false;
                scroll = Vector2.zero;
            }
            GUI.color = old;
            r.x += 116f;
        }

        // CheckboxLabeled puts the box at the far right of the given rect in this
        // build, so a full-width rect leaves the text and box far apart. Size the
        // rect to the text instead.
        static Rect CheckRect(Listing_Standard list, string label, float h)
        {
            Rect r = list.GetRect(h);
            float w = Text.CalcSize(label).x + 40f;
            r.width = Mathf.Min(r.width, w);
            return r;
        }

        static void Msg(string text, bool bad)
        {
            profileMsg = text;
            profileMsgAt = Time.realtimeSinceStartup;
            msgBad = bad;
        }

        public static void Draw(Rect inRect)
        {
            PadSettings s = PadStore.St;
            if (s == null) return;
            s.EnsureControls();

            if (bufSens == null) bufSens = s.sensitivity.ToString("F2");
            if (bufPan == null) bufPan = s.panFactor.ToString("F2");
            if (bufBoost == null) bufBoost = s.shiftBoost.ToString("F2");
            if (bufZoom == null) bufZoom = s.zoomSpeed.ToString("F2");
            if (bufCells == null) bufCells = s.panCells.ToString("F1");
            if (bufChip == null) bufChip = s.chipScale.ToString("F2");
            if (bufChipX == null) bufChipX = s.chipNX.ToString("F2");
            if (bufChipY == null) bufChipY = s.chipNY.ToString("F2");
            if (bufSnap == null) bufSnap = s.snapDist.ToString("F1");
            if (bufCursorSize == null) bufCursorSize = s.cursorSize.ToString("F0");
            if (bufCursorX == null) bufCursorX = s.cursorX.ToString("F0");
            if (bufCursorY == null) bufCursorY = s.cursorY.ToString("F0");

            // Header is laid out by hand: Listing_Standard.CurHeight is relative to
            // the listing rect in this build, which made the tabs overlap the body.
            float y = inRect.y;
            Text.Font = GameFont.Medium;
            Widgets.Label(new Rect(inRect.x, y, inRect.width, 30f), PadText.T("VPPadTitle") + " 1.3.0");
            Text.Font = GameFont.Small;
            y += 34f;

            Rect tabs = new Rect(inRect.x, y, 0f, 28f);
            TabButton(ref tabs, 0, PadText.T("VPTabSpeed"));
            TabButton(ref tabs, 1, PadText.T("VPTabCtrl"));
            TabButton(ref tabs, 2, PadText.T("VPTabLayout"));
            TabButton(ref tabs, 3, PadText.T("VPTabScreen"));
            y += 34f;

            // Scrollable body: the control list can grow past the pane.
            float top = y;
            float h = Mathf.Max(120f, inRect.yMax - top - 4f);
            Rect outer = new Rect(inRect.x, top, inRect.width, h);
            float vh = tab == 0 ? 360f : (tab == 1 ? 1500f : (tab == 2 ? 1800f : 440f));
            Rect view = new Rect(0f, 0f, Mathf.Max(120f, inRect.width - 20f), vh);

            Widgets.BeginScrollView(outer, ref scroll, view);

            Listing_Standard list = new Listing_Standard();
            list.Begin(view);
            if (tab == 0) DrawSpeeds(list, s);
            else if (tab == 1) DrawControls(list, s);
            else if (tab == 2) DrawLayout(list, s);
            else DrawScreen(list, s);
            list.End();

            Widgets.EndScrollView();
        }

        /// <summary>界面缩放 and the HUD zones from inside the game (immediate; the launcher edits the same files).</summary>
        static void DrawScreen(Listing_Standard list, PadSettings s)
        {
            if (bufUiScale == null) bufUiScale = UiScale.Value.ToString("F2");
            if (bufHudG == null) bufHudG = HudZones.Global.ToString("F2");
            if (bufHudM == null) bufHudM = HudZones.Main.ToString("F2");
            if (bufHudR == null) bufHudR = HudZones.Res.ToString("F2");
            if (bufHudA == null) bufHudA = HudZones.Arch.ToString("F2");

            float ui = UiScale.Value;
            Row(list, PadText.T("VPUiScale"), ref ui, ref bufUiScale, 0.5f, 3f, 0.05f);
            if (Mathf.Abs(ui - UiScale.Value) > 0.0001f)
            {
                UiScale.Set(ui);
            }
            float g = HudZones.Global;
            Row(list, PadText.T("VPHudGlobal"), ref g, ref bufHudG, 0.5f, 1.5f, 0.05f);
            if (Mathf.Abs(g - HudZones.Global) > 0.0001f)
            {
                HudZones.Set("hudGlobal", g);
            }
            float m = HudZones.Main;
            Row(list, PadText.T("VPHudMain"), ref m, ref bufHudM, 0.5f, 1.5f, 0.05f);
            if (Mathf.Abs(m - HudZones.Main) > 0.0001f)
            {
                HudZones.Set("hudMain", m);
            }
            float r2 = HudZones.Res;
            Row(list, PadText.T("VPHudRes"), ref r2, ref bufHudR, 0.5f, 1.5f, 0.05f);
            if (Mathf.Abs(r2 - HudZones.Res) > 0.0001f)
            {
                HudZones.Set("hudRes", r2);
            }
            float ar = HudZones.Arch;
            Row(list, PadText.T("VPHudArch"), ref ar, ref bufHudA, 0.5f, 1.5f, 0.05f);
            if (Mathf.Abs(ar - HudZones.Arch) > 0.0001f)
            {
                HudZones.Set("hudArch", ar);
            }
            bool sync = HudZones.Sync;
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPHudSync"), 24f), PadText.T("VPHudSync"), ref sync);
            if (sync != HudZones.Sync)
            {
                HudZones.SetSync(sync);
            }
            Rect rst = list.GetRect(30f);
            if (Widgets.ButtonText(new Rect(rst.x, rst.y + 2f, 360f, 26f), PadText.T("VPResetDefaults")))
            {
                HudZones.Set("hudGlobal", 1f);
                HudZones.Set("hudMain", 1f);
                HudZones.Set("hudRes", 1f);
                HudZones.Set("hudArch", 1f);
                HudZones.SetSync(false);
                bufHudG = null;
                bufHudM = null;
                bufHudR = null;
                bufHudA = null;
            }
            list.Label(PadText.T("VPScreenNote"));
        }

        static void DrawSpeeds(Listing_Standard list, PadSettings s)
        {
            Row(list, PadText.T("VPSens"), ref s.sensitivity, ref bufSens, 0.3f, 3f, 0.05f);
            Row(list, PadText.T("VPShift"), ref s.shiftBoost, ref bufBoost, 1f, 4f, 0.1f);

            string[] modeNames = { PadText.T("VPPanMode0"), PadText.T("VPPanMode1"), PadText.T("VPPanMode2"), PadText.T("VPPanMode3") };
            if (s.panMode < 0 || s.panMode > 3) s.panMode = 3;
            Rect mr = list.GetRect(30f);
            if (Widgets.ButtonText(new Rect(mr.x, mr.y + 2f, 360f, 26f),
                PadText.T("VPPanMode") + ": " + modeNames[s.panMode]))
                s.panMode = (s.panMode + 1) % 4;

            Row(list, PadText.T("VPPan"), ref s.panFactor, ref bufPan, 0.2f, 4f, 0.1f);
            Row(list, PadText.T("VPPanCells"), ref s.panCells, ref bufCells, 1f, 360f, 1f);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPWorldProp"), 24f), PadText.T("VPWorldProp"), ref s.worldProportional);
            Row(list, PadText.T("VPZoom"), ref s.zoomSpeed, ref bufZoom, 0.2f, 3f, 0.05f);

            list.Gap(10f);
            Rect b = list.GetRect(30f);
            if (Widgets.ButtonText(new Rect(b.x, b.y, 140f, 28f), PadText.T("VPReset")))
            {
                s.sensitivity = 1.15f;
                s.panFactor = 1.8f;
                s.shiftBoost = 2f;
                s.zoomSpeed = 1f;
                bufSens = "1.15"; bufPan = "1.80"; bufBoost = "2.00"; bufZoom = "1.00";
            }

            list.Gap(10f);
            list.Label(PadText.T("VPNote"));
        }

        static void DrawControls(Listing_Standard list, PadSettings s)
        {
            List<PadControl> cs = s.controls;
            if (sel >= cs.Count) sel = cs.Count - 1;
            if (sel < 0) sel = 0;

            // Status chip size stays at the top so it can never be pushed out of view.
            Row(list, PadText.T("VPChipSize"), ref s.chipScale, ref bufChip, 0.6f, 2.2f, 0.05f);
            Row(list, PadText.T("VPFieldX"), ref s.chipNX, ref bufChipX, 0f, 1f, 0.01f);
            Row(list, PadText.T("VPFieldY"), ref s.chipNY, ref bufChipY, 0f, 1f, 0.01f);
            Row(list, PadText.T("VPChipW"), ref s.chipW, ref bufChipW, 0.3f, 3f, 0.05f);
            Row(list, PadText.T("VPChipH"), ref s.chipH, ref bufChipH, 0.3f, 3f, 0.05f);
            Row(list, PadText.T("VPChipAlpha"), ref s.chipAlpha, ref bufChipA, 0f, 1f, 0.05f);

            Rect tcr2 = list.GetRect(28f);
            if (Widgets.ButtonText(new Rect(tcr2.x, tcr2.y + 2f, 230f, 24f),
                PadText.T("VPTextColor") + ": " + PadText.T("VPTint" + (s.textTint < 0 || s.textTint > 7 ? 6 : s.textTint))))
                s.textTint = (s.textTint + 1) % 8;
            {
                bool wasTextCustom = s.textCustom;
                Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPTextCustom"), 24f), PadText.T("VPTextCustom"), ref s.textCustom);
                if (!wasTextCustom && s.textCustom)
                {
                    Color tc2 = PadPalette.Palette[Mathf.Clamp(s.textTint, 0, PadPalette.Palette.Length - 1)];
                    s.tcr = tc2.r * 255f; s.tcg = tc2.g * 255f; s.tcb = tc2.b * 255f; s.tca = 255f;
                    bufTR = s.tcr.ToString("F0"); bufTG = s.tcg.ToString("F0");
                    bufTB = s.tcb.ToString("F0"); bufTA = "255";
                }
            }
            if (s.textCustom)
            {
                Row(list, PadText.T("VPRed"), ref s.tcr, ref bufTR, 0f, 255f, 1f);
                Row(list, PadText.T("VPGreen"), ref s.tcg, ref bufTG, 0f, 255f, 1f);
                Row(list, PadText.T("VPBlue"), ref s.tcb, ref bufTB, 0f, 255f, 1f);
                Row(list, PadText.T("VPAlpha"), ref s.tca, ref bufTA, 0f, 255f, 1f);
            }
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPFixedSize"), 24f), PadText.T("VPFixedSize"), ref s.fixedSize);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPJoyRound"), 24f), PadText.T("VPJoyRound"), ref s.joyRound);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPTapClick"), 24f), PadText.T("VPTapClick"), ref s.tapClicks);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPPinch"), 24f), PadText.T("VPPinch"), ref s.pinchZoom);
            if (s.pinchZoom)
                Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPPinchPhoto"), 24f), PadText.T("VPPinchPhoto"), ref s.pinchPhoto);

            // 按键统一设置: every control's size, shape, default ring and opacity in one place.
            list.Gap(6f);
            list.Label(PadText.T("VPKeyBatch"));
            list.Label(PadText.T("VPBatchNote"));
            if (!batchInit)
            {
                batchInit = true;
                PadControl b0 = cs.Count > 0 ? cs[sel] : null;
                allScale = b0 != null ? b0.scale : 1f;
                allStyle = b0 != null ? b0.style : 0;
                allRing = b0 != null && b0.borderOn;
                allAlpha = b0 != null ? b0.alpha : 1f;
                bufAllScale = allScale.ToString("F2");
                bufAllAlpha = allAlpha.ToString("F2");
            }
            {
                float before = allScale;
                Row(list, PadText.T("VPControlSize"), ref allScale, ref bufAllScale, 0.5f, 2.4f, 0.05f);
                if (Mathf.Abs(allScale - before) > 0.0001f) SetAll(0, allScale, 0, false, 0f);
            }
            {
                Rect r = list.GetRect(28f);
                if (Widgets.ButtonText(new Rect(r.x, r.y + 2f, 240f, 24f),
                    PadText.T("VPStyle") + ": " + PadText.T("VPStyle" + (allStyle < 0 || allStyle > 3 ? 0 : allStyle))))
                {
                    allStyle = (allStyle + 1) % 4;
                    SetAll(1, 0f, allStyle, false, 0f);
                }
            }
            {
                Rect r = list.GetRect(26f);
                string label = PadText.T("VPDefaultRing");
                r.width = Mathf.Min(r.width, Text.CalcSize(label).x + 40f);
                bool before = allRing;
                Widgets.CheckboxLabeled(r, label, ref allRing);
                if (allRing != before) SetAll(3, 0f, 0, allRing, 0f);
            }
            {
                float before = allAlpha;
                Row(list, PadText.T("VPAlpha"), ref allAlpha, ref bufAllAlpha, 0f, 1f, 0.05f);
                if (Mathf.Abs(allAlpha - before) > 0.0001f) SetAll(2, 0f, 0, false, allAlpha);
            }

            list.Gap(8f);
            list.Label(PadText.T("VPControls"));

            // Compact grid: 4 per row, selected one highlighted.
            for (int i = 0; i < cs.Count; i += 4)
            {
                Rect r = list.GetRect(28f);
                for (int k = 0; k < 4 && i + k < cs.Count; k++)
                {
                    int idx = i + k;
                    PadControl c = cs[idx];
                    Rect b = new Rect(r.x + k * 170f, r.y, 162f, 26f);
                    if (idx == sel) Widgets.DrawBoxSolid(b, new Color(0.25f, 0.5f, 0.9f, 0.45f));
                    if (Widgets.ButtonText(b, (idx + 1) + ". " + (c == null ? "?" : c.ListText) + (c != null && c.batchExcluded ? " [×]" : "")))
                    {
                        sel = idx;
                        pickingKey = false;
                        bufScaleFor = -99;
                    }
                }
            }

            Rect add = list.GetRect(28f);
            if (Widgets.ButtonText(new Rect(add.x, add.y, 140f, 26f), PadText.T("VPAddKey")))
            {
                s.AddKeyControl();
                sel = s.controls.Count - 1;
                pickingKey = true;
                bufScaleFor = -99;
            }
            if (Widgets.ButtonText(new Rect(add.x + 146f, add.y, 140f, 26f), PadText.T("VPAddDpad")))
            {
                s.AddDpadControl();
                sel = s.controls.Count - 1;
                pickingKey = false;
                bufScaleFor = -99;
            }

            if (cs.Count == 0) return;
            PadControl cur = cs[sel];
            if (cur == null) return;

            list.Gap(4f);

            Rect nr = list.GetRect(28f);
            Widgets.Label(new Rect(nr.x, nr.y + 4f, 110f, 24f), PadText.T("VPName"));
            cur.label = Widgets.TextField(new Rect(nr.x + 115f, nr.y + 2f, 200f, 24f), cur.label);
            Widgets.Label(new Rect(nr.x + 325f, nr.y + 4f, 200f, 24f), cur.KindName);

            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPBatchExclude"), 24f), PadText.T("VPBatchExclude"), ref cur.batchExcluded);

            Rect lr = list.GetRect(28f);
            if (Widgets.ButtonText(new Rect(lr.x, lr.y + 2f, 170f, 24f),
                PadText.T("VPStyle") + ": " + PadText.T("VPStyle" + (cur.style < 0 || cur.style > 3 ? 0 : cur.style))))
                cur.style = (cur.style + 1) % 4;
            if (Widgets.ButtonText(new Rect(lr.x + 176f, lr.y + 2f, 170f, 24f),
                PadText.T("VPTint") + ": " + PadText.T("VPTint" + (cur.tint < 0 || cur.tint > 7 ? 0 : cur.tint))))
                cur.tint = (cur.tint + 1) % 8;

            {
                bool wasCustom = cur.customColor;
                Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPCustomColor"), 24f), PadText.T("VPCustomColor"), ref cur.customColor);
                if (!wasCustom && cur.customColor)
                {
                    int i = cur.tint < 0 || cur.tint >= PadPalette.Palette.Length ? 0 : cur.tint;
                    Color pc = PadPalette.Palette[i];
                    cur.cr = pc.r * 255f; cur.cg = pc.g * 255f; cur.cb = pc.b * 255f; cur.ca = pc.a * 255f;
                    bufR = cur.cr.ToString("F0"); bufG = cur.cg.ToString("F0");
                    bufB = cur.cb.ToString("F0"); bufA = cur.ca.ToString("F0");
                }
            }
            if (cur.IsStick || cur.IsDpad)
            {
                Rect kr2 = list.GetRect(28f);
                if (Widgets.ButtonText(new Rect(kr2.x, kr2.y + 2f, 230f, 24f),
                    PadText.T("VPKnobColor") + ": " + PadText.T("VPTint" + (cur.knobTint < 0 || cur.knobTint > 7 ? 0 : cur.knobTint))))
                    cur.knobTint = (cur.knobTint + 1) % 8;
                {
                    bool wasKnobCustom = cur.knobCustom;
                    Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPKnobCustom"), 24f), PadText.T("VPKnobCustom"), ref cur.knobCustom);
                    if (!wasKnobCustom && cur.knobCustom)
                    {
                        int ki = cur.knobTint < 0 || cur.knobTint >= PadPalette.Palette.Length ? 0 : cur.knobTint;
                        Color kc = PadPalette.Palette[ki];
                        cur.kcr = kc.r * 255f; cur.kcg = kc.g * 255f; cur.kcb = kc.b * 255f; cur.kca = kc.a * 255f;
                        bufKR = cur.kcr.ToString("F0"); bufKG = cur.kcg.ToString("F0");
                        bufKB = cur.kcb.ToString("F0"); bufKA = cur.kca.ToString("F0");
                    }
                }
                if (cur.knobCustom)
                {
                    Row(list, PadText.T("VPRed"), ref cur.kcr, ref bufKR, 0f, 255f, 1f);
                    Row(list, PadText.T("VPGreen"), ref cur.kcg, ref bufKG, 0f, 255f, 1f);
                    Row(list, PadText.T("VPBlue"), ref cur.kcb, ref bufKB, 0f, 255f, 1f);
                    Row(list, PadText.T("VPAlpha"), ref cur.kca, ref bufKA, 0f, 255f, 1f);
                }
            }

            if (cur.style == 3)
            {
                Row(list, PadText.T("VPSides"), ref cur.sides, ref bufSides, 3f, 8f, 1f);
                Row(list, PadText.T("VPRotation"), ref cur.rot, ref bufRot, 0f, 360f, 5f);
            }

            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPBorder"), 24f), PadText.T("VPBorder"), ref cur.borderOn);
            if (cur.borderOn)
            {
                Row(list, PadText.T("VPBorderW"), ref cur.borderW, ref bufBW, 1f, 10f, 1f);
                Row(list, PadText.T("VPRed"), ref cur.borderR, ref bufBR, 0f, 255f, 1f);
                Row(list, PadText.T("VPGreen"), ref cur.borderG, ref bufBG, 0f, 255f, 1f);
                Row(list, PadText.T("VPBlue"), ref cur.borderB, ref bufBB, 0f, 255f, 1f);
                Row(list, PadText.T("VPAlpha"), ref cur.borderA, ref bufBA, 0f, 255f, 1f);
            }

            // Per-key custom border (PNG frame): follow the global setting, none, or a named style.
            {
                Rect pk = list.GetRect(28f);
                string bm = cur.borderMode == 2
                    ? (string.IsNullOrEmpty(cur.borderStyle) ? PadText.T("VPBorderPick") : cur.borderStyle)
                    : (cur.borderMode == 1 ? PadText.T("VPBorderNo") : PadText.T("VPBorderFollow"));
                if (Widgets.ButtonText(new Rect(pk.x, pk.y + 2f, 300f, 24f), PadText.T("VPBorderPerKey") + ": " + bm))
                {
                    int count = s.borderStyles == null ? 0 : s.borderStyles.Count;
                    if (cur.borderMode == 0)
                    {
                        cur.borderMode = 1;
                        cur.borderStyle = "";
                    }
                    else if (cur.borderMode == 1)
                    {
                        if (count > 0) { cur.borderMode = 2; cur.borderStyle = s.borderStyles[0].name; }
                        else { cur.borderMode = 0; cur.borderStyle = ""; }
                    }
                    else
                    {
                        int idx = StyleIndex(s, cur.borderStyle) + 1;
                        if (idx >= count) { cur.borderMode = 0; cur.borderStyle = ""; }
                        else { cur.borderStyle = s.borderStyles[idx].name; }
                    }
                }
            }

            if (cur.customColor)
            {
                Row(list, PadText.T("VPRed"), ref cur.cr, ref bufR, 0f, 255f, 1f);
                Row(list, PadText.T("VPGreen"), ref cur.cg, ref bufG, 0f, 255f, 1f);
                Row(list, PadText.T("VPBlue"), ref cur.cb, ref bufB, 0f, 255f, 1f);
                Row(list, PadText.T("VPAlpha"), ref cur.ca, ref bufA, 0f, 255f, 1f);
            }

            if (bufScaleFor != sel) { bufScale = cur.scale.ToString("F2"); bufScaleFor = sel; }
            Row(list, PadText.T("VPControlSize"), ref cur.scale, ref bufScale, 0.5f, 2.4f, 0.05f);
            if (!cur.IsStick && !cur.IsDpad)
            {
                Row(list, PadText.T("VPWidth"), ref cur.wScale, ref bufW, 0.4f, 3f, 0.05f);
                Row(list, PadText.T("VPHeight"), ref cur.hScale, ref bufH, 0.4f, 3f, 0.05f);
            }

            if (cur.IsKey)
            {
                Rect kr = list.GetRect(28f);
                Widgets.Label(new Rect(kr.x, kr.y + 4f, 60f, 24f), PadText.T("VPKey"));
                Widgets.Label(new Rect(kr.x + 65f, kr.y + 4f, 140f, 24f), cur.keyName);
                if (Widgets.ButtonText(new Rect(kr.x + 210f, kr.y + 2f, 90f, 24f), PadText.T("VPChangeKey")))
                    pickingKey = !pickingKey;

                if (pickingKey)
                {
                    // A real keyboard layout: the 26 letters in QWERTY rows, the digits, then the keys a hotkey needs.
                    for (int rowIdx = 0; rowIdx < Keymap.KeyboardRows.Length; rowIdx++)
                    {
                        string row = Keymap.KeyboardRows[rowIdx];
                        Rect r = list.GetRect(26f);
                        float bw = Mathf.Min(112f, (r.width - 4f) / 10f);
                        for (int k = 0; k < row.Length; k++)
                        {
                            string name = row.Substring(k, 1);
                            if (Widgets.ButtonText(new Rect(r.x + k * bw, r.y, bw - 4f, 24f), name))
                            {
                                cur.keyName = name;
                                pickingKey = false;
                            }
                        }
                    }
                    {
                        Rect r = list.GetRect(26f);
                        float bw = Mathf.Min(112f, (r.width - 4f) / 10f);
                        for (int k = 0; k < Keymap.KeyboardDigits.Length; k++)
                        {
                            string name = Keymap.KeyboardDigits[k];
                            if (Widgets.ButtonText(new Rect(r.x + k * bw, r.y, bw - 4f, 24f), name.Substring(5)))
                            {
                                cur.keyName = name;
                                pickingKey = false;
                            }
                        }
                    }
                    for (int i = 0; i < Keymap.KeyboardOthers.Length; i += 6)
                    {
                        Rect r = list.GetRect(26f);
                        for (int k = 0; k < 6 && i + k < Keymap.KeyboardOthers.Length; k++)
                        {
                            string name = Keymap.KeyboardOthers[i + k];
                            if (Widgets.ButtonText(new Rect(r.x + k * 120f, r.y, 112f, 24f), Keymap.ShortName(name)))
                            {
                                cur.keyName = name;
                                pickingKey = false;
                            }
                        }
                    }

                    Rect ar = list.GetRect(28f);
                    keyBuf = Widgets.TextField(new Rect(ar.x, ar.y + 2f, 180f, 24f), keyBuf);
                    if (Widgets.ButtonText(new Rect(ar.x + 186f, ar.y + 2f, 80f, 24f), PadText.T("VPKeyApply")))
                    {
                        if (Keymap.Valid(keyBuf)) { cur.keyName = keyBuf.Trim(); pickingKey = false; }
                        else Msg(PadText.T("VPKeyInvalid"), true);
                    }
                }

                Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPTapKey"), 24f), PadText.T("VPTapKey"), ref cur.tap);
            }

            list.Gap(4f);
            Rect br = list.GetRect(30f);
            if (Widgets.ButtonText(new Rect(br.x, br.y, 140f, 28f), PadText.T("VPRestore")))
            {
                cur.RestoreDefaults();
                bufScaleFor = -99;
            }
            if (!cur.IsStick && !cur.IsDpad)
            {
                if (Widgets.ButtonText(new Rect(br.x + 146f, br.y, 140f, 28f), PadText.T("VPRemove")))
                {
                    s.RemoveControl(sel);
                    if (sel >= s.controls.Count) sel = s.controls.Count - 1;
                    if (sel < 0) sel = 0;
                    pickingKey = false;
                    bufScaleFor = -99;
                }
            }
            else
            {
                Widgets.Label(new Rect(br.x + 146f, br.y + 6f, 220f, 24f), PadText.T("VPStickLocked"));
            }

            if (!string.IsNullOrEmpty(profileMsg) && Time.realtimeSinceStartup - profileMsgAt < 4f)
            {
                Rect mr = list.GetRect(20f);
                Color old = GUI.color;
                GUI.color = msgBad ? new Color(1f, 0.45f, 0.35f) : new Color(0.6f, 1f, 0.6f);
                Widgets.Label(mr, profileMsg);
                GUI.color = old;
            }
        }

        internal static void ResetBatch()
        {
            batchInit = false;
        }

        /// <summary>按键统一设置: apply one property to every control (0 scale, 1 style, 2 opacity, 3 default ring).</summary>
        static void SetAll(int what, float scale, int style, bool ring, float alpha)
        {
            PadSettings s = PadStore.St;
            if (s == null || s.controls == null) return;
            for (int i = 0; i < s.controls.Count; i++)
            {
                PadControl c = s.controls[i];
                if (c == null) continue;
                if (c.batchExcluded) continue;
                if (what == 0) c.scale = scale;
                else if (what == 1) c.style = style;
                else if (what == 2) c.alpha = alpha;
                else c.borderOn = ring;
            }
            if (what == 0) bufScaleFor = -99;
        }

        static int StyleIndex(PadSettings s, string name)
        {
            if (s == null || s.borderStyles == null) return -1;
            for (int i = 0; i < s.borderStyles.Count; i++)
            {
                if (s.borderStyles[i] != null && s.borderStyles[i].name == name) return i;
            }
            return -1;
        }

        /// <summary>统一设置: set the custom border mode (0 follow, 1 none, 2 style) on every control at once.</summary>
        static void SetAllBorder(PadSettings s, int mode, string style)
        {
            if (s == null || s.controls == null) return;
            for (int i = 0; i < s.controls.Count; i++)
            {
                PadControl c = s.controls[i];
                if (c == null) continue;
                if (c.batchExcluded) continue;
                c.borderMode = mode;
                c.borderStyle = mode == 2 ? style : "";
            }
        }

        static void DrawLayout(Listing_Standard list, PadSettings s)
        {
            list.Gap(2f);

            // ---- custom border (PNG nine-slice frames imported outside the game; see PadRender.NineSlice) ----
            list.Label(PadText.T("VPBorderSection") + " (" + PadText.T("VPBorderGlobal") + ")");
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPBorderUse"), 24f), PadText.T("VPBorderUse"), ref s.useCustomBorder);
            list.Label(PadText.T("VPBorderHint"));
            if (s.borderStyles == null || s.borderStyles.Count == 0)
            {
                list.Label(PadText.T("VPBorderNone"));
            }
            else
            {
                for (int i = 0; i < s.borderStyles.Count; i++)
                {
                    PadBorderStyle bs = s.borderStyles[i];
                    if (bs == null) continue;
                    Rect r = list.GetRect(28f);
                    Color old = GUI.color;
                    if (s.borderStyle == bs.name) GUI.color = new Color(0.55f, 0.8f, 1f);
                    if (Widgets.ButtonText(new Rect(r.x, r.y, 240f, 26f), bs.name))
                    {
                        s.borderStyle = bs.name;
                    }
                    GUI.color = old;
                    PadRender.Thumb(new Rect(r.x + 250f, r.y + 1f, 26f, 26f), bs, false);
                    if (s.borderStyle == bs.name)
                    {
                        Widgets.Label(new Rect(r.x + 282f, r.y + 4f, 120f, 22f), PadText.T("VPBorderSelected"));
                    }
                }
            }
            list.Gap(8f);

            // 统一设置: apply to every key at once (which keys use a border / which style).
            list.Label(PadText.T("VPBorderBatch"));
            Rect bs1 = list.GetRect(28f);
            if (Widgets.ButtonText(new Rect(bs1.x, bs1.y + 2f, 190f, 24f), PadText.T("VPBorderAllFollow")))
            {
                SetAllBorder(s, 0, "");
                Msg(PadText.T("VPBorderBatchDone"), false);
            }
            if (Widgets.ButtonText(new Rect(bs1.x + 196f, bs1.y + 2f, 190f, 24f), PadText.T("VPBorderAllOn")))
            {
                s.useCustomBorder = true;
                SetAllBorder(s, 0, "");
                Msg(PadText.T("VPBorderBatchDone"), false);
            }
            Rect bs2 = list.GetRect(28f);
            if (Widgets.ButtonText(new Rect(bs2.x, bs2.y + 2f, 190f, 24f), PadText.T("VPBorderAllOff")))
            {
                SetAllBorder(s, 1, "");
                Msg(PadText.T("VPBorderBatchDone"), false);
            }
            if (s.borderStyles != null)
            {
                for (int i = 0; i < s.borderStyles.Count; i++)
                {
                    PadBorderStyle bs = s.borderStyles[i];
                    if (bs == null) continue;
                    Rect r = list.GetRect(28f);
                    if (Widgets.ButtonText(new Rect(r.x, r.y + 2f, 300f, 24f), PadText.T("VPBorderAllStyle") + " " + bs.name))
                    {
                        s.useCustomBorder = true;
                        s.borderStyle = bs.name;
                        SetAllBorder(s, 2, bs.name);
                        Msg(PadText.T("VPBorderBatchDone") + " (" + bs.name + ")", false);
                    }
                    PadRender.Thumb(new Rect(r.x + 306f, r.y + 1f, 26f, 26f), bs, false);
                }
            }
            {
                Rect r = list.GetRect(28f);
                string shown = string.IsNullOrEmpty(s.chipBorderStyle) ? PadText.T("VPBorderNo") : s.chipBorderStyle;
                if (Widgets.ButtonText(new Rect(r.x, r.y + 2f, 300f, 24f), PadText.T("VPChipBorder") + ": " + shown))
                {
                    int n = s.borderStyles == null ? 0 : s.borderStyles.Count;
                    if (n == 0) s.chipBorderStyle = "";
                    else if (string.IsNullOrEmpty(s.chipBorderStyle)) s.chipBorderStyle = s.borderStyles[0].name;
                    else
                    {
                        int idx = StyleIndex(s, s.chipBorderStyle) + 1;
                        s.chipBorderStyle = idx >= n ? "" : s.borderStyles[idx].name;
                    }
                }
                PadRender.Thumb(new Rect(r.x + 306f, r.y + 1f, 26f, 26f), PadRender.FindBorderByName(s, s.chipBorderStyle), false);
            }
            list.Gap(8f);

            // 鼠标贴纸: a PNG drawn at the cursor, with an XY offset to line its hotspot up with the click point.
            list.Label(PadText.T("VPCursorSection"));
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPCursorUse"), 24f), PadText.T("VPCursorUse"), ref s.useCursor);
            if (s.cursorStyles == null || s.cursorStyles.Count == 0)
            {
                list.Label(PadText.T("VPCursorNone"));
            }
            else
            {
                for (int i = 0; i < s.cursorStyles.Count; i++)
                {
                    PadBorderStyle cs = s.cursorStyles[i];
                    if (cs == null) continue;
                    Rect r = list.GetRect(28f);
                    Color old = GUI.color;
                    if (s.cursorStyle == cs.name) GUI.color = new Color(0.55f, 0.8f, 1f);
                    if (Widgets.ButtonText(new Rect(r.x, r.y, 240f, 26f), cs.name)) s.cursorStyle = cs.name;
                    GUI.color = old;
                    PadRender.Thumb(new Rect(r.x + 250f, r.y + 1f, 26f, 26f), cs, true);
                    if (s.cursorStyle == cs.name) Widgets.Label(new Rect(r.x + 282f, r.y + 4f, 120f, 22f), PadText.T("VPBorderSelected"));
                }
            }
            Row(list, PadText.T("VPCursorSize"), ref s.cursorSize, ref bufCursorSize, 16f, 160f, 4f);
            Row(list, PadText.T("VPCursorX"), ref s.cursorX, ref bufCursorX, -200f, 200f, 2f);
            Row(list, PadText.T("VPCursorY"), ref s.cursorY, ref bufCursorY, -200f, 200f, 2f);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPCursorMouse"), 24f), PadText.T("VPCursorMouse"), ref s.cursorOnMouse);
            list.Gap(8f);

            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPAlign"), 26f), PadText.T("VPAlign"), ref s.snap);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPSnapCenter"), 24f), PadText.T("VPSnapCenter"), ref s.snapCenter);
            Widgets.CheckboxLabeled(CheckRect(list, PadText.T("VPSnapEdges"), 24f), PadText.T("VPSnapEdges"), ref s.snapEdges);
            Row(list, PadText.T("VPAlignDist"), ref s.snapDist, ref bufSnap, 0f, 40f, 1f);

            list.Gap(8f);
            Rect io = list.GetRect(30f);
            if (Widgets.ButtonText(new Rect(io.x, io.y, 200f, 28f), PadText.T("VPExportLayout")))
            {
                GUIUtility.systemCopyBuffer = LayoutIO.Export(s);
                Msg(PadText.T("VPExported"), false);
            }
            if (Widgets.ButtonText(new Rect(io.x + 206f, io.y, 200f, 28f), PadText.T("VPImportLayout")))
            {
                string msg;
                if (LayoutIO.Import(GUIUtility.systemCopyBuffer, s, out msg)) Msg(PadText.T("VPImported"), false);
                else Msg(PadText.T("VPImportFail") + " " + msg, true);
            }

            list.Gap(8f);
            Rect buttons = list.GetRect(30f);
            if (Widgets.ButtonText(new Rect(buttons.x, buttons.y, 130f, 28f), PadText.T("VPResetLayout")))
            {
                s.ResetLayout();
                sel = 0;
                bufScaleFor = -99;
            }
            if (Widgets.ButtonText(new Rect(buttons.x + 138f, buttons.y, 150f, 28f),
                PadText.T(Pad.Editing ? "VPEndEdit" : "VPEdit")))
            {
                if (Pad.Editing) Pad.EndEdit();
                else Pad.BeginEdit();
            }

            // Key presets: one tap swaps the whole control list.
            list.Gap(10f);
            list.Label(PadText.T("VPPresets"));
            Preset[] pre = Presets.All;
            for (int i = 0; i < pre.Length; i++)
            {
                Rect r = list.GetRect(30f);
                if (Widgets.ButtonText(new Rect(r.x, r.y, 260f, 26f), pre[i].Name))
                {
                    Presets.Apply(pre[i], s);
                    sel = 0;
                    bufScaleFor = -99;
                    Msg(PadText.T("VPPresetLoaded"), false);
                }
            }

            if (!string.IsNullOrEmpty(profileMsg) && Time.realtimeSinceStartup - profileMsgAt < 4f)
            {
                Rect mr = list.GetRect(20f);
                Color old = GUI.color;
                GUI.color = msgBad ? new Color(1f, 0.45f, 0.35f) : new Color(0.6f, 1f, 0.6f);
                Widgets.Label(mr, profileMsg);
                GUI.color = old;
            }

            list.Gap(8f);
            list.Label(PadText.T("VPProfiles"));

            Rect pr = list.GetRect(28f);
            Widgets.Label(new Rect(pr.x, pr.y + 4f, 150f, 24f), PadText.T("VPProfileName"));
            profileName = Widgets.TextField(new Rect(pr.x + 155f, pr.y + 2f, 180f, 24f), profileName);
            if (Widgets.ButtonText(new Rect(pr.x + 345f, pr.y + 2f, 150f, 24f), PadText.T("VPSaveLayout")))
            {
                if (string.IsNullOrEmpty(profileName)) profileName = "Layout";
                bool exists = false;
                for (int i = 0; i < s.profiles.Count; i++)
                {
                    if (s.profiles[i] != null && s.profiles[i].name == profileName) { exists = true; break; }
                }
                if (exists) Msg(PadText.T("VPNameExists"), true);
                else
                {
                    s.CaptureLayout(profileName);
                    Msg(PadText.T("VPLayoutSaved"), false);
                }
            }

            LayoutProfile toDelete = null;
            for (int i = 0; i < s.profiles.Count && i < 6; i++)
            {
                LayoutProfile p = s.profiles[i];
                if (p == null) continue;
                Rect r = list.GetRect(26f);
                Widgets.Label(new Rect(r.x, r.y + 4f, 160f, 22f), p.name);
                if (Widgets.ButtonText(new Rect(r.x + 170f, r.y + 1f, 90f, 24f), PadText.T("VPLoad")))
                {
                    s.ApplyLayout(p);
                    sel = 0;
                    bufScaleFor = -99;
                    Msg(PadText.T("VPPresetLoaded"), false);
                }
                if (Widgets.ButtonText(new Rect(r.x + 266f, r.y + 1f, 90f, 24f), PadText.T("VPDelete")))
                    toDelete = p;
            }
            if (toDelete != null) s.profiles.Remove(toDelete);
        }
    }
}
