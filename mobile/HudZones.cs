using System;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using HarmonyLib;
using RimWorld;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// HUD zone scaling, set from the launcher (game/portui.txt): the bottom-right controls, the bottom main menu bar
	/// and the top-left resource readout can each be drawn bigger or smaller than the rest of the interface. Values are
	/// factors (0.5 - 1.5; 1 = unchanged). The switch "hudSync" scales the alerts column together with the bottom-right
	/// controls. Read once at start (a restart applies changes). The idea (global scale 5 steps + per-zone HUD scaling +
	/// the sync switch) is taken from RimeGua's control centre ("界面与 HUD 大小"), which is not open source: only the
	/// idea, none of its code.
	/// </summary>
	internal static class HudZones
	{
		private static float global = 1f, main = 1f, res = 1f, arch = 1f;
		private static bool sync;
		private static readonly List<Matrix4x4> stack = new List<Matrix4x4>();
		private static readonly List<bool> archStack = new List<bool>();

		public static void Start(Harmony harmony)
		{
			try
			{
				Load();
				TryPatch(harmony, typeof(GlobalControls), "GlobalControlsOnGUI", nameof(BeforeGlobal), nameof(AfterGlobal));
				TryPatch(harmony, typeof(RimWorld.Planet.WorldGlobalControls), "WorldGlobalControlsOnGUI", nameof(BeforeGlobal), nameof(AfterGlobal));
				TryPatch(harmony, typeof(AlertsReadout), "AlertsReadoutOnGUI", nameof(BeforeAlerts), nameof(AfterGlobal));
				TryPatch(harmony, typeof(ResourceReadout), "ResourceReadoutOnGUI", nameof(BeforeRes), nameof(AfterGlobal));
				TryPatch(harmony, typeof(MainButtonsRoot), "DoButtons", nameof(BeforeMain), nameof(AfterGlobal));
				try
				{
					MethodInfo wm = AccessTools.Method(typeof(Window), "WindowOnGUI");
					if (wm == null)
					{
						Console.WriteLine("[mobile] hud zones: Window.WindowOnGUI not found");
					}
					else
					{
						harmony.Patch(wm, prefix: new HarmonyMethod(typeof(HudZones), nameof(BeforeWindowOnGUI)), finalizer: new HarmonyMethod(typeof(HudZones), nameof(AfterWindowOnGUI)));
					}
				}
				catch (Exception e)
				{
					Console.WriteLine("[mobile] hud zones: architect window patch failed: " + e.Message);
				}
				Console.WriteLine("[mobile] hud zones: bottom-right " + global.ToString("F2") + ", main bar " + main.ToString("F2")
					+ ", resources " + res.ToString("F2") + ", architect " + arch.ToString("F2") + (sync ? " (alerts follow)" : ""));
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] hud zones: not patched: " + e.Message);
			}
		}

		public static float Global { get { return global; } }
		public static float Main { get { return main; } }
		public static float Res { get { return res; } }
		public static float Arch { get { return arch; } }
		public static bool Sync { get { return sync; } }

		/// <summary>Changes one zone now (0.5 - 1.5, shown at once) and saves it to portui.txt.</summary>
		public static void Set(string key, float value)
		{
			value = Mathf.Round(Mathf.Clamp(value, 0.5f, 1.5f) * 20f) / 20f;
			if (key == "hudGlobal")
			{
				global = value;
			}
			else if (key == "hudMain")
			{
				main = value;
			}
			else if (key == "hudRes")
			{
				res = value;
			}
			else if (key == "hudArch")
			{
				arch = value;
			}
			Save();
		}

		public static void SetSync(bool on)
		{
			sync = on;
			Save();
		}

		private static void Save()
		{
			try
			{
				string path = Path.Combine(AppContext.BaseDirectory, "portui.txt");
				string text = File.Exists(path) ? File.ReadAllText(path) : "";
				var lines = new List<string>();
				foreach (string l in text.Split('\n'))
				{
					string s = l.Trim();
					if (s.Length == 0)
					{
						continue;
					}
					if (s.StartsWith("hudGlobal=") || s.StartsWith("hudMain=") || s.StartsWith("hudRes=") || s.StartsWith("hudArch=") || s.StartsWith("hudSync="))
					{
						continue;
					}
					lines.Add(s);
				}
				lines.Add("hudGlobal=" + global.ToString("F2", System.Globalization.CultureInfo.InvariantCulture));
				lines.Add("hudMain=" + main.ToString("F2", System.Globalization.CultureInfo.InvariantCulture));
				lines.Add("hudRes=" + res.ToString("F2", System.Globalization.CultureInfo.InvariantCulture));
				lines.Add("hudArch=" + arch.ToString("F2", System.Globalization.CultureInfo.InvariantCulture));
				lines.Add("hudSync=" + (sync ? "1" : "0"));
				File.WriteAllText(path, string.Join("\n", lines) + "\n");
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] hud zones not saved: " + e.Message);
			}
		}

		private static void Load()
		{
			try
			{
				string path = Path.Combine(AppContext.BaseDirectory, "portui.txt");
				if (!File.Exists(path))
				{
					return;
				}
				foreach (string line in File.ReadAllLines(path))
				{
					string[] parts = line.Split('=');
					if (parts.Length != 2)
					{
						continue;
					}
					string k = parts[0].Trim();
					string v = parts[1].Trim();
					float f;
					if (!float.TryParse(v, System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out f))
					{
						continue;
					}
					if (k == "hudGlobal")
					{
						global = Mathf.Clamp(f, 0.5f, 1.5f);
					}
					else if (k == "hudMain")
					{
						main = Mathf.Clamp(f, 0.5f, 1.5f);
					}
					else if (k == "hudRes")
					{
						res = Mathf.Clamp(f, 0.5f, 1.5f);
					}
					else if (k == "hudArch")
					{
						arch = Mathf.Clamp(f, 0.5f, 1.5f);
					}
					else if (k == "hudSync")
					{
						sync = f > 0.5f;
					}
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] hud zones: could not read portui.txt: " + e.Message);
			}
		}

		private static void TryPatch(Harmony harmony, Type type, string name, string before, string after)
		{
			try
			{
				MethodInfo m = AccessTools.Method(type, name);
				if (m == null)
				{
					Console.WriteLine("[mobile] hud zones: " + type.Name + "." + name + " not found");
					return;
				}
				harmony.Patch(m, prefix: new HarmonyMethod(typeof(HudZones), before), finalizer: new HarmonyMethod(typeof(HudZones), after));
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] hud zones: " + type.Name + "." + name + " not patched: " + e.Message);
			}
		}

		private static void Push(float s, float ax, float ay)
		{
			Matrix4x4 old = GUI.matrix;
			stack.Add(old);
			if (Mathf.Abs(s - 1f) < 0.001f)
			{
				return;
			}
			Matrix4x4 t = Matrix4x4.TRS(new Vector3(ax * (1f - s), ay * (1f - s), 0f), Quaternion.identity, new Vector3(s, s, 1f));
			GUI.matrix = old * t;
		}

		private static void Pop()
		{
			if (stack.Count == 0)
			{
				return;
			}
			GUI.matrix = stack[stack.Count - 1];
			stack.RemoveAt(stack.Count - 1);
		}

		// bottom-right controls: anchor the bottom-right corner of the interface
		public static void BeforeGlobal()
		{
			Push(global, UI.screenWidth, UI.screenHeight);
		}

		// alerts column above the bottom-right controls: only when "sync" is on
		public static void BeforeAlerts()
		{
			Push(sync ? global : 1f, UI.screenWidth, UI.screenHeight);
		}

		// top-left resource readout: anchor the top-left corner
		public static void BeforeRes()
		{
			Push(res, 0f, 0f);
		}

		// bottom main menu bar: anchor the bottom-centre
		public static void BeforeMain()
		{
			Push(main, UI.screenWidth * 0.5f, UI.screenHeight);
		}

		public static void BeforeWindowOnGUI(Window __instance)
		{
			bool on = __instance is MainTabWindow_Architect && Mathf.Abs(arch - 1f) > 0.001f;
			archStack.Add(on);
			if (on)
			{
				Push(arch, 0f, UI.screenHeight);
			}
		}

		public static void AfterWindowOnGUI()
		{
			if (archStack.Count == 0)
			{
				return;
			}
			bool on = archStack[archStack.Count - 1];
			archStack.RemoveAt(archStack.Count - 1);
			if (on)
			{
				Pop();
			}
		}

		public static void AfterGlobal()
		{
			Pop();
		}
	}
}
