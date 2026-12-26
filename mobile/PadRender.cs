using System;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// Draws the built-in pad in one full-screen window at WindowLayer.Super, in interface units, so the pad is drawn
	/// above every game window and no window origin has to be guessed. The look (shapes, borders, colours, palette,
	/// cursor) is ported from the VirtualPad mod's Overlay.cs; the window glue (window size, input passthrough, chip
	/// states) is the one proven by PortMobile (see HANDOFF.md).
	/// </summary>
	internal static class PadRender
	{
		private static bool ready, warnedUnsafe;

		// A game window's content is drawn in a group contracted by Window.Margin (18 units) on every side, and that
		// group is also what clips the drawing. The pad's window is made bigger than the screen by the margin on every
		// side so its content group covers the whole screen and the content's coordinates are the interface's.
		private static float contentMargin = 18f;
		private static Vector2 contentOffset = Vector2.zero;

		private static void ReadContentOffset()
		{
			try
			{
				PropertyInfo p = typeof(Window).GetProperty("Margin", BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic);
				if (p != null && window != null)
				{
					contentMargin = (float)p.GetValue(window, null);
				}
			}
			catch (Exception)
			{
			}
			contentOffset = window != null ? window.windowRect.position + new Vector2(contentMargin, contentMargin) : Vector2.zero;
		}

		/// <summary>Whether r is the rect of the pad's own window (the full screen, as the engine rounds it).</summary>
		internal static bool IsPadWindowRect(Rect r)
		{
			if (window == null || Find.WindowStack == null || !Find.WindowStack.Windows.Contains(window))
			{
				return false;
			}
			Rect w = window.windowRect;
			return Mathf.Abs(r.x - w.x) < 0.5f && Mathf.Abs(r.y - w.y) < 0.5f && Mathf.Abs(r.xMax - w.xMax) < 0.5f && Mathf.Abs(r.yMax - w.yMax) < 0.5f;
		}

		private static PadWindow window;
		private static int windowLog;

		public static bool Active
		{
			get { return ready; }
		}

		public static void Start()
		{
			ready = true;
			Console.WriteLine("[mobile] pad render: built-in pad");
		}

		public static void OnGui()
		{
			WindowStack stack = Find.WindowStack;
			if (stack == null || Find.UIRoot == null)
			{
				return;
			}
			// A full-screen window on top is only safe while both passthroughs are in place (the engine's input
			// list and the window hit test): without them it would take every click and make the game unusable.
			if (!MouseDecorations.SafeToFloat)
			{
				if (!warnedUnsafe)
				{
					warnedUnsafe = true;
					Console.WriteLine("[mobile] pad window not added: passthrough not ready (dispatch " + MouseDecorations.DispatchReady + ", hit test " + MouseDecorations.HitTestReady + ")");
				}
				return;
			}
			// One window, added once. The layout editor closes every window, and a load can clear the stack: when
			// ours is no longer in the stack, it is put back (a new instance), never added twice.
			if (window == null || !stack.Windows.Contains(window))
			{
				window = new PadWindow();
				window.windowRect = PadRect;
				stack.Add(window);
				ReadContentOffset();
				if (windowLog < 3)
				{
					windowLog++;
					Console.WriteLine("[mobile] pad window added (id " + window.ID + ")");
				}
			}
			window.windowRect = PadRect;
			ReadContentOffset();
			MouseDecorations.TryPatchPadHidden();
		}

		/// <summary>The window is the full screen plus the margin on every side, so its content group (the screen) is
		/// where the interface is.</summary>
		internal static Rect PadRect
		{
			get
			{
				float m = contentMargin;
				return new Rect(-m, -m, UI.screenWidth + m * 2f, UI.screenHeight + m * 2f);
			}
		}

		/// <summary>The pad's window while it is in the stack (null before it is added, or after a load cleared the stack).</summary>
		internal static Window CurrentWindow
		{
			get
			{
				return window != null && Find.WindowStack != null && Find.WindowStack.Windows.Contains(window) ? window : null;
			}
		}

		/// <summary>Full screen, transparent, and not part of the window logic: no background, no focus, no
		/// drag/resize, no pause, no input of its own. MouseDecorations leaves it out of the hit test and of
		/// GUI._lastWindows's dispatch list.</summary>
		internal sealed class PadWindow : Window
		{
			public PadWindow()
			{
				layer = WindowLayer.Super;
				doWindowBackground = false;
				drawShadow = false;
				doCloseX = false;
				doCloseButton = false;
				absorbInputAroundWindow = false;
				forcePause = false;
				preventCameraMotion = false;
				closeOnCancel = false;
				closeOnClickedOutside = false;
				closeOnAccept = false;
				draggable = false;
				resizeable = false;
				focusWhenOpened = false;
				onlyOneOfTypeAllowed = true;
				soundClose = null;
				soundAppear = null;
			}

			public override Vector2 InitialSize
			{
				get { return new Vector2(UI.screenWidth, UI.screenHeight); }
			}

			public override void DoWindowContents(Rect inRect)
			{
				Draw();
			}
		}

		// ---------------------------------- drawing ----------------------------------

		private static int drawLog;

		internal static void Draw()
		{
			if (Event.current.type != EventType.Repaint)
			{
				return;
			}
			try
			{
				if (Find.WindowStack == null || UI.screenWidth < 1f || UI.screenHeight < 1f)
				{
					return;
				}
				if (!Pad.Enabled)
				{
					// 虚拟按键自动关掉时（接了鼠标键盘），蓝牙鼠标的贴纸与悬浮窗还要画
					DrawHardwareCursorSticker();
					DrawOverlay();
					return;
				}

				Rect chip = Pad.ChipRect;
				Color color;
				string text;
				if (Pad.Editing)
				{
					color = new Color(0.15f, 0.40f, 0.75f, 0.85f);
					text = "DONE";
				}
				else if (Pad.On)
				{
					color = new Color(0.15f, 0.62f, 0.30f, 0.80f);
					text = "MOUSE";
				}
				else
				{
					color = new Color(0.16f, 0.16f, 0.16f, 0.55f);
					text = "TOUCH";
				}
				if (Pad.Editing)
				{
					DrawEdit();
					return;
				}
				if (!Pad.On)
				{
					ChipBox(chip, color, text);
					DrawHardwareCursorSticker();
					DrawOverlay();
					return;
				}
				List<PadControl> list = Pad.Controls;
				for (int i = 0; i < list.Count; i++)
				{
					PadControl c = list[i];
					if (c == null) continue;
					DrawControl(c);
				}
				ChipBox(chip, color, text);
				DrawCursor();
				DiagCursor();
				DrawOverlay();
			}
			catch (Exception e)
			{
				if (drawLog++ < 3)
				{
					Console.WriteLine("[mobile] pad draw failed: " + e.GetType().Name + ": " + e.Message);
				}
			}
		}

		private static int diagFrames;
		private static int diagOn = -1;

		/// <summary>About once a second while the pad is drawn: the pad's cursor, the engine's mouse and the pixel
		/// position of the pointer (a click also leaves "hit diag" with the position the game used). Off unless
		/// mobile.txt has padDiag=1: in mouse mode it would write a line every second.</summary>
		private static void DiagCursor()
		{
			if (diagOn < 0)
			{
				try { diagOn = Settings.Get("padDiag", 0) == 1 ? 1 : 0; } catch { diagOn = 0; }
				if (diagOn == 1) Console.WriteLine("[mobile] pad diag on (mobile.txt padDiag=1)");
			}
			if (diagOn == 0) return;
			if (++diagFrames % 60 != 0) return;
			try
			{
				Vector2 c = Pad.Cursor;
				Vector2 ev = Event.current != null ? Event.current.mousePosition : new Vector2(-1f, -1f);
				Vector2 on = UI.MousePositionOnUI;
				Vector2 inv = UI.MousePositionOnUIInverted;
				Vector2 inp = Input.mousePosition;
				Console.WriteLine("[mobile] mouse diag: pad=(" + c.x.ToString("F1") + "," + c.y.ToString("F1") + ") event=(" + ev.x.ToString("F1") + "," + ev.y.ToString("F1") + ") onUI=(" + on.x.ToString("F1") + "," + on.y.ToString("F1") + ") inv=(" + inv.x.ToString("F1") + "," + inv.y.ToString("F1") + ") input=(" + inp.x.ToString("F1") + "," + inp.y.ToString("F1") + ") uis=" + Prefs.UIScale.ToString("F2") + " ui=" + UI.screenWidth + "x" + UI.screenHeight + " scr=" + Screen.width + "x" + Screen.height);
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] mouse diag failed: " + e.GetType().Name + ": " + e.Message);
				diagFrames = 0;
			}
		}

		private static void DrawControl(PadControl c)
		{
			Vector2 center = Pad.CenterOf(c);
			float rx = c.IsStickLike ? c.Radius : c.RadiusX;
			float ry = c.IsStickLike ? c.Radius : c.RadiusY;
			Rect box = new Rect(center.x - rx, center.y - ry, rx * 2f, ry * 2f);

			PadBorderStyle border = null;
			Texture2D borderTex = null;
			PadSettings st = Pad.St;
			if (st != null)
			{
				// Per-key setting: follow the global choice, none, or a named style (PadControl.borderMode).
				if (c.borderMode == 2) border = FindBorderByName(st, c.borderStyle);
				else if (c.borderMode == 0 && st.useCustomBorder) border = FindBorder(st);
				if (border != null) borderTex = BorderTexture(border);
			}
			float inset = borderTex != null ? Mathf.Max(0f, border.inset) : 0f;

			int sides = (int)Mathf.Round(c.sides);
			if (c.IsStick)
			{
				float bx = Mathf.Max(2f, rx - inset);
				float by = Mathf.Max(2f, ry - inset);
				if (c.borderOn && borderTex == null)
				{
					ShapeSprite(c.style, sides, c.rot, center, bx + c.borderW * 0.5f, by + c.borderW * 0.5f, BorderColorOf(c), c.borderW);
				}
				ShapeSprite(c.style, sides, c.rot, center, bx, by, BaseColorOf(c));
				Vector2 k = Pad.KnobPos(c);
				float kr = 22f * Mathf.Max(0.4f, c.scale) * Pad.SizeComp;
				EllipseSprite(k, kr, kr, KnobColorOf(c));
				if (borderTex != null) NineSlice(box, borderTex, border);
				Color vc = TextColor();
				Label(new Rect(center.x - 40f, center.y + Mathf.Max(rx, ry) + 4f, 80f, 16f), "VIEW", new Color(vc.r, vc.g, vc.b, 0.5f));
			}
			else if (c.IsDpad)
			{
				float bx2 = Mathf.Max(2f, rx - inset);
				float by2 = Mathf.Max(2f, ry - inset);
				Color dcol = BaseColorOf(c);
				float arm = 0.42f;
				if (c.borderOn && borderTex == null)
				{
					ShapeSprite(c.style, sides, c.rot, center, bx2 * arm + c.borderW * 0.5f, by2 + c.borderW * 0.5f, BorderColorOf(c), c.borderW);
					ShapeSprite(c.style, sides, c.rot, center, bx2 + c.borderW * 0.5f, by2 * arm + c.borderW * 0.5f, BorderColorOf(c), c.borderW);
				}
				ShapeSprite(c.style, sides, c.rot, center, bx2 * arm, by2, dcol);
				ShapeSprite(c.style, sides, c.rot, center, bx2, by2 * arm, dcol);
				if (borderTex != null) NineSlice(box, borderTex, border);
				Vector2 off = Pad.KnobPos(c) - center;
				float krad = 14f * Mathf.Max(0.4f, c.scale) * Pad.SizeComp;
				EllipseSprite(center + off * 0.45f, krad, krad, KnobColorOf(c));

				// 方向箭头（程序画）：四向常显；按住主方向后，两侧斜向以半透明「待选」出现，
				// 滑过去后只剩那一个斜向（高亮），其余不画。
				bool act = Pad.IsActiveStick(c);
				int baseDir = act ? Pad.DpadBase : -1;
				int diagSec = act && Pad.DpadDiagActive ? Pad.DpadDiagSector : -1;
				float rr = Mathf.Max(2f, Mathf.Min(rx, ry));
				float adist = rr * 0.55f;
				float asz = rr * 0.22f;
				Color idle = new Color(1f, 1f, 1f, 0.30f);
				Color lit = new Color(1f, 1f, 1f, 0.95f);
				Color half = new Color(1f, 1f, 1f, 0.55f);
				for (int k = 0; k < 4; k++)
				{
					float ang = k * 90f;
					float rad = ang * Mathf.Deg2Rad;
					Vector2 ap = center + new Vector2(Mathf.Cos(rad), Mathf.Sin(rad)) * adist;
					ShapeSprite(3, 3, ang, ap, asz, asz, (baseDir == k && diagSec < 0) ? lit : idle);
				}
				if (baseDir >= 0)
				{
					int s1 = (baseDir * 2 + 7) % 8;
					int s2 = (baseDir * 2 + 1) % 8;
					for (int k = 0; k < 2; k++)
					{
						int sec = k == 0 ? s1 : s2;
						if (diagSec >= 0 && diagSec != sec)
						{
							continue;
						}
						float ang = sec * 45f;
						float rad = ang * Mathf.Deg2Rad;
						Vector2 ap = center + new Vector2(Mathf.Cos(rad), Mathf.Sin(rad)) * (adist + rr * 0.12f);
						ShapeSprite(3, 3, ang, ap, asz * 0.85f, asz * 0.85f, diagSec == sec ? lit : half);
					}
				}
				Color vc2 = TextColor();
				if (c.borderOn && borderTex == null)
				{
				}
				Label(new Rect(center.x - 40f, center.y + Mathf.Max(rx, ry) + 4f, 80f, 16f), "D-PAD", new Color(vc2.r, vc2.g, vc2.b, 0.5f));
			}
			else
			{
				float bx = rx - inset;
				float by = ry - inset;
				if (bx <= 2f || by <= 2f) { bx = rx; by = ry; }
				Color col = c.customColor
					? new Color(Mathf.Clamp01(c.cr / 255f), Mathf.Clamp01(c.cg / 255f), Mathf.Clamp01(c.cb / 255f), Mathf.Clamp01(c.ca / 255f))
					: TintOf(c.tint, c.down);
				col = new Color(col.r, col.g, col.b, col.a * Mathf.Clamp01(c.alpha));
				if (c.borderOn && borderTex == null)
				{
					ShapeSprite(c.style, sides, c.rot, center, bx + c.borderW * 0.5f, by + c.borderW * 0.5f, BorderColorOf(c), c.borderW);
				}
				ShapeSprite(c.style, sides, c.rot, center, bx, by, col);
				if (borderTex != null) NineSlice(box, borderTex, border);
				Label(new Rect(center.x - bx, center.y - by, bx * 2f, by * 2f), c.Text, TextColor());
			}
		}

		/// <summary>The status chip: its box, an optional custom border style on top, and the label.</summary>
		private static void ChipBox(Rect chip, Color color, string text)
		{
			Box(chip, ChipColor(color));
			PadSettings st = Pad.St;
			if (st != null && !string.IsNullOrEmpty(st.chipBorderStyle))
			{
				PadBorderStyle b = FindBorderByName(st, st.chipBorderStyle);
				Texture2D t = BorderTexture(b);
				if (t != null) NineSlice(chip, t, b);
			}
			Label(chip, text, TextColor());
		}

		private static Color TextColor()
		{
			PadSettings st = Pad.St;
			if (st == null) return new Color(1f, 1f, 1f, 0.95f);
			if (st.textCustom)
				return new Color(Mathf.Clamp01(st.tcr / 255f), Mathf.Clamp01(st.tcg / 255f), Mathf.Clamp01(st.tcb / 255f), Mathf.Clamp01(st.tca / 255f));
			Color c = PadPalette.Palette[Mathf.Clamp(st.textTint, 0, PadPalette.Palette.Length - 1)];
			return new Color(c.r, c.g, c.b, 0.95f);
		}

		private static Color ChipColor(Color baseColor)
		{
			PadSettings st = Pad.St;
			float a = st == null ? 1f : Mathf.Clamp01(st.chipAlpha);
			return new Color(baseColor.r, baseColor.g, baseColor.b, baseColor.a * a);
		}

		private static Color TintOf(int idx, bool down)
		{
			int i = idx;
			if (i < 0 || i >= PadPalette.Palette.Length) i = 0;
			Color c = PadPalette.Palette[i];
			if (down) c = new Color(Mathf.Min(1f, c.r + 0.2f), Mathf.Min(1f, c.g + 0.2f), Mathf.Min(1f, c.b + 0.2f), 0.72f);
			return c;
		}

		private static Color BaseColorOf(PadControl c)
		{
			Color col = c.customColor
				? new Color(Mathf.Clamp01(c.cr / 255f), Mathf.Clamp01(c.cg / 255f), Mathf.Clamp01(c.cb / 255f), Mathf.Clamp01(c.ca / 255f))
				: TintOf(c.tint, false);
			return new Color(col.r, col.g, col.b, col.a * Mathf.Clamp01(c.alpha));
		}

		private static Color KnobColorOf(PadControl c)
		{
			return c.knobCustom
				? new Color(Mathf.Clamp01(c.kcr / 255f), Mathf.Clamp01(c.kcg / 255f), Mathf.Clamp01(c.kcb / 255f), Mathf.Clamp01(c.kca / 255f))
				: TintOf(c.knobTint, false);
		}

		private static Color BorderColorOf(PadControl c)
		{
			return new Color(Mathf.Clamp01(c.borderR / 255f), Mathf.Clamp01(c.borderG / 255f),
				Mathf.Clamp01(c.borderB / 255f), Mathf.Clamp01(c.borderA / 255f));
		}

		/// <summary>Interface coordinates → the window content's (the content group starts at Window.Margin).</summary>
		private static Rect InContent(Rect r)
		{
			return new Rect(r.x - contentOffset.x, r.y - contentOffset.y, r.width, r.height);
		}

		private static void Box(Rect r, Color c)
		{
			Color before = GUI.color;
			GUI.color = c;
			GUI.DrawTexture(InContent(r), BaseContent.WhiteTex);
			GUI.color = before;
		}

		private static void Label(Rect r, string text, Color c)
		{
			if (string.IsNullOrEmpty(text)) return;
			Color before = GUI.color;
			TextAnchor anchor = Text.Anchor;
			Text.Anchor = TextAnchor.MiddleCenter;
			GUI.color = c;
			Widgets.Label(InContent(r), text);
			GUI.color = before;
			Text.Anchor = anchor;
		}

		private static void DrawTinted(Texture2D tex, Vector2 c, float rx, float ry, Color col)
		{
			Color old = GUI.color;
			GUI.color = col;
			GUI.DrawTexture(InContent(new Rect(c.x - rx, c.y - ry, rx * 2f, ry * 2f)), tex, ScaleMode.StretchToFill, true);
			GUI.color = old;
		}

		private static void EllipseSprite(Vector2 c, float rx, float ry, Color col)
		{
			Texture2D t = CircleTex();
			if (t == null) { Box(new Rect(c.x - rx, c.y - ry, rx * 2f, ry * 2f), col); return; }
			DrawTinted(t, c, rx, ry, col);
		}

		private static void ShapeSprite(int style, int sides, float rot, Vector2 center, float rx, float ry, Color col, float ringW = 0f)
		{
			if (ringW > 0f)
			{
				float scale = 128f / (2f * Mathf.Max(1f, Mathf.Max(rx, ry)));
				Texture2D rt = RingTex(style == 2 ? 2 : style, sides, rot, ringW * scale);
				if (rt != null)
				{
					DrawTinted(rt, center, rx, ry, col);
					return;
				}
			}
			if (style == 1)
			{
				EllipseSprite(center, rx, ry, col);
				return;
			}
			if (style == 2 && RoundRectTex() != null)
			{
				DrawTinted(RoundRectTex(), center, rx, ry, col);
				return;
			}
			if (style == 3 && PolyTex(sides, rot) != null)
			{
				DrawTinted(PolyTex(sides, rot), center, rx, ry, col);
				return;
			}
			Box(new Rect(center.x - rx, center.y - ry, rx * 2f, ry * 2f), col);
		}

		/// <summary>
		/// With a mouse connected (inputs: InputMode.Mouse) the pad's own cursor is not used, the mouse's pointer is;
		/// the player's sticker is drawn at the mouse's position all the same, with the same size and offsets, when
		/// PadSettings.cursorOnMouse is on (the mouse sticker settings, "layout" tab).
		/// </summary>
		private static void DrawHardwareCursorSticker()
		{
			try
			{
				PadSettings s = Pad.St;
				if (s == null || !s.useCursor || !s.cursorOnMouse || !InputMode.Mouse)
				{
					return;
				}
				PadBorderStyle cs = FindCursor(s);
				Texture2D ct = CursorTexture(cs);
				if (ct == null)
				{
					return;
				}
				// 屏幕坐标（左上角原点，y 向下）：MousePositionOnUI 的 y 是倒的（贴纸上下镜像），用 Inverted。
				// 指针被捕获时（Java 那边的 PointerBridge），光标位置由 PointerBridge 维护。
				Vector2 cursor = PointerBridge.Active ? PointerBridge.Cursor : UI.MousePositionOnUIInverted;
				float h = Mathf.Clamp(s.cursorSize, 8f, 256f);
				float w = h * ((float)ct.width / Mathf.Max(1, ct.height));
				Rect r = new Rect(cursor.x + s.cursorX - w * 0.5f, cursor.y + s.cursorY - h * 0.5f, w, h);
				Color old = GUI.color;
				GUI.color = Color.white;
				GUI.DrawTexture(InContent(r), ct, ScaleMode.StretchToFill, true);
				GUI.color = old;
			}
			catch (Exception)
			{
			}
		}

		/// <summary>局内悬浮窗: the P17 button and its panel (geometry in OverlayMenu).</summary>
		private static void DrawOverlay()
		{
			try
			{
				Rect b = OverlayMenu.ButtonRect;
				EllipseSprite(new Vector2(b.center.x, b.center.y), b.width * 0.5f, b.height * 0.5f, new Color(0.87f, 0.76f, 0.42f, 0.92f));
				Label(b, "P17", new Color(0.12f, 0.10f, 0.06f, 0.95f));
				if (!OverlayMenu.Open)
				{
					return;
				}
				Rect p = OverlayMenu.PanelRect;
				Box(new Rect(p.x - 2f, p.y - 2f, p.width + 4f, p.height + 4f), new Color(0.85f, 0.72f, 0.38f, 0.95f));
				Box(p, new Color(0.13f, 0.14f, 0.17f, 0.96f));
				for (int i = 0; i < OverlayMenu.ItemCount; i++)
				{
					Rect r = OverlayMenu.ItemRect(i);
					Box(r, new Color(0.25f, 0.27f, 0.32f, 0.95f));
					Label(r, OverlayMenu.ItemText(i), new Color(1f, 0.96f, 0.86f, 0.96f));
				}
			}
			catch (Exception)
			{
			}
		}

		private static void DrawCursor()
		{
			Vector2 cursor = Pad.Cursor;
			PadSettings s = Pad.St;
			if (s != null && s.useCursor)
			{
				PadBorderStyle cs = FindCursor(s);
				Texture2D ct = CursorTexture(cs);
				if (ct != null)
				{
					// Drawn centred on the cursor and moved only visually by cursorX/Y, so the hotspot of an
					// off-centre arrow can be lined up with the real click point (the click itself is unchanged).
					float h = Mathf.Clamp(s.cursorSize, 8f, 256f);
					float w = h * ((float)ct.width / Mathf.Max(1, ct.height));
					Rect r = new Rect(cursor.x + s.cursorX - w * 0.5f, cursor.y + s.cursorY - h * 0.5f, w, h);
					Color old = GUI.color;
					GUI.color = Color.white;
					GUI.DrawTexture(InContent(r), ct, ScaleMode.StretchToFill, true);
					GUI.color = old;
					// 有贴纸就只显示贴纸，不画十字（十字只在没有贴纸时当光标用）
					return;
				}
			}
			// Drawn at the cursor itself, its arms cut at the screen's border: the cursor still reaches the four
			// edges (what the close button at the top right corner of a full-screen window needs). Always drawn,
			// also over a custom sticker: this cross is where a click really lands (so the sticker can be lined up).
			const float arm = 12f;
			float x0 = Mathf.Max(0f, cursor.x - arm), x1 = Mathf.Min(UI.screenWidth, cursor.x + arm);
			float y0 = Mathf.Max(0f, cursor.y - arm), y1 = Mathf.Min(UI.screenHeight, cursor.y + arm);
			Color dark = new Color(0f, 0f, 0f, 0.75f);
			Box(new Rect(cursor.x - 3f, y0, 6f, y1 - y0), dark);
			Box(new Rect(x0, cursor.y - 3f, x1 - x0, 6f), dark);
			Color cc = new Color(1f, 0.92f, 0.78f, 0.95f);
			Box(new Rect(cursor.x - 1f, y0, 2f, y1 - y0), cc);
			Box(new Rect(x0, cursor.y - 1f, x1 - x0, 2f), cc);
			Box(new Rect(cursor.x - 2f, cursor.y - 2f, 4f, 4f), cc);
		}

		// ---- layout editor (grid, rims, overlap in red, snap lines, hint, DONE chip) ----

		private static void DrawEdit()
		{
			Color grid = new Color(1f, 1f, 1f, 0.05f);
			for (float x = 0f; x < UI.screenWidth; x += 48f) Box(new Rect(x, 0f, 1f, UI.screenHeight), grid);
			for (float y = 0f; y < UI.screenHeight; y += 48f) Box(new Rect(0f, y, UI.screenWidth, 1f), grid);

			Color rim = new Color(0.30f, 0.75f, 1f, 0.9f);
			List<PadControl> list = Pad.Controls;
			bool round = Pad.St != null && Pad.St.joyRound;
			for (int i = 0; i < list.Count; i++)
			{
				PadControl c = list[i];
				if (c == null) continue;
				Vector2 p = Pad.CenterOf(c);
				bool over = false;
				for (int j = 0; j < list.Count; j++)
				{
					if (j == i) continue;
					PadControl o = list[j];
					if (o == null) continue;
					if (Pad.BoundsOf(o, Pad.CenterOf(o)).Overlaps(Pad.BoundsOf(c, p))) { over = true; break; }
				}
				Color rc = over ? new Color(1f, 0.3f, 0.25f, 0.95f) : rim;
				if (c.IsStick && round) RimCircle(p, c.Radius, rc, 48);
				else RimSquare(p, c.Radius, rc);
				Label(new Rect(p.x - 44f, p.y - 9f, 88f, 18f), c.Text, rim);
			}

			Rect cr = Pad.ChipRect;
			RimSquare(new Vector2(cr.center.x, cr.center.y), Mathf.Max(cr.width, cr.height) * 0.5f, rim);

			if (Pad.SnapX) Box(new Rect(Pad.SnapXVal - 1f, 0f, 2f, UI.screenHeight), new Color(0.30f, 1f, 0.60f, 0.45f));
			if (Pad.SnapY) Box(new Rect(0f, Pad.SnapYVal - 1f, UI.screenWidth, 2f), new Color(0.30f, 0.80f, 1f, 0.45f));

			float w = Mathf.Min(UI.screenWidth - 20f, 560f);
			Label(new Rect(UI.screenWidth * 0.5f - w * 0.5f, 32f, w, 20f), PadText.T("VPEditHint"), new Color(1f, 1f, 1f, 0.85f));

			// The DONE chip (Pad.ChipRect) sits above and works as the done button.
			Rect chip = Pad.ChipRect;
			ChipBox(chip, new Color(0.15f, 0.40f, 0.75f, 0.85f), "DONE");
		}

		private static void RimSquare(Vector2 c, float r, Color col)
		{
			Box(new Rect(c.x - r, c.y - r, r * 2f, 2f), col);
			Box(new Rect(c.x - r, c.y + r - 2f, r * 2f, 2f), col);
			Box(new Rect(c.x - r, c.y - r, 2f, r * 2f), col);
			Box(new Rect(c.x + r - 2f, c.y - r, 2f, r * 2f), col);
		}

		private static void RimCircle(Vector2 c, float r, Color col, int dots)
		{
			for (int i = 0; i < dots; i++)
			{
				float a = (Mathf.PI * 2f) * i / dots;
				float x = c.x + Mathf.Cos(a) * r;
				float y = c.y + Mathf.Sin(a) * r;
				Box(new Rect(x - 2f, y - 2f, 4f, 4f), col);
			}
		}

		// ---- shape textures (ported from the mod's Overlay.cs) ----

		private static Texture2D circleTex, roundRectTex;
		private static readonly Dictionary<int, Texture2D> polyTex = new Dictionary<int, Texture2D>();
		private static readonly Dictionary<int, Texture2D> ringTex = new Dictionary<int, Texture2D>();

		private static Texture2D CircleTex()
		{
			if (circleTex != null) return circleTex;
			try
			{
				int n = 128;
				Texture2D t = new Texture2D(n, n, TextureFormat.RGBA32, false);
				Color32[] px = new Color32[n * n];
				float cc = (n - 1) * 0.5f;
				float rad = n * 0.5f - 1f;
				for (int y = 0; y < n; y++)
				{
					for (int x = 0; x < n; x++)
					{
						float dx = x - cc, dy = y - cc;
						float d = Mathf.Sqrt(dx * dx + dy * dy);
						float a = Mathf.Clamp01(rad - d + 0.5f);
						px[y * n + x] = new Color32(255, 255, 255, (byte)(a * 255f));
					}
				}
				t.SetPixels32(px);
				t.Apply();
				circleTex = t;
			}
			catch { circleTex = null; }
			return circleTex;
		}

		private static Texture2D RoundRectTex()
		{
			if (roundRectTex != null) return roundRectTex;
			try
			{
				int n = 64;
				float rad = 16f;
				Texture2D t = new Texture2D(n, n, TextureFormat.RGBA32, false);
				Color32[] px = new Color32[n * n];
				for (int y = 0; y < n; y++)
				{
					for (int x = 0; x < n; x++)
					{
						float fx = Mathf.Clamp(x, rad, n - 1 - rad);
						float fy = Mathf.Clamp(y, rad, n - 1 - rad);
						float d = Mathf.Sqrt((x - fx) * (x - fx) + (y - fy) * (y - fy));
						float a = Mathf.Clamp01(rad - d + 0.5f);
						px[y * n + x] = new Color32(255, 255, 255, (byte)(a * 255f));
					}
				}
				t.SetPixels32(px);
				t.Apply();
				roundRectTex = t;
			}
			catch { roundRectTex = null; }
			return roundRectTex;
		}

		private static Texture2D PolyTex(int sides, float rotDeg)
		{
			if (sides < 3) sides = 3;
			if (sides > 8) sides = 8;
			int rotStep = Mathf.RoundToInt(Mathf.Repeat(rotDeg, 360f) / 5f) % 72;
			int key = sides * 1000 + rotStep;
			Texture2D cached;
			if (polyTex.TryGetValue(key, out cached)) return cached;
			try
			{
				int n = 128;
				float R = n * 0.5f - 2f;
				float c = (n - 1) * 0.5f;
				float rotRad = rotStep * 5f * Mathf.Deg2Rad;
				float step = Mathf.PI * 2f / sides;
				float apothem = R * Mathf.Cos(Mathf.PI / sides);
				Texture2D t = new Texture2D(n, n, TextureFormat.RGBA32, false);
				Color32[] px = new Color32[n * n];
				for (int y = 0; y < n; y++)
				{
					for (int x = 0; x < n; x++)
					{
						float dx = x - c, dy = y - c;
						float d = Mathf.Sqrt(dx * dx + dy * dy);
						float a = Mathf.Atan2(dy, dx) + rotRad;
						float m = a - Mathf.Floor(a / step) * step;
						if (m > step * 0.5f) m = step - m;
						float edge = apothem / Mathf.Cos(m);
						float alpha = Mathf.Clamp01(edge - d + 0.5f);
						px[y * n + x] = new Color32(255, 255, 255, (byte)(alpha * 255f));
					}
				}
				t.SetPixels32(px);
				t.Apply();
				polyTex[key] = t;
				return t;
			}
			catch { return null; }
		}

		private static Texture2D RingTex(int style, int sides, float rotDeg, float wPx)
		{
			if (sides < 3) sides = 3;
			if (sides > 8) sides = 8;
			int rotStep = Mathf.RoundToInt(Mathf.Repeat(rotDeg, 360f) / 5f) % 72;
			int ring = Mathf.Clamp(Mathf.RoundToInt(wPx), 2, 24);
			int key = style * 1000000 + sides * 10000 + rotStep * 100 + ring;
			Texture2D cached;
			if (ringTex.TryGetValue(key, out cached)) return cached;
			try
			{
				int n = 128;
				float c = (n - 1) * 0.5f;
				float R = c - 2f;
				float step = Mathf.PI * 2f / sides;
				float apothem = R * Mathf.Cos(Mathf.PI / sides);
				float rotRad = rotStep * 5f * Mathf.Deg2Rad;
				Texture2D t = new Texture2D(n, n, TextureFormat.RGBA32, false);
				Color32[] px = new Color32[n * n];
				for (int y = 0; y < n; y++)
				{
					for (int x = 0; x < n; x++)
					{
						float dx = x - c, dy = y - c;
						float d = Mathf.Sqrt(dx * dx + dy * dy);
						float sd;
						if (style == 1)
						{
							sd = R - d;
						}
						else if (style == 3)
						{
							float a = Mathf.Atan2(dy, dx) + rotRad;
							float m = a - Mathf.Floor(a / step) * step;
							if (m > step * 0.5f) m = step - m;
							sd = apothem / Mathf.Cos(m) - d;
						}
						else
						{
							float rad = 16f, half = c - rad;
							float sx = Mathf.Max(Mathf.Abs(dx) - half, 0f);
							float sy = Mathf.Max(Mathf.Abs(dy) - half, 0f);
							sd = rad - Mathf.Sqrt(sx * sx + sy * sy);
						}
						float outer = Mathf.Clamp01(sd + 0.5f);
						float inner = Mathf.Clamp01(sd - ring + 0.5f);
						float a2 = Mathf.Clamp01(outer - inner);
						px[y * n + x] = new Color32(255, 255, 255, (byte)(a2 * 255f));
					}
				}
				t.SetPixels32(px);
				t.Apply();
				ringTex[key] = t;
				return t;
			}
			catch { return null; }
		}

		// ---- custom borders (PNG nine-slice frames imported outside the game) ----

		private static readonly Dictionary<string, Texture2D> borderTextures = new Dictionary<string, Texture2D>();
		private static readonly HashSet<string> borderFailed = new HashSet<string>();
		private static int borderLog;

		internal static string BorderDir
		{
			get { return Path.Combine(AppContext.BaseDirectory, "padborders"); }
		}

		internal static PadBorderStyle FindBorder(PadSettings st)
		{
			return st == null ? null : FindBorderByName(st, st.borderStyle);
		}

		internal static PadBorderStyle FindBorderByName(PadSettings st, string name)
		{
			if (st == null || st.borderStyles == null || st.borderStyles.Count == 0) return null;
			string want = name ?? "";
			for (int i = 0; i < st.borderStyles.Count; i++)
			{
				PadBorderStyle b = st.borderStyles[i];
				if (b == null) continue;
				if (b.name == want) return b;
			}
			return null;
		}

		internal static Texture2D BorderTexture(PadBorderStyle b)
		{
			if (b == null || string.IsNullOrEmpty(b.file)) return null;
			string file = b.file;
			Texture2D t;
			if (borderTextures.TryGetValue(file, out t)) return t;
			if (borderFailed.Contains(file)) return null;
			try
			{
				string path = Path.IsPathRooted(file) ? file : Path.Combine(BorderDir, file);
				if (!File.Exists(path))
				{
					borderFailed.Add(file);
					if (borderLog++ < 4) Console.WriteLine("[mobile] pad border: file missing " + path);
					return null;
				}
				byte[] bytes = File.ReadAllBytes(path);
				Texture2D tex = new Texture2D(2, 2, TextureFormat.RGBA32, false);
				if (!ImageConversion.LoadImage(tex, bytes))
				{
					borderFailed.Add(file);
					if (borderLog++ < 4) Console.WriteLine("[mobile] pad border: not a picture " + file);
					return null;
				}
				borderTextures[file] = tex;
				if (borderLog++ < 8) Console.WriteLine("[mobile] pad border loaded: " + file + " " + tex.width + "x" + tex.height);
				return tex;
			}
			catch (Exception e)
			{
				borderFailed.Add(file);
				if (borderLog++ < 4) Console.WriteLine("[mobile] pad border failed: " + file + " (" + e.GetType().Name + ": " + e.Message + ")");
				return null;
			}
		}

		// ---- custom mouse sticker (PNG imported outside the game: padcursors/*.png) ----

		private static readonly Dictionary<string, Texture2D> cursorTextures = new Dictionary<string, Texture2D>();
		private static readonly HashSet<string> cursorFailed = new HashSet<string>();
		private static int cursorLog;

		internal static string CursorDir
		{
			get { return Path.Combine(AppContext.BaseDirectory, "padcursors"); }
		}

		internal static PadBorderStyle FindCursor(PadSettings st)
		{
			if (st == null || st.cursorStyles == null) return null;
			string want = st.cursorStyle ?? "";
			for (int i = 0; i < st.cursorStyles.Count; i++)
			{
				PadBorderStyle b = st.cursorStyles[i];
				if (b != null && b.name == want) return b;
			}
			return null;
		}

		internal static Texture2D CursorTexture(PadBorderStyle b)
		{
			if (b == null || string.IsNullOrEmpty(b.file)) return null;
			string file = b.file;
			Texture2D t;
			if (cursorTextures.TryGetValue(file, out t)) return t;
			if (cursorFailed.Contains(file)) return null;
			try
			{
				string path = Path.IsPathRooted(file) ? file : Path.Combine(CursorDir, file);
				if (!File.Exists(path))
				{
					cursorFailed.Add(file);
					if (cursorLog++ < 4) Console.WriteLine("[mobile] pad cursor: file missing " + path);
					return null;
				}
				byte[] bytes = File.ReadAllBytes(path);
				Texture2D tex = new Texture2D(2, 2, TextureFormat.RGBA32, false);
				if (!ImageConversion.LoadImage(tex, bytes))
				{
					cursorFailed.Add(file);
					if (cursorLog++ < 4) Console.WriteLine("[mobile] pad cursor: not a picture " + file);
					return null;
				}
				cursorTextures[file] = tex;
				if (cursorLog++ < 8) Console.WriteLine("[mobile] pad cursor loaded: " + file + " " + tex.width + "x" + tex.height);
				return tex;
			}
			catch (Exception e)
			{
				cursorFailed.Add(file);
				if (cursorLog++ < 4) Console.WriteLine("[mobile] pad cursor failed: " + file + " (" + e.GetType().Name + ": " + e.Message + ")");
				return null;
			}
		}

		/// <summary>A small preview of an imported border or mouse sticker (the settings lists show it beside the name).</summary>
		internal static void Thumb(Rect r, PadBorderStyle b, bool cursor)
		{
			if (b == null) return;
			Texture2D tex = cursor ? CursorTexture(b) : BorderTexture(b);
			if (tex == null) return;
			Color old = GUI.color;
			GUI.color = Color.white;
			GUI.DrawTexture(r, tex, ScaleMode.ScaleToFit, true);
			GUI.color = old;
		}

		// Nine-slice: the four corners keep their shape, edge strips and the middle stretch. Margins are in texture
		// pixels and scale with the box, so any frame (an avatar frame, a chat box border, ...) fits the control.
		private static void NineSlice(Rect box, Texture2D tex, PadBorderStyle st)
		{
			try
			{
				float tw = tex.width, th = tex.height;
				if (tw < 1f || th < 1f) return;
				float l = Mathf.Max(0f, st.sliceL), r = Mathf.Max(0f, st.sliceR), t = Mathf.Max(0f, st.sliceT), b = Mathf.Max(0f, st.sliceB);
				if (l + r <= 0f && t + b <= 0f)
				{
					// No margins given: a quarter of the shorter side makes a square frame's corners (the usual frame art).
					float auto = Mathf.Floor(Mathf.Min(tw, th) * 0.25f);
					l = r = auto;
					t = b = auto;
				}
				if (l + r > tw) { float k = tw / (l + r); l *= k; r *= k; }
				if (t + b > th) { float k = th / (t + b); t *= k; b *= k; }
				float dL = l / tw * box.width, dR = r / tw * box.width;
				float dT = t / th * box.height, dB = b / th * box.height;
				float[] xs = { box.x, box.x + dL, box.xMax - dR, box.xMax };
				float[] ys = { box.y, box.y + dT, box.yMax - dB, box.yMax };
				float[] sx = { 0f, l, tw - r, tw };
				float[] sy = { 0f, t, th - b, th };
				Color old = GUI.color;
				GUI.color = Color.white;
				for (int row = 0; row < 3; row++)
				{
					for (int col = 0; col < 3; col++)
					{
						float dw = xs[col + 1] - xs[col], dh = ys[row + 1] - ys[row];
						if (dw <= 0.01f || dh <= 0.01f) continue;
						float sw = sx[col + 1] - sx[col], sh = sy[row + 1] - sy[row];
						if (sw <= 0.01f || sh <= 0.01f) continue;
						Rect dest = InContent(new Rect(xs[col], ys[row], dw, dh));
						Rect uv = new Rect(sx[col] / tw, 1f - sy[row + 1] / th, sw / tw, sh / th);
						GUI.DrawTextureWithTexCoords(dest, tex, uv, true);
					}
				}
				GUI.color = old;
			}
			catch (Exception e)
			{
				if (borderLog++ < 6) Console.WriteLine("[mobile] pad border draw failed: " + e.GetType().Name + ": " + e.Message);
			}
		}
	}
}
