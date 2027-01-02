using System;
using System.IO;
using System.IO.Hashing;

namespace PortHooks
{
	// ASC1 stays readable. ASC2 also checks the key, colour space, and encoded bytes.
	internal static class AstcCache
	{
		private const uint Legacy = 0x31435341, Current = 0x32435341;
		private const int Header = 20, Trailer = 8;

		private static int LevelSize(int width, int height, int level)
		{
			long x = (Math.Max(1, width >> level) + 3L) / 4;
			long y = (Math.Max(1, height >> level) + 3L) / 4;
			long bytes = x * y * 16;
			if (bytes > int.MaxValue) throw new InvalidDataException("oversized ASTC level");
			return (int)bytes;
		}

		internal static long Size(int width, int height, int count)
		{
			if (width < 1 || height < 1 || count < 1 || count > 31 || (Math.Max(width, height) >> (count - 1)) == 0)
				throw new InvalidDataException("invalid ASTC dimensions");
			long size = Header + Trailer;
			for (int i = 0; i < count; ++i) size += LevelSize(width, height, i);
			return size;
		}

		private static XxHash3 Start(ulong key, int width, int height, int count, bool srgb)
		{
			var hash = new XxHash3(unchecked((long)key));
			Span<byte> header = stackalloc byte[16];
			BitConverter.TryWriteBytes(header, width);
			BitConverter.TryWriteBytes(header.Slice(4), height);
			BitConverter.TryWriteBytes(header.Slice(8), count);
			BitConverter.TryWriteBytes(header.Slice(12), srgb ? 1 : 0);
			hash.Append(header);
			return hash;
		}

		internal static byte[][] Read(BinaryReader input, ulong key, int width, int height, int count, out bool srgb)
		{
			uint magic = input.ReadUInt32();
			if ((magic != Current && magic != Legacy) || input.ReadInt32() != width ||
				input.ReadInt32() != height || input.ReadInt32() != count)
				throw new InvalidDataException("ASTC header");
			uint flags = input.ReadUInt32();
			long expected = Size(width, height, count) - (magic == Legacy ? Trailer : 0);
			if (flags > 1 || input.BaseStream.Length != expected)
				throw new InvalidDataException("ASTC flags or length");
			srgb = flags == 1;
			var hash = magic == Current ? Start(key, width, height, count, srgb) : null;
			var data = new byte[count][];
			for (int i = 0; i < count; i++)
			{
				int length = LevelSize(width, height, i);
				data[i] = input.ReadBytes(length);
				if (data[i].Length != length) throw new EndOfStreamException();
				hash?.Append(data[i]);
			}
			if (hash != null && input.ReadUInt64() != hash.GetCurrentHashAsUInt64())
				throw new InvalidDataException("ASTC checksum");
			return data;
		}

		internal static void Write(BinaryWriter output, ulong key, int width, int height, bool srgb, byte[][] data)
		{
			Size(width, height, data.Length);
			var hash = Start(key, width, height, data.Length, srgb);
			output.Write(Current);
			output.Write(width);
			output.Write(height);
			output.Write(data.Length);
			output.Write(srgb ? 1 : 0);
			for (int i = 0; i < data.Length; ++i)
			{
				if (data[i] == null || data[i].Length != LevelSize(width, height, i))
					throw new InvalidDataException("ASTC level " + i);
				hash.Append(data[i]);
				output.Write(data[i]);
			}
			output.Write(hash.GetCurrentHashAsUInt64());
		}
	}
}
