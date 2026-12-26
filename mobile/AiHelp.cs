using System;
using System.IO;
using System.Net.Http;
using System.Text;
using System.Text.Json;
using System.Threading;
using UnityEngine;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// 局内 AI 红字排错（悬浮窗里的「AI 红字排错」）：读 game/ai.txt（启动器 AI 页「保存配置」写的 URL / 模型 / Key），
	/// 把 Logs/Player.log 与 Port17.log 的尾部发给接口（OpenAI 兼容 chat/completions，或 Anthropic /v1/messages），
	/// 结果在一个可滚动的窗口里（可复制）。请求在后台线程，每帧由 Touch.Update 收结果。
	/// </summary>
	internal static class AiHelp
	{
		private static bool busy;
		private static string pending;
		private static bool hasPending;
		private static string configUrl = "", configModel = "", configKey = "", configThink = "";

		public static bool Busy
		{
			get { return busy; }
		}

		private static string ConfigPath
		{
			get { return Path.Combine(AppContext.BaseDirectory, "ai.txt"); }
		}

		private static void LoadConfig()
		{
			configUrl = configModel = configKey = configThink = "";
			try
			{
				if (!File.Exists(ConfigPath))
				{
					return;
				}
				foreach (string line in File.ReadAllLines(ConfigPath))
				{
					int eq = line.IndexOf('=');
					if (eq <= 0)
					{
						continue;
					}
					string k = line.Substring(0, eq).Trim();
					string v = line.Substring(eq + 1).Trim();
					if (k == "aiUrl")
					{
						configUrl = v;
					}
					else if (k == "aiModel")
					{
						configModel = v;
					}
					else if (k == "aiKey")
					{
						configKey = v;
					}
					else if (k == "aiThink")
					{
						configThink = v;
					}
				}
			}
			catch (Exception)
			{
			}
		}

		private static string Tail(string path, int max)
		{
			try
			{
				if (!File.Exists(path))
				{
					return "";
				}
				string text = File.ReadAllText(path);
				return text.Length > max ? text.Substring(text.Length - max) : text;
			}
			catch (Exception)
			{
				return "";
			}
		}

		public static void Run()
		{
			if (busy)
			{
				Console.WriteLine("[ai help] still busy");
				return;
			}
			busy = true;
			LoadConfig();
			Thread t = new Thread(Work);
			t.IsBackground = true;
			t.Start();
		}

		private static void Work()
		{
			try
			{
				if (configUrl.Length == 0 || configModel.Length == 0)
				{
					Finish("还没配置 AI 接口：启动器 → AI → 智能汉化 → 接口设置，填 URL / 模型 / Key 后点「保存配置」。", true);
					return;
				}
				string logDir = "";
				try
				{
					logDir = Path.GetDirectoryName(Application.consoleLogPath);
				}
				catch (Exception)
				{
				}
				if (string.IsNullOrEmpty(logDir))
				{
					Finish("找不到日志目录", true);
					return;
				}
				string playerLog = Tail(Path.Combine(logDir, "Player.log"), 14000);
				string portLog = Tail(Path.Combine(logDir, "Port17.log"), 4000);
				StringBuilder user = new StringBuilder();
				user.Append("游戏日志尾部（Player.log）：\n").Append(playerLog);
				user.Append("\n\n移植层日志尾部（Port17.log）：\n").Append(portLog);
				user.Append("\n\n请用简短中文找出红字的原因，给出最可能的一两个修复办法（改设置 / 关哪个模组 / 装哪个前置等）。");
				string system = "你是 RimWorld 移植版（Port17 / Android）的排错助手。读日志，判断报错来源，给出具体可操作的建议。";
				string answer = Ask(system, user.ToString());
				Finish(answer, false);
			}
			catch (Exception e)
			{
				Finish("AI 请求失败：" + (e.InnerException != null ? e.InnerException.Message : e.Message), true);
			}
		}

		private static string Ask(string system, string user)
		{
			bool anth = configUrl.IndexOf("anthropic.com", StringComparison.OrdinalIgnoreCase) >= 0;
			StringBuilder body = new StringBuilder();
			if (anth)
			{
				body.Append("{\"model\":").Append(Js(configModel));
				body.Append(",\"max_tokens\":2048");
				body.Append(",\"system\":").Append(Js(system));
				body.Append(",\"messages\":[{\"role\":\"user\",\"content\":").Append(Js(user)).Append("}]}");
			}
			else
			{
				body.Append("{\"model\":").Append(Js(configModel));
				body.Append(",\"stream\":false,\"messages\":[{\"role\":\"system\",\"content\":").Append(Js(system));
				body.Append("},{\"role\":\"user\",\"content\":").Append(Js(user)).Append("}]}");
				if (configThink == "low" || configThink == "medium" || configThink == "high")
				{
					body.Append(",\"reasoning_effort\":\"").Append(configThink).Append("\"");
				}
				body.Append("}");
			}
			using (HttpClient client = new HttpClient { Timeout = TimeSpan.FromSeconds(120) })
			{
				HttpRequestMessage req = new HttpRequestMessage(HttpMethod.Post, configUrl);
				req.Content = new StringContent(body.ToString(), Encoding.UTF8, "application/json");
				if (configKey.Length > 0)
				{
					if (anth)
					{
						req.Headers.TryAddWithoutValidation("x-api-key", configKey);
					}
					else
					{
						req.Headers.TryAddWithoutValidation("Authorization", "Bearer " + configKey);
					}
				}
				if (anth)
				{
					req.Headers.TryAddWithoutValidation("anthropic-version", "2023-06-01");
				}
				HttpResponseMessage resp = client.SendAsync(req).GetAwaiter().GetResult();
				string text = resp.Content.ReadAsStringAsync().GetAwaiter().GetResult();
				if (!resp.IsSuccessStatusCode)
				{
					return "HTTP " + (int)resp.StatusCode + "：" + (text.Length > 400 ? text.Substring(0, 400) : text);
				}
				using (JsonDocument doc = JsonDocument.Parse(text))
				{
					JsonElement root = doc.RootElement;
					if (anth)
					{
						if (root.TryGetProperty("content", out JsonElement arr) && arr.ValueKind == JsonValueKind.Array)
						{
							StringBuilder sb = new StringBuilder();
							foreach (JsonElement item in arr.EnumerateArray())
							{
								if (item.TryGetProperty("type", out JsonElement tp) && tp.GetString() == "text" && item.TryGetProperty("text", out JsonElement tx))
								{
									sb.Append(tx.GetString());
								}
							}
							if (sb.Length > 0)
							{
								return sb.ToString();
							}
						}
					}
					else if (root.TryGetProperty("choices", out JsonElement ch) && ch.ValueKind == JsonValueKind.Array && ch.GetArrayLength() > 0)
					{
						JsonElement m = ch[0];
						if (m.TryGetProperty("message", out JsonElement msg) && msg.TryGetProperty("content", out JsonElement content))
						{
							return content.GetString() ?? "";
						}
					}
					return text;
				}
			}
		}

		private static string Js(string s)
		{
			StringBuilder b = new StringBuilder("\"");
			foreach (char c in s)
			{
				switch (c)
				{
					case '"':
						b.Append("\\\"");
						break;
					case '\\':
						b.Append("\\\\");
						break;
					case '\n':
						b.Append("\\n");
						break;
					case '\r':
						b.Append("\\r");
						break;
					case '\t':
						b.Append("\\t");
						break;
					default:
						if (c < ' ')
						{
							b.Append(' ');
						}
						else
						{
							b.Append(c);
						}
						break;
				}
			}
			b.Append("\"");
			return b.ToString();
		}

		private static void Finish(string text, bool error)
		{
			pending = text;
			hasPending = true;
			busy = false;
		}

		/// <summary>Every frame (Touch.Update): show the answer once the worker is done.</summary>
		public static void Update()
		{
			if (!hasPending)
			{
				return;
			}
			hasPending = false;
			try
			{
				string text = pending;
				pending = null;
				if (Find.WindowStack != null)
				{
					Find.WindowStack.Add(new AiResultWindow(text));
				}
			}
			catch (Exception e)
			{
				Log.ErrorOnce("[ai help] " + e, 772400);
			}
		}
	}

	/// <summary>可滚动的 AI 回答窗口（复制 / 关闭）。</summary>
	internal sealed class AiResultWindow : Window
	{
		private readonly string text;
		private Vector2 scroll;

		public AiResultWindow(string text)
		{
			this.text = text ?? "";
			doCloseX = true;
			closeOnClickedOutside = false;
			absorbInputAroundWindow = true;
			forcePause = false;
			preventCameraMotion = true;
		}

		public override Vector2 InitialSize
		{
			get { return new Vector2(Mathf.Min(920f, UI.screenWidth - 80f), Mathf.Min(700f, UI.screenHeight - 120f)); }
		}

		public override void DoWindowContents(Rect inRect)
		{
			try
			{
				Rect copyBtn = new Rect(inRect.x, inRect.yMax - 40f, 140f, 34f);
				if (Widgets.ButtonText(copyBtn, "复制"))
				{
					GUIUtility.systemCopyBuffer = text;
				}
				Rect closeBtn = new Rect(inRect.x + 150f, inRect.yMax - 40f, 140f, 34f);
				if (Widgets.ButtonText(closeBtn, "关闭"))
				{
					Close();
				}
				Rect area = new Rect(inRect.x, inRect.y, inRect.width, inRect.height - 52f);
				float h = Mathf.Max(area.height, Text.CalcHeight(text, area.width - 30f) + 30f);
				Rect view = new Rect(0f, 0f, area.width - 18f, h);
				Widgets.BeginScrollView(area, ref scroll, view);
				Widgets.Label(new Rect(0f, 0f, view.width - 6f, view.height), text);
				Widgets.EndScrollView();
			}
			catch (Exception)
			{
			}
		}
	}
}
