using System;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// Where a mod draws above every window of the game: a full-screen ImmediateWindow at WindowLayer.Super, made only
	/// while something subscribes to Draw. It is the same layer and pass in which the port's own key wheel and mouse
	/// buttons appear over the game's windows, so the game's windows, menus and dialogs cannot cover it; the drawing
	/// uses whole-screen GUI coordinates and needs no offset correction.
	///
	/// It must never take input. MouseDecorations leaves it out of the engine's window list while a press is dispatched,
	/// and Touch treats a point over it as a point over no window; without both a full-screen window would swallow
	/// every tap.
	///
	/// A mod subscribes reflectively (the type is absent on a port build without this file, so it must keep working
	/// then): PortMobile.UiOverlay.Draw += () => ...; the port draws nothing extra when nobody subscribes.
	/// </summary>
	public static class UiOverlay
	{
		// Away from the wheel's and the buttons' ids (73195801-, 73195806-, 73195810-).
		private const int WindowId = 73195830;
		private static bool broken;
		private static bool testChecked;
		private static Rect lastRect;

		public static event Action Draw;

		/// <summary>Whether a mod is drawing here.</summary>
		public static bool Active
		{
			get { return Draw != null; }
		}

		/// <summary>The window's id, for the input layer to leave it out.</summary>
		public static int Id
		{
			get { return WindowId; }
		}

		/// <summary>From the end of the play screen's interface (Entry), after the port's own controls.</summary>
		public static void OnGui()
		{
			if (!testChecked)
			{
				testChecked = true;
				if (Settings.Get("uiOverlayTest", false))
				{
					Draw += TestDraw;
					Console.WriteLine("[mobile] ui overlay: self test on (mobile.txt uiOverlayTest=1)");
				}
			}
			if (broken || Draw == null || Find.UIRoot == null || Find.WindowStack == null || LongEventHandler.ShouldWaitForEvent)
			{
				return;
			}
			if (Find.UIRoot.screenshotMode != null && Find.UIRoot.screenshotMode.FiltersCurrentEvent)
			{
				return;
			}
			try
			{
				// Test mode covers the top left corner first: a full-screen window that takes input makes the whole
				// game unclickable (seen 2026-12-12), so mobile.txt uiOverlayFull=1 is needed for the whole screen.
				lastRect = Settings.Get("uiOverlayFull", false)
					? new Rect(0f, 0f, UI.screenWidth, UI.screenHeight)
					: new Rect(24f, 24f, 420f, 240f);
				Find.WindowStack.ImmediateWindow(WindowId, lastRect, WindowLayer.Super, DrawNow, doBackground: false, absorbInputAroundWindow: false, shadowAlpha: 0f);
			}
			catch (Exception e)
			{
				broken = true;
				Console.WriteLine("[mobile] ui overlay: not drawn (" + e.GetType().Name + ": " + e.Message + ")");
			}
		}

		private static void DrawNow()
		{
			Action draw = Draw;
			if (draw == null)
			{
				return;
			}
			try
			{
				draw();
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] ui overlay: a mod's draw failed (" + e.GetType().Name + ": " + e.Message + ")");
			}
		}

		/// <summary>
		/// mobile.txt uiOverlayTest=1: a green frame at the screen's edges and a counter in the corner. Seen with a window
		/// open and a dialog up, the overlay is above them; a frame that stops short of an edge, or one drawn under a
		/// window, says the hook is in the wrong pass.
		/// </summary>
		private static void TestDraw()
		{
			Color before = GUI.color;
			GUI.color = new Color(0.2f, 1f, 0.35f, 0.95f);
			const float thick = 6f;
			Rect r = lastRect;
			GUI.DrawTexture(new Rect(r.x, r.y, r.width, thick), BaseContent.WhiteTex);
			GUI.DrawTexture(new Rect(r.x, r.yMax - thick, r.width, thick), BaseContent.WhiteTex);
			GUI.DrawTexture(new Rect(r.x, r.y, thick, r.height), BaseContent.WhiteTex);
			GUI.DrawTexture(new Rect(r.xMax - thick, r.y, thick, r.height), BaseContent.WhiteTex);
			GUI.color = before;
			Widgets.Label(new Rect(r.x + 12f, r.y + 10f, r.width - 24f, 40f), "<color=#33ff59>UiOverlay OK</color>  frame " + Time.frameCount);
			Widgets.Label(new Rect(r.x + 12f, r.y + 44f, r.width - 24f, 40f), "rect " + (int)r.width + "x" + (int)r.height);
		}
	}
}
