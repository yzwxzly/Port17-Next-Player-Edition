using System;
using System.Reflection;
using HarmonyLib;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// 蓝牙/物理鼠标时关掉游戏自己的光标（Verse.CustomCursor，1.7 默认开着：引擎自己画的那个箭头/圆环），
	/// 这样屏幕上只剩我们的鼠标贴纸（PadRender.DrawHardwareCursorSticker）。贴纸关了或切回虚拟鼠标时把游戏的
	/// 光标恢复回来。全部反射调用，找不到就安静跳过（不影响别的功能）。
	/// </summary>
	internal static class CursorSticker
	{
		private static bool inited, found = true, applied;
		private static bool originalPref = true;
		private static MethodInfo activate, deactivate;
		private static PropertyInfo prefProp;
		private static int nextCheck;
		private static int logCount;

		private static string MarkerPath
		{
			get { return System.IO.Path.Combine(AppContext.BaseDirectory, "portcursor.txt"); }
		}

		private static bool MarkerForced()
		{
			try
			{
				return System.IO.File.Exists(MarkerPath) && System.IO.File.ReadAllText(MarkerPath).Trim() == "forced";
			}
			catch (Exception)
			{
				return false;
			}
		}

		private static void SetMarker(bool forced)
		{
			try
			{
				if (forced)
				{
					System.IO.File.WriteAllText(MarkerPath, "forced");
				}
				else if (System.IO.File.Exists(MarkerPath))
				{
					System.IO.File.Delete(MarkerPath);
				}
			}
			catch (Exception)
			{
			}
		}

		private static void Init()
		{
			if (inited)
			{
				return;
			}
			inited = true;
			try
			{
				Type cc = AccessTools.TypeByName("Verse.CustomCursor");
				prefProp = typeof(Prefs).GetProperty("CustomCursorEnabled", BindingFlags.Static | BindingFlags.Public | BindingFlags.NonPublic);
				if (cc != null)
				{
					activate = cc.GetMethod("Activate", BindingFlags.Static | BindingFlags.Public | BindingFlags.NonPublic);
					deactivate = cc.GetMethod("Deactivate", BindingFlags.Static | BindingFlags.Public | BindingFlags.NonPublic);
				}
				if (prefProp != null)
				{
					originalPref = (bool)prefProp.GetValue(null, null);
					// 不改之前我们自己关过它几次（Prefs.xml 里可能已经是 false，而且没有标记）：贴纸关掉时一律恢复成
					// 游戏光标开着（RimWorld 的默认），玩家真要关可以在 选项 里自己再关。
					originalPref = true;
				}
				if (activate == null && prefProp == null)
				{
					found = false;
				}
				Console.WriteLine("[mobile] cursor sticker: CustomCursor=" + (cc != null) + " prefs=" + (prefProp != null) + " original=" + originalPref);
			}
			catch (Exception e)
			{
				found = false;
				Console.WriteLine("[mobile] cursor sticker: not available (" + e.Message + ")");
			}
		}

		/// <summary>Every frame, from Touch.Update.</summary>
		public static void Update()
		{
			if (!found)
			{
				return;
			}
			if (UnityEngine.Time.frameCount < nextCheck)
			{
				return;
			}
			nextCheck = UnityEngine.Time.frameCount + 15;
			Init();
			if (!found)
			{
				return;
			}
			bool want = false;
			try
			{
				PadSettings s = PadStore.St;
				want = s != null && s.enabled && s.useCursor && s.cursorOnMouse && InputMode.Mouse && !Pad.On;
			}
			catch (Exception)
			{
			}
			bool changed = want != applied;
			applied = want;
			if (!want && !changed)
			{
				return;
			}
			try
			{
				// Every check while it is wanted: the game turns its own cursor back on at times (a new screen for
				// one), so Prefs.CustomCursorEnabled = false (the "禁用游戏鼠标指针" switch) is put again each time.
				if (want)
				{
					if (changed)
					{
						SetMarker(true);
					}
					if (prefProp != null)
					{
						prefProp.SetValue(null, false, null);
					}
					if (deactivate != null)
					{
						deactivate.Invoke(null, null);
					}
				}
				else
				{
					if (prefProp != null)
					{
						prefProp.SetValue(null, originalPref, null);
					}
					if (originalPref && activate != null)
					{
						activate.Invoke(null, null);
					}
					SetMarker(false);
				}
				if (logCount++ < 6)
				{
					Console.WriteLine("[mobile] cursor sticker: game cursor " + (want ? "off (sticker only)" : "back on"));
				}
			}
			catch (Exception e)
			{
				if (logCount++ < 6)
				{
					Console.WriteLine("[mobile] cursor sticker: " + e.GetType().Name + ": " + e.Message);
				}
			}
		}
	}
}
