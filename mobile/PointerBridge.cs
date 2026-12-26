using System;
using System.Globalization;
using System.IO;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// 蓝牙/物理鼠标：Java 用 requestPointerCapture 把系统的鼠标指针藏起来（那个圆环），鼠标事件变成相对位移
	/// 写到 game/portmouse.txt；这里每帧读，维护一个自己的光标（界面单位），用 Pad 的 Inject 注入光标位置 /
	/// 左右中键 / 滚轮（和虚拟按键的鼠标模式同一套），光标由 PadRender 在 PointerBridge.Cursor 处画贴纸。
	/// 捕获的开始/结束由 Java 写 "c 1"/"c 0"。
	/// </summary>
	internal static class PointerBridge
	{
		private static string path;
		private static long offset;
		private static bool active;
		private static bool inited;
		private static int logCount;

		public static Vector2 Cursor;
		public static bool Active { get { return active; } }

		private static string PathFor
		{
			get
			{
				if (path == null)
				{
					path = Path.Combine(AppContext.BaseDirectory, "portmouse.txt");
				}
				return path;
			}
		}

		public static void Start()
		{
			if (inited)
			{
				return;
			}
			inited = true;
			try
			{
				if (File.Exists(PathFor))
				{
					File.Delete(PathFor);
				}
			}
			catch (Exception)
			{
			}
			offset = 0;
		}

		private static void ResetCursor()
		{
			try
			{
				Cursor = UI.MousePositionOnUIInverted;
				if (Cursor.x < 1f || Cursor.y < 1f || Cursor.x > UI.screenWidth - 1f || Cursor.y > UI.screenHeight - 1f)
				{
					Cursor = new Vector2(UI.screenWidth * 0.5f, UI.screenHeight * 0.5f);
				}
			}
			catch (Exception)
			{
				Cursor = new Vector2(UI.screenWidth * 0.5f, UI.screenHeight * 0.5f);
			}
		}

		/// <summary>Every frame, from Touch.Update.</summary>
		public static void Update()
		{
			if (!inited)
			{
				Start();
			}
			try
			{
				string p = PathFor;
				if (!File.Exists(p))
				{
					return;
				}
				FileInfo fi = new FileInfo(p);
				long len = fi.Length;
				if (len < offset)
				{
					offset = 0;
				}
				if (len == offset)
				{
					return;
				}
				byte[] buf;
				int n;
				using (FileStream fs = new FileStream(p, FileMode.Open, FileAccess.Read, FileShare.ReadWrite))
				{
					fs.Seek(offset, SeekOrigin.Begin);
					long want = len - offset;
					if (want > 65536)
					{
						want = 65536;
					}
					buf = new byte[(int)want];
					n = fs.Read(buf, 0, buf.Length);
				}
				if (n <= 0)
				{
					return;
				}
				int lastNl = -1;
				for (int i = n - 1; i >= 0; i--)
				{
					if (buf[i] == (byte)'\n')
					{
						lastNl = i;
						break;
					}
				}
				if (lastNl < 0)
				{
					return;
				}
				offset += lastNl + 1;
				Handle(System.Text.Encoding.UTF8.GetString(buf, 0, lastNl + 1));
			}
			catch (Exception e)
			{
				if (logCount++ < 5)
				{
					Console.WriteLine("[mobile] pointer bridge: " + e.GetType().Name + ": " + e.Message);
				}
			}
		}

		private static void Handle(string text)
		{
			foreach (string raw in text.Split('\n'))
			{
				string line = raw.Trim();
				if (line.Length == 0)
				{
					continue;
				}
				try
				{
					if (line[0] == 'c')
					{
						bool now = line.Length > 1 && line[1] == '1';
						if (now && !active)
						{
							ResetCursor();
							Inject.Move(Cursor * Pad.Scale);
						}
						active = now;
						if (logCount++ < 8)
						{
							Console.WriteLine("[mobile] pointer bridge: capture " + (now ? "on" : "off"));
						}
					}
					else if (line[0] == 'x' && active)
					{
						string[] p = line.Split(' ');
						float dx = float.Parse(p[1], CultureInfo.InvariantCulture);
						float dy = float.Parse(p[2], CultureInfo.InvariantCulture);
						float s = Mathf.Max(0.01f, Pad.Scale);
						Cursor.x = Mathf.Clamp(Cursor.x + dx / s, 0f, UI.screenWidth);
						Cursor.y = Mathf.Clamp(Cursor.y + dy / s, 0f, UI.screenHeight);
						Inject.Move(Cursor * Pad.Scale);
					}
					else if (line[0] == 'b' && active)
					{
						string[] p = line.Split(' ');
						int b = int.Parse(p[1]);
						bool down = p[2] == "1";
						Inject.Mouse(b, down);
					}
					else if (line[0] == 's' && active)
					{
						string[] p = line.Split(' ');
						float v = float.Parse(p[1], CultureInfo.InvariantCulture);
						Inject.Scroll(v);
					}
				}
				catch (Exception)
				{
				}
			}
		}
	}
}
