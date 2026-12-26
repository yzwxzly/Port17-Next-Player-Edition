using System;
using System.Reflection;
using HarmonyLib;
using RimWorld;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// The built-in Virtual Keys entry on the game's key bindings page (Options -> Keyboard): a switch (on by default)
	/// and the button that opens the pad's adjust window. The pad's own option lives here, at the same place as the
	/// vanilla keyboard keys.
	/// </summary>
	internal static class PadMenu
	{
		internal static void Start(Harmony harmony)
		{
			try
			{
				MethodInfo target = AccessTools.Method(typeof(Dialog_KeyBindings), "DoWindowContents", new[] { typeof(Rect) });
				if (target == null)
				{
					Console.WriteLine("[mobile] pad menu: Dialog_KeyBindings.DoWindowContents not found, left out");
					return;
				}
				harmony.Patch(target, postfix: new HarmonyMethod(typeof(PadMenu), nameof(AfterKeyBindings)));
				Console.WriteLine("[mobile] pad menu installed (key bindings page)");
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] pad menu not installed: " + e.GetType().Name + ": " + e.Message);
			}
		}

		// Runs right after the dialog drew its own rows (title, key list scroll view, bottom Reset/Cancel/OK row). The
		// footer row leaves the left side free: the Virtual Keys switch and the adjust button sit there.
		private static void AfterKeyBindings(Rect inRect)
		{
			try
			{
				if (Event.current == null) return;
				float y = inRect.y + inRect.height - 50f;
				bool on = Pad.Enabled;
				string state = PadText.T(on ? "VPMenuOn" : "VPMenuOff");
				Rect sw = new Rect(inRect.x + 10f, y, 132f, 40f);
				if (Widgets.ButtonText(sw, PadText.T("VPMenuPad") + "：" + state))
				{
					Pad.SetEnabled(!on);
					Event.current.Use();
				}
				if (on)
				{
					Rect adjust = new Rect(inRect.x + 150f, y, 96f, 40f);
					if (Widgets.ButtonText(adjust, PadText.T("VPMenuAdjust")))
					{
						PadSettingsWindow.Open();
						Event.current.Use();
					}
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] pad menu draw failed: " + e.GetType().Name + ": " + e.Message);
			}
		}
	}
}
