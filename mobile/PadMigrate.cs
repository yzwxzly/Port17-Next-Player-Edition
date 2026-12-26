using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using System.Xml;
using Verse;

namespace PortMobile
{
	/// <summary>
	/// One-time import of the old VirtualPad mod's settings (Mod_VirtualPad_VirtualPadMod.xml in the config folder) so the
	/// built-in pad starts with the layout and settings the player already made in the mod. Only used when portpad.json
	/// does not exist yet.
	/// </summary>
	internal static class PadMigrate
	{
		public static bool TryImportModSettings(PadSettings s)
		{
			try
			{
				string config = GenFilePaths.ConfigFolderPath;
				if (string.IsNullOrEmpty(config)) return false;
				string path = Path.Combine(config, "Mod_VirtualPad_VirtualPadMod.xml");
				if (!File.Exists(path)) return false;
				XmlDocument doc = new XmlDocument();
				doc.Load(path);
				XmlNode root = doc.SelectSingleNode("/SettingsBlock/ModSettings");
				if (root == null) return false;
				bool any = false;
				foreach (XmlNode n in root.ChildNodes)
				{
					if (n.NodeType != XmlNodeType.Element) continue;
					string name = n.Name;
					if (name == "controls")
					{
						List<PadControl> list = ReadControls(n);
						if (list != null && list.Count > 0) { s.controls = list; s.listMigrated = true; any = true; }
						continue;
					}
					if (name == "layouts" || name == "profiles") continue; // profiles are rebuilt from controls in the built-in
					string field = name == "layouts" ? "profiles" : name;
					FieldInfo f = typeof(PadSettings).GetField(field, BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic);
					if (f == null) continue;
					if (ReadValue(f.FieldType, n, out object val)) { f.SetValue(s, val); any = true; }
				}
				if (any)
				{
					Console.WriteLine("[mobile] pad: settings imported from the VirtualPad mod (controls " + (s.controls == null ? 0 : s.controls.Count) + ")");
				}
				return any;
			}
			catch (Exception e)
			{
				Console.WriteLine("[mobile] pad: mod settings import skipped (" + e.GetType().Name + ": " + e.Message + ")");
				return false;
			}
		}

		private static List<PadControl> ReadControls(XmlNode group)
		{
			List<PadControl> list = new List<PadControl>();
			foreach (XmlNode li in group.ChildNodes)
			{
				if (li.NodeType != XmlNodeType.Element || li.Name != "li") continue;
				PadControl c = new PadControl();
				foreach (XmlNode f in li.ChildNodes)
				{
					if (f.NodeType != XmlNodeType.Element) continue;
					string fn = f.Name == "key" ? "keyName" : (f.Name == "defKey" ? "defKeyName" : f.Name);
					FieldInfo fi = typeof(PadControl).GetField(fn, BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic);
					if (fi == null) continue;
					if (ReadValue(fi.FieldType, f, out object v)) fi.SetValue(c, v);
				}
				list.Add(c);
			}
			return list;
		}

		private static bool ReadValue(Type t, XmlNode n, out object value)
		{
			value = null;
			string text = n.InnerText ?? "";
			try
			{
				if (t == typeof(float)) { value = float.Parse(text.Trim(), System.Globalization.CultureInfo.InvariantCulture); return true; }
				if (t == typeof(int)) { value = int.Parse(text.Trim(), System.Globalization.CultureInfo.InvariantCulture); return true; }
				if (t == typeof(bool)) { value = text.Trim().Equals("True", StringComparison.OrdinalIgnoreCase); return true; }
				if (t == typeof(string)) { value = text; return true; }
			}
			catch { }
			return false;
		}
	}
}
