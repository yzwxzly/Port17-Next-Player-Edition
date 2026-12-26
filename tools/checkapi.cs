using System;
using System.Collections.Generic;
using System.Linq;
using Mono.Cecil;
using Mono.Cecil.Cil;

// 检查 PortMobile.dll 在 IL 里绑定到的游戏/移植层成员，在目标引用集里是否都还在。
// 用法: checkapi <PortMobile.dll> <引用目录> [额外目录...]
internal static class CheckApi
{
	private static int Main(string[] args)
	{
		if (args.Length < 2)
		{
			Console.WriteLine("用法: checkapi <PortMobile.dll> <引用目录> [额外目录...]");
			return 2;
		}
		var resolver = new DefaultAssemblyResolver();
		for (int i = 1; i < args.Length; i++)
		{
			resolver.AddSearchDirectory(args[i]);
		}
		var reader = new ReaderParameters { AssemblyResolver = resolver, InMemory = true };
		using (var module = ModuleDefinition.ReadModule(args[0], reader))
		{
			var refs = new Dictionary<string, MemberReference>();
			foreach (TypeDefinition type in module.Types)
			{
				Collect(type, refs);
			}
			int checkedCount = 0, missing = 0;
			var byAssembly = new Dictionary<string, int>();
			foreach (MemberReference m in refs.Values.OrderBy(r => r.FullName))
			{
				string scope = Scope(m);
				if (scope == null || scope == "PortMobile" || scope.StartsWith("System") || scope.StartsWith("Microsoft"))
				{
					continue;
				}
				checkedCount++;
				try
				{
					if (m is TypeReference tr)
					{
						tr.Resolve();
					}
					else if (m is MethodReference mr)
					{
						mr.Resolve();
					}
					else if (m is FieldReference fr)
					{
						fr.Resolve();
					}
				}
				catch (Exception)
				{
					missing++;
					byAssembly.TryGetValue(scope, out int n);
					byAssembly[scope] = n + 1;
					if (missing <= 40)
					{
						Console.WriteLine("缺: [" + scope + "] " + m.FullName);
					}
				}
			}
			Console.WriteLine("[checkapi] 检查 " + checkedCount + " 个外部成员，缺失 " + missing);
			foreach (var kv in byAssembly)
			{
				Console.WriteLine("  " + kv.Key + ": " + kv.Value);
			}
		}
		return 0;
	}

	private static void Collect(TypeDefinition type, Dictionary<string, MemberReference> refs)
	{
		foreach (MethodDefinition method in type.Methods)
		{
			if (!method.HasBody)
			{
				continue;
			}
			foreach (Instruction instr in method.Body.Instructions)
			{
				if (instr.Operand is MemberReference m)
				{
					refs[m.FullName] = m;
				}
				else if (instr.Operand is TypeReference t)
				{
					refs[t.FullName] = t;
				}
			}
		}
		foreach (TypeDefinition nested in type.NestedTypes)
		{
			Collect(nested, refs);
		}
	}

	private static string Scope(MemberReference m)
	{
		TypeReference decl = m.DeclaringType;
		if (decl?.Scope is AssemblyNameReference a)
		{
			return a.Name;
		}
		return decl?.Scope?.ToString();
	}
}
