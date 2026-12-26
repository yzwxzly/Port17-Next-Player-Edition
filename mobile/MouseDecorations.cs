using System;
using System.Collections;
using System.Collections.Generic;
using System.Reflection;
using HarmonyLib;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// Windows that only go along with the pointer: a tool's icon and text beside the pointer (GenUI.DrawMouseAttachment,
	/// the text one 200 x 9999 units below and right of it) and tooltips (ActiveTip). With a mouse they are always just
	/// off the pointer, so they never get a click. On a touch screen the pointer stays where the last finger was, and
	/// the next touch below or right of it landed in such a window: the engine gives a press to the topmost window that
	/// holds it, and the tap was lost (with a tool selected, the Architect menu's categories on that side and the tool
	/// buttons below did nothing on the first tap). Here they are left out when the engine looks for the window under
	/// the pointer, and when the touch layer does.
	/// </summary>
	internal static class MouseDecorations
	{
		private static IList lastWindows;
		private static FieldInfo windowsField;
		private static FieldInfo idField;
		private static PropertyInfo idProperty;
		private static readonly List<(int index, object item)> removed = new List<(int, object)>();
		private static readonly HashSet<int> ids = new HashSet<int>();
		private static int reports;

		private static bool dispatchReady, hitTestReady, obscuringPatched;
		private static int diagDispatch, diagHit, orderLog;
		private static Harmony padHiddenHarmony;
		private static bool padHiddenPatched, padHiddenLogged;
		private static int padHiddenRetry;

		/// <summary>Whether the pad may put a full-screen window on top: only when both passthroughs are in place.</summary>
		internal static bool SafeToFloat
		{
			get { return dispatchReady && hitTestReady && obscuringPatched; }
		}

		internal static bool DispatchReady
		{
			get { return dispatchReady; }
		}

		internal static bool HitTestReady
		{
			get { return hitTestReady; }
		}

		public static void Start(Harmony harmony)
		{
			// The two patches are installed separately: one failing must not take the other down with it.
			try
			{
				FieldInfo field = AccessTools.Field(typeof(GUI), "_lastWindows");
				lastWindows = field?.GetValue(null) as IList;
				Type pending = field?.FieldType.GetGenericArguments()[0];
				idField = pending == null ? null : AccessTools.Field(pending, "Id");
				idProperty = idField == null && pending != null ? AccessTools.Property(pending, "Id") : null;
				if (lastWindows == null || (idField == null && idProperty == null))
				{
					Console.WriteLine("[mobile] mouse decorations: the engine's window list is not as expected; left out");
					lastWindows = null;
				}
				else
				{
					harmony.Patch(AccessTools.Method(typeof(GUI), nameof(GUI.DispatchInputToWindows)), prefix: new HarmonyMethod(typeof(MouseDecorations), nameof(BeforeDispatch)), finalizer: new HarmonyMethod(typeof(MouseDecorations), nameof(AfterDispatch)));
					dispatchReady = true;
					Console.WriteLine("[mobile] dispatch passthrough installed");
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] dispatch passthrough not installed: " + e.GetType().Name + ": " + e.Message);
				lastWindows = null;
				dispatchReady = false;
			}
			// The window under a point: the pad's windows are drawing only, they must never be the answer.
			try
			{
				MethodInfo windowAt = AccessTools.Method(typeof(WindowStack), nameof(WindowStack.GetWindowAt));
				if (windowAt == null)
				{
					Console.WriteLine("[mobile] window hit test: WindowStack.GetWindowAt not found; the pad window will not be added");
					return;
				}
				ParameterInfo[] parameters = windowAt.GetParameters();
				string name = parameters.Length > 0 ? parameters[0].Name : null;
				// The original argument is reached by its name (this Harmony resolves injected arguments by name;
				// __0 is not a special name here). The name in 1.7.5005 is expected to be "pos"; a few others are
				// accepted, and when none matches the patch is skipped and PadRender keeps its window off the stack.
				string postfix = name == "pos" ? nameof(AfterWindowAtPos)
					: name == "point" ? nameof(AfterWindowAtPoint)
					: name == "p" ? nameof(AfterWindowAtP)
					: name == "position" ? nameof(AfterWindowAtPosition)
					: name == "mousePosition" ? nameof(AfterWindowAtMousePosition)
					: name == "mousePos" ? nameof(AfterWindowAtMousePos)
					: null;
				if (postfix == null)
				{
					Console.WriteLine("[mobile] window hit test: GetWindowAt's argument is named '" + name + "', which is not one of the known names; the pad window will not be added");
					return;
				}
				harmony.Patch(windowAt, postfix: new HarmonyMethod(typeof(MouseDecorations), postfix));
				hitTestReady = true;
				Console.WriteLine("[mobile] window hit test patched for the pad (argument '" + name + "')");
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] window hit test not installed: " + e.GetType().Name + ": " + e.Message);
				hitTestReady = false;
			}
			PatchObscuring(harmony);
			PatchOrdering(harmony);
			padHiddenHarmony = harmony;
			TryPatchPadHidden();
		}

		/// <summary>
		/// The mod hides the pad inside its settings screens and the options dialog by its own design
		/// (VirtualPad.Overlay.PadHiddenAt(p) is true inside those windows: Pad.HitControl then returns no control, so
		/// touches fall through to the trackpad and the keys are dead even when drawn). The pad's window now draws
		/// above every window, so the pad should be live there too: PadHiddenAt is made to always say "not hidden".
		/// Only where the pad answers changes; the game's dialogs are untouched.
		/// </summary>
		internal static bool TryPatchPadHidden()
		{
			if (padHiddenPatched || padHiddenHarmony == null)
			{
				return padHiddenPatched;
			}
			if (Time.frameCount < padHiddenRetry)
			{
				return false;
			}
			padHiddenRetry = Time.frameCount + 120;
			try
			{
				Type overlay = null;
				foreach (Assembly a in AppDomain.CurrentDomain.GetAssemblies())
				{
					if (a.GetName().Name == "VirtualPad")
					{
						overlay = a.GetType("VirtualPad.Overlay");
						break;
					}
				}
				if (overlay == null)
				{
					return false;
				}
				MethodInfo hidden = AccessTools.Method(overlay, "PadHiddenAt");
				if (hidden == null)
				{
					if (!padHiddenLogged)
					{
						padHiddenLogged = true;
						Console.WriteLine("[mobile] pad settings: VirtualPad.Overlay.PadHiddenAt not found; the pad stays hidden in the settings dialogs");
					}
					return false;
				}
				padHiddenHarmony.Patch(hidden, prefix: new HarmonyMethod(typeof(MouseDecorations), nameof(BeforePadHiddenAt)));
				padHiddenPatched = true;
				Console.WriteLine("[mobile] pad settings patch installed (PadHiddenAt)");
				return true;
			}
			catch (Exception e)
			{
				if (!padHiddenLogged)
				{
					padHiddenLogged = true;
					Console.WriteLine("[mobile] pad settings patch not installed: " + e.GetType().Name + ": " + e.Message);
				}
				return false;
			}
		}

		/// <summary>Prefix of VirtualPad.Overlay.PadHiddenAt: the pad is never treated as hidden.</summary>
		public static bool BeforePadHiddenAt(ref bool __result)
		{
			__result = false;
			return false;
		}

		/// <summary>
		/// Windows are kept sorted by layer, and inside one layer in the order they were added: the later one is
		/// drawn last, on top. The pause menu is at WindowLayer.Super like the pad's window, so opening it after the
		/// pad put it over the pad: the cursor disappeared under the menu and the keys under it could not be seen.
		/// The pad's window goes back to the end of the list (the very top, whatever the layer) whenever a window is
		/// inserted. It is still left out of the engine's hit test and dispatch list, so it covers nothing: it only
		/// draws above.
		/// </summary>
		private static void PatchOrdering(Harmony harmony)
		{
			try
			{
				MethodInfo insert = AccessTools.Method(typeof(WindowStack), "InsertAtCorrectPositionInList");
				if (insert == null)
				{
					Console.WriteLine("[mobile] window order: InsertAtCorrectPositionInList not found; the pad window keeps its place");
					return;
				}
				harmony.Patch(insert, postfix: new HarmonyMethod(typeof(MouseDecorations), nameof(AfterInsert)));
				windowsField = AccessTools.Field(typeof(WindowStack), "windows");
				Console.WriteLine("[mobile] window order patch installed (list " + (windowsField != null ? "windows" : "NOT FOUND") + ")");
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] window order patch not installed: " + e.GetType().Name + ": " + e.Message);
			}
		}

		/// <summary>
		/// Postfix of WindowStack.InsertAtCorrectPositionInList: the pad's window goes last in the list (the one
		/// WindowStack.WindowStackOnGUI copies and draws in order). The Windows property hands out a read-only view,
		/// so the private list field itself is used.
		/// </summary>
		public static void AfterInsert(WindowStack __instance)
		{
			try
			{
				Window pad = PadRender.CurrentWindow;
				if (pad == null)
				{
					return;
				}
				IList<Window> ws = windowsField != null ? windowsField.GetValue(__instance) as IList<Window> : null;
				if (ws == null)
				{
					ws = __instance.Windows as IList<Window>;
				}
				if (ws == null || ws.IsReadOnly || ws.Count == 0 || ReferenceEquals(ws[ws.Count - 1], pad))
				{
					return;
				}
				for (int i = ws.Count - 1; i >= 0; i--)
				{
					if (ReferenceEquals(ws[i], pad))
					{
						ws.RemoveAt(i);
						ws.Add(pad);
						if (orderLog < 4)
						{
							orderLog++;
							Console.WriteLine("[mobile] window order: pad window moved to the top of " + ws.Count + " windows");
						}
						return;
					}
				}
				// The pad ran out of the stack (a load cleared it): PadRender puts a new one on the next pass.
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] window order failed: " + e.GetType().Name + ": " + e.Message);
			}
		}

		/// <summary>
		/// The engine calls the game's "inline" controls (main menu, HUD, map labels: everything drawn outside a
		/// window) covered while the physical mouse is inside any GUI.Window's rect of the previous pass
		/// (IGuiBackend.InlineControlsObscured = windowContentDepth == 0 &amp;&amp; physMouseOverWindow, and
		/// ImGuiGuiBackend.BeginWindowContent records every window's rect for that). Our pad window covers the whole
		/// screen, which would make every inline control dead (the main menu unclickable while the startup popup, a
		/// real window, still worked). So its rect is left out of that record; the game's own windows still count.
		/// </summary>
		private static void PatchObscuring(Harmony harmony)
		{
			try
			{
				Type backend = AccessTools.TypeByName("RimWorldWaylith.Imgui.ImGuiGuiBackend");
				if (backend == null)
				{
					Console.WriteLine("[mobile] obscuring window: ImGuiGuiBackend not found; the pad window will not be added");
					return;
				}
				MethodInfo begin = AccessTools.Method(backend, "BeginWindowContent", new[] { typeof(Rect) });
				if (begin == null)
				{
					Console.WriteLine("[mobile] obscuring window: BeginWindowContent(Rect) not found; the pad window will not be added");
					return;
				}
				harmony.Patch(begin, prefix: new HarmonyMethod(typeof(MouseDecorations), nameof(BeforeWindowContent)));
				obscuringPatched = true;
				Console.WriteLine("[mobile] obscuring window patch installed");
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] obscuring window patch not installed: " + e.GetType().Name + ": " + e.Message);
			}
		}

		/// <summary>Prefix of ImGuiGuiBackend.BeginWindowContent: the pad's full-screen rect does not count as covering.</summary>
		public static bool BeforeWindowContent(Rect windowRect)
		{
			return !PadRender.IsPadWindowRect(windowRect);
		}

		private static int IdOf(object pendingWindow)
		{
			return (int)(idField != null ? idField.GetValue(pendingWindow) : idProperty.GetValue(pendingWindow));
		}

		private static bool IsPadWindow(Window w)
		{
			return w is PadRender.PadWindow;
		}

		// Postfixes for the plausible parameter names of WindowStack.GetWindowAt (the injected parameter has to carry
		// the original argument's name). Each only forwards to the real work.
		public static void AfterWindowAtPos(Vector2 pos, ref Window __result)
		{
			AfterWindowAt(pos, ref __result);
		}

		public static void AfterWindowAtPoint(Vector2 point, ref Window __result)
		{
			AfterWindowAt(point, ref __result);
		}

		public static void AfterWindowAtP(Vector2 p, ref Window __result)
		{
			AfterWindowAt(p, ref __result);
		}

		public static void AfterWindowAtPosition(Vector2 position, ref Window __result)
		{
			AfterWindowAt(position, ref __result);
		}

		public static void AfterWindowAtMousePosition(Vector2 mousePosition, ref Window __result)
		{
			AfterWindowAt(mousePosition, ref __result);
		}

		public static void AfterWindowAtMousePos(Vector2 mousePos, ref Window __result)
		{
			AfterWindowAt(mousePos, ref __result);
		}

		/// <summary>
		/// Postfix of WindowStack.GetWindowAt: a point over the pad is over the window below it (or none).
		/// The pad's windows are full-screen and topmost, so the engine's own scan stops at them and never sees the
		/// dialog under the finger; returning null instead would tell the touch layer that the point is over no window
		/// at all, and taps on dialogs would go to the map. So the scan is repeated without the pad's windows.
		/// </summary>
		private static void AfterWindowAt(Vector2 pos, ref Window __result)
		{
			if (!IsPadWindow(__result))
			{
				if (diagHit < 10)
				{
					diagHit++;
					Console.WriteLine("[mobile] hit diag: " + pos + " -> " + (__result == null ? "none" : __result.GetType().Name + " id " + __result.ID));
				}
				return;
			}
			__result = null;
			WindowStack stack = Find.WindowStack;
			if (stack == null)
			{
				return;
			}
			IList<Window> windows = stack.Windows;
			for (int i = windows.Count - 1; i >= 0; i--)
			{
				Window w = windows[i];
				if (w == null || IsPadWindow(w))
				{
					continue;
				}
				if (w.windowRect.Contains(pos))
				{
					__result = w;
					break;
				}
			}
			if (diagHit < 10)
			{
				diagHit++;
				Console.WriteLine("[mobile] hit diag: " + pos + " was pad -> " + (__result == null ? "none" : __result.GetType().Name + " id " + __result.ID) + " (stack " + windows.Count + ")");
			}
		}

		/// <summary>The window at an interface point, skipping the pad's own drawing windows (used by the touch layer).</summary>
		internal static Window WindowAt(Vector2 pos)
		{
			WindowStack stack = Find.WindowStack;
			if (stack == null)
			{
				return null;
			}
			IList<Window> windows = stack.Windows;
			for (int i = windows.Count - 1; i >= 0; i--)
			{
				Window w = windows[i];
				if (w == null || w is PadRender.PadWindow || (w is ImmediateWindow immediate && immediate.ID == UiOverlay.Id))
				{
					continue;
				}
				if (w.windowRect.Contains(pos))
				{
					return w;
				}
			}
			return null;
		}

		/// <summary>The ids (as the engine knows the windows) of the windows that go along with the pointer now.</summary>
		private static HashSet<int> Current()
		{
			ids.Clear();
			// A mod's full-screen overlay (mobile/UiOverlay.cs) takes no input either.
			if (UiOverlay.Active)
			{
				ids.Add(UiOverlay.Id);
			}
			// The built-in pad's window is drawing only: the pad takes its touches in Touch.Apply.
			WindowStack stack = Find.UIRoot?.windows;
			if (stack == null)
			{
				return ids;
			}
			IList<Window> windows = stack.Windows;
			for (int i = 0; i < windows.Count; i++)
			{
				if (windows[i] is PadRender.PadWindow || (windows[i] is ImmediateWindow immediate && FollowsPointer(immediate.doWindowFunc?.Method.DeclaringType)))
				{
					ids.Add(windows[i].ID);
				}
			}
			return ids;
		}

		private static bool FollowsPointer(Type type)
		{
			for (; type != null; type = type.DeclaringType)
			{
				if (type == typeof(GenUI) || type == typeof(ActiveTip))
				{
					return true;
				}
			}
			return false;
		}

		/// <summary>Prefix of GUI.DispatchInputToWindows: for an event that goes by the pointer's position, those windows are taken out of the engine's list for the moment.</summary>
		public static void BeforeDispatch()
		{
			removed.Clear();
			Event current = Event.current;
			if (lastWindows == null || current == null || current.rawType == EventType.KeyDown || current.rawType == EventType.KeyUp || lastWindows.Count == 0)
			{
				return;
			}
			HashSet<int> following = Current();
			if (following.Count == 0)
			{
				return;
			}
			bool ours = false;
			for (int i = lastWindows.Count - 1; i >= 0; i--)
			{
				object item = lastWindows[i];
				if (following.Contains(IdOf(item)))
				{
					if (IdOf(item) == UiOverlay.Id)
					{
						ours = true;
					}
					removed.Add((i, item));
					lastWindows.RemoveAt(i);
				}
			}
			if (diagDispatch < 10)
			{
				diagDispatch++;
				var took = new System.Text.StringBuilder();
				for (int k = 0; k < removed.Count; k++)
				{
					took.Append(IdOf(removed[k].item)).Append(' ');
				}
				var left = new System.Text.StringBuilder();
				for (int k = 0; k < lastWindows.Count && k < 8; k++)
				{
					left.Append(IdOf(lastWindows[k])).Append(' ');
				}
				Console.WriteLine("[mobile] dispatch diag #" + diagDispatch + ": " + current.rawType + ", took out [" + took + "], left [" + left + "]");
			}
			// A few lines about the overlay window, to see whether the engine had it in the list at all.
			if (UiOverlay.Active && reports < 4)
			{
				reports++;
				Console.WriteLine("[mobile] ui overlay: dispatch with " + (lastWindows.Count + removed.Count) + " windows, ours " + (ours ? "taken out" : "NOT in the list"));
			}
		}

		/// <summary>Finalizer: they go back where they were.</summary>
		public static Exception AfterDispatch(Exception __exception)
		{
			for (int k = removed.Count - 1; k >= 0; k--)
			{
				lastWindows.Insert(removed[k].index, removed[k].item);
			}
			removed.Clear();
			return __exception;
		}

		/// <summary>For the touch layer, after the windows were drawn: which of this frame's windows (in drawing order) go along with the pointer.</summary>
		public static void Mark(bool[] marks, int count)
		{
			if (lastWindows == null || lastWindows.Count != count)
			{
				Array.Clear(marks, 0, Math.Min(marks.Length, count));
				return;
			}
			HashSet<int> following = Current();
			for (int i = 0; i < count; i++)
			{
				marks[i] = following.Count > 0 && following.Contains(IdOf(lastWindows[i]));
			}
		}
	}
}
