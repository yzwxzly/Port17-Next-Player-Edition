using System;
using System.Collections.Generic;
using System.IO;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// 局内悬浮窗：屏幕上的小 P17 圆钮（可拖动，位置存 portui.txt），点开一个面板：
	/// 界面 / HUD 缩放（打开内置调整窗口的「屏幕」页）、调整按键（调整窗口）、返回主菜单、收起。
	/// 触摸由 Pad.Handle 交给 OverlayMenu.Handle 处理（虚拟按键那一层），绘制在 PadRender 里。
	/// </summary>
	internal static class OverlayMenu
	{
		private static bool loaded;
		private static float nx = 0.035f, ny = 0.5f;
		private static bool open;
		private static int touchId = -1;
		private static int touchAction = -1;   // 0 = the button, 1..n = panel items, -2 = panel body
		private static bool moved;
		private static bool dragging;
		private static Vector2 pressPos;
		private static Vector2 startCenter;

		private const float BtnSize = 40f;
		private const float ItemH = 34f;
		private const float PanelW = 240f;
		private static string[] ItemList()
		{
			bool on = true;
			try
			{
				PadSettings s = PadStore.St;
				on = s == null || s.enabled;
			}
			catch (Exception)
			{
			}
			return new string[]
			{
				"界面 / HUD 缩放…",
				"调整按键…",
				"AI 红字排错",
				"虚拟按键：" + (on ? "开（点一下关）" : "关（点一下开）"),
				"查看日志",
				"返回主菜单",
				"收起",
			};
		}

		public static bool Open
		{
			get { return open; }
		}

		public static int ItemCount
		{
			get { return 7; }
		}

		public static string ItemText(int i)
		{
			string[] list = ItemList();
			return i >= 0 && i < list.Length ? list[i] : "";
		}

		private static void Load()
		{
			if (loaded)
			{
				return;
			}
			loaded = true;
			try
			{
				string path = System.IO.Path.Combine(AppContext.BaseDirectory, "portui.txt");
				if (File.Exists(path))
				{
					foreach (string line in File.ReadAllLines(path))
					{
						string[] parts = line.Split('=');
						if (parts.Length != 2)
						{
							continue;
						}
						string k = parts[0].Trim();
						float v;
						if (!float.TryParse(parts[1].Trim(), System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out v))
						{
							continue;
						}
						if (k == "overlayNX")
						{
							nx = Mathf.Clamp(v, 0.02f, 0.98f);
						}
						else if (k == "overlayNY")
						{
							ny = Mathf.Clamp(v, 0.02f, 0.98f);
						}
					}
				}
			}
			catch (Exception)
			{
			}
		}

		private static void Save()
		{
			try
			{
				string path = System.IO.Path.Combine(AppContext.BaseDirectory, "portui.txt");
				string text = File.Exists(path) ? File.ReadAllText(path) : "";
				var lines = new List<string>();
				foreach (string l in text.Split('\n'))
				{
					string s = l.Trim();
					if (s.Length == 0)
					{
						continue;
					}
					if (s.StartsWith("overlayNX=") || s.StartsWith("overlayNY="))
					{
						continue;
					}
					lines.Add(s);
				}
				lines.Add("overlayNX=" + nx.ToString("F3", System.Globalization.CultureInfo.InvariantCulture));
				lines.Add("overlayNY=" + ny.ToString("F3", System.Globalization.CultureInfo.InvariantCulture));
				File.WriteAllText(path, string.Join("\n", lines) + "\n");
			}
			catch (Exception)
			{
			}
		}

		public static Vector2 ButtonCenter
		{
			get
			{
				Load();
				return new Vector2(nx * UI.screenWidth, ny * UI.screenHeight);
			}
		}

		public static Rect ButtonRect
		{
			get
			{
				Vector2 c = ButtonCenter;
				return new Rect(c.x - BtnSize * 0.5f, c.y - BtnSize * 0.5f, BtnSize, BtnSize);
			}
		}

		public static Rect PanelRect
		{
			get
			{
				Rect b = ButtonRect;
				float h = ItemCount * ItemH + 16f;
				float x = Mathf.Clamp(b.x + BtnSize * 0.5f + 8f, 4f, Mathf.Max(4f, UI.screenWidth - PanelW - 4f));
				float y = Mathf.Clamp(b.y - h * 0.5f, 4f, Mathf.Max(4f, UI.screenHeight - h - 4f));
				return new Rect(x, y, PanelW, h);
			}
		}

		public static Rect ItemRect(int i)
		{
			Rect p = PanelRect;
			return new Rect(p.x + 8f, p.y + 8f + i * ItemH, p.width - 16f, ItemH - 4f);
		}

		/// <summary>From Pad.Handle (the touch layer): true when this touch belongs to the overlay.</summary>
		public static bool Handle(int type, int id, Vector2 p)
		{
			Load();
			if (touchId == id)
			{
				if (type == 2)
				{
					if (touchAction == 0)
					{
						if (!moved && (p - pressPos).sqrMagnitude > 64f)
						{
							moved = true;
							dragging = true;
						}
						if (dragging)
						{
							Vector2 c = startCenter + (p - pressPos);
							nx = Mathf.Clamp(c.x / Mathf.Max(1f, UI.screenWidth), 0.02f, 0.98f);
							ny = Mathf.Clamp(c.y / Mathf.Max(1f, UI.screenHeight), 0.02f, 0.98f);
						}
					}
					return true;
				}
				if (type >= 3)
				{
					int action = touchAction;
					bool wasMoved = moved;
					touchId = -1;
					touchAction = -1;
					moved = false;
					if (dragging)
					{
						dragging = false;
						Save();
						return true;
					}
					if (type == 3 && !wasMoved)
					{
						Tap(action);
					}
					return true;
				}
				return true;
			}
			if (type != 1)
			{
				return false;
			}
			if (ButtonRect.Contains(p))
			{
				touchId = id;
				touchAction = 0;
				moved = false;
				dragging = false;
				pressPos = p;
				startCenter = ButtonCenter;
				return true;
			}
			if (open)
			{
				for (int i = 0; i < ItemCount; i++)
				{
					if (ItemRect(i).Contains(p))
					{
						touchId = id;
						touchAction = i + 1;
						moved = false;
						dragging = false;
						pressPos = p;
						startCenter = ButtonCenter;
						return true;
					}
				}
				if (PanelRect.Contains(p))
				{
					touchId = id;
					touchAction = -2;
					moved = false;
					dragging = false;
					pressPos = p;
					startCenter = ButtonCenter;
					return true;
				}
			}
			return false;
		}

		private static void ShowLog()
		{
			try
			{
				string log = System.IO.Path.Combine(Application.persistentDataPath, "Logs", "Player.log");
				if (!File.Exists(log))
				{
					log = System.IO.Path.Combine(Application.persistentDataPath, "Player.log");
				}
				if (!File.Exists(log))
				{
					Log.Message("[P17] 找不到 Player.log：" + log);
					return;
				}
				string text;
				using (FileStream fs = new FileStream(log, FileMode.Open, FileAccess.Read, FileShare.ReadWrite))
				{
					long take = Math.Min(fs.Length, 2500L);
					fs.Seek(-take, SeekOrigin.End);
					byte[] buf = new byte[take];
					int n = fs.Read(buf, 0, (int)take);
					text = System.Text.Encoding.UTF8.GetString(buf, 0, n);
				}
				if (Find.WindowStack != null)
				{
					Find.WindowStack.Add(new Dialog_MessageBox("Player.log 末尾（最后 2500 字）：\n\n" + text, "关闭", null, null, null, "P17 · 日志", false, null, null));
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] overlay log: " + e.GetType().Name + ": " + e.Message);
				Log.Message("[P17] 读日志失败：" + e.Message);
			}
		}

		private static void Tap(int action)
		{
			if (action == 0)
			{
				open = !open;
				return;
			}
			if (action < 0)
			{
				open = false;
				return;
			}
			int item = action - 1;
			open = false;
			try
			{
				if (item == 0)
				{
					SettingsWindow.SelectTab(3);
					PadSettingsWindow.Open();
				}
				else if (item == 1)
				{
					PadSettingsWindow.Open();
				}
				else if (item == 2)
				{
					AiHelp.Run();
				}
				else if (item == 3)
				{
					PadSettings s = PadStore.St;
					if (s != null)
					{
						s.enabled = !s.enabled;
						PadStore.Save();
						Log.Message("[P17] 虚拟按键：" + (s.enabled ? "开" : "关"));
					}
				}
				else if (item == 4)
				{
					ShowLog();
				}
				else if (item == 5)
				{
					if (Find.WindowStack != null)
					{
						Find.WindowStack.Add(Dialog_MessageBox.CreateConfirmation("返回主菜单？未保存的进度会丢。", delegate
						{
							GenScene.GoToMainMenu();
						}));
					}
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] overlay: " + e.GetType().Name + ": " + e.Message);
				Log.ErrorOnce("[overlay] " + e, 772300);
			}
		}
	}
}
