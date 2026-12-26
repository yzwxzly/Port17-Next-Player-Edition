using System;
using System.Collections.Generic;
using Mono.Cecil;

// 把游戏程序集里“静态 readonly 但会被写”的字段改成可写，等价于 patch.dll 在 build/game 上做的事
// （patch/Patch.cs：static initonly 且无常量值的字段 IsInitOnly = false）。
// 用法: fixrefs <输入 dll> <输出 dll>
internal static class FixRefs
{
	private static int Main(string[] args)
	{
		if (args.Length != 2)
		{
			Console.WriteLine("用法: fixrefs <in.dll> <out.dll>");
			return 2;
		}
		var resolver = new DefaultAssemblyResolver();
		resolver.AddSearchDirectory(System.IO.Path.GetDirectoryName(System.IO.Path.GetFullPath(args[0])));
		var reader = new ReaderParameters { InMemory = true, ReadWrite = false, AssemblyResolver = resolver };
		using (var module = ModuleDefinition.ReadModule(args[0], reader))
		{
			int cleared = 0;
			foreach (TypeDefinition type in module.Types)
			{
				Clear(type, ref cleared);
			}
			module.Write(args[1]);
			Console.WriteLine("[fixrefs] " + args[0] + " -> " + args[1] + "，清除 initonly 字段 " + cleared + " 个");
		}
		return 0;
	}

	private static void Clear(TypeDefinition type, ref int cleared)
	{
		foreach (FieldDefinition f in type.Fields)
		{
			if (f.IsStatic && f.IsInitOnly && !f.HasConstant)
			{
				f.IsInitOnly = false;
				cleared++;
			}
		}
		foreach (TypeDefinition nested in type.NestedTypes)
		{
			Clear(nested, ref cleared);
		}
	}
}
