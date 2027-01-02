using System;
using System.Reflection;
using HarmonyLib;

namespace PortHooks
{
	/// <summary>
	/// Drops the engine's non-power-of-two mipmap warning before Verse.Log.Warning records it: it is harmless for the
	/// port's texture path (the engine resamples), appears dozens to hundreds of times and can trip automatic log
	/// popups. Only messages containing one of the exact phrases are skipped; every other warning is unchanged.
	/// </summary>
	public static class LogFilter
	{
		private static bool patched;

		public static void Start()
		{
			try
			{
				AppDomain.CurrentDomain.AssemblyLoad += (sender, args) => TryPatch(args.LoadedAssembly);
				foreach (Assembly assembly in AppDomain.CurrentDomain.GetAssemblies())
				{
					TryPatch(assembly);
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[port17] log filter: not watched: " + e.Message);
			}
		}

		private static void TryPatch(Assembly assembly)
		{
			if (patched || assembly.GetName().Name != "Assembly-CSharp")
			{
				return;
			}
			patched = true;
			try
			{
				MethodInfo warning = assembly.GetType("Verse.Log")?.GetMethod("Warning", BindingFlags.Public | BindingFlags.Static, null, new[] { typeof(string) }, null);
				if (warning != null)
				{
					new Harmony("port17.logfilter").Patch(warning, prefix: new HarmonyMethod(typeof(LogFilter), nameof(BeforeWarning)));
					Console.WriteLine("[port17] log filter: mipmap warnings suppressed");
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[port17] log filter: patch failed: " + e.Message);
			}
		}

		public static bool BeforeWarning(string text)
		{
			if (text != null && (text.IndexOf("reduced mipmap count", StringComparison.OrdinalIgnoreCase) >= 0
				|| text.IndexOf("non-power-of-two dimensions", StringComparison.OrdinalIgnoreCase) >= 0))
			{
				return false;
			}
			return true;
		}
	}
}
