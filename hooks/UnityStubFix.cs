using System;
using System.Reflection;
using HarmonyLib;

namespace PortHooks
{
	/// <summary>
	/// UnityStubs' UnityEngine.Object.set_hideFlags is a stub that throws ("Stub!"). Developer tools and some mods call it;
	/// the port has no hideFlags storage behind it, so the setter is made a harmless no-op instead of an error. The
	/// stub is only an API compatibility layer here: nothing in the engine reads hideFlags back.
	/// </summary>
	public static class UnityStubFix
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
				Console.WriteLine("[port17] UnityStubs hideFlags: not watched: " + e.Message);
			}
		}

		private static void TryPatch(Assembly assembly)
		{
			if (patched || assembly.GetName().Name != "UnityStubs")
			{
				return;
			}
			patched = true;
			try
			{
				Type obj = assembly.GetType("UnityEngine.Object");
				Type flags = assembly.GetType("UnityEngine.HideFlags");
				MethodInfo setter = obj != null && flags != null
					? obj.GetMethod("set_hideFlags", BindingFlags.Public | BindingFlags.Instance, null, new[] { flags }, null)
					: null;
				if (setter != null)
				{
					new Harmony("port17.unitystubfix").Patch(setter, prefix: new HarmonyMethod(typeof(UnityStubFix), nameof(BeforeSetHideFlags)));
					Console.WriteLine("[port17] UnityStubs hideFlags setter ignored (stub)");
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[port17] UnityStubs hideFlags patch failed: " + e.Message);
			}
		}

		public static bool BeforeSetHideFlags()
		{
			return false;
		}
	}
}
