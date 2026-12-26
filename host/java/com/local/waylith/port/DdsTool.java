package com.local.waylith.port;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * PNG to DDS (BC1 / BC3) for mod textures. The 1.7 engine loads a mod's .dds in place of the .png of the same name
 * (ModDdsLoader / ShadowedByDds in Assembly-CSharp), and a BC texture takes a quarter of the memory of RGBA8 (BC1:
 * an eighth). The compression here is a plain bounding-box encoder: fast, small code, not the best quality.
 */
final class DdsTool
{
    private DdsTool()
    {
    }

    /** Writes png's directory/name.dds. Returns false when the PNG cannot be read or is too big. */
    static boolean convert(File png, File dds)
    {
        Bitmap bmp = null;
        try
        {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bmp = BitmapFactory.decodeFile(png.getAbsolutePath(), o);
            if (bmp == null)
            {
                return false;
            }
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            if (w <= 0 || h <= 0 || w > 8192 || h > 8192)
            {
                return false;
            }
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, 0, 0, w, h);
            boolean alpha = false;
            for (int i = 0; i < px.length; i++)
            {
                if ((px[i] >>> 24) != 255)
                {
                    alpha = true;
                    break;
                }
            }
            int bw = (w + 3) / 4;
            int bh = (h + 3) / 4;
            int blockBytes = alpha ? 16 : 8;
            byte[] out = new byte[bw * bh * blockBytes];
            int pos = 0;
            int[] blk = new int[16];
            for (int by = 0; by < bh; by++)
            {
                for (int bx = 0; bx < bw; bx++)
                {
                    for (int i = 0; i < 16; i++)
                    {
                        int x = Math.min(bx * 4 + (i & 3), w - 1);
                        int y = Math.min(by * 4 + (i >> 2), h - 1);
                        blk[i] = px[y * w + x];
                    }
                    if (alpha)
                    {
                        encodeAlpha(blk, out, pos);
                        pos += 8;
                    }
                    encodeColor(blk, out, pos);
                    pos += 8;
                }
            }
            writeDds(dds, w, h, alpha ? "DXT5" : "DXT1", out);
            return true;
        }
        catch (Throwable e)
        {
            return false;
        }
        finally
        {
            if (bmp != null)
            {
                try
                {
                    bmp.recycle();
                }
                catch (Throwable ignored)
                {
                }
            }
        }
    }

    private static int rgb565(int r, int g, int b)
    {
        return ((r >> 3) << 11) | ((g >> 2) << 5) | (b >> 3);
    }

    private static int exp5(int v)
    {
        return (v << 3) | (v >> 2);
    }

    private static int exp6(int v)
    {
        return (v << 2) | (v >> 4);
    }

    /** BC1 colour block: two RGB565 endpoints + 2-bit index per pixel (4-colour mode). */
    private static void encodeColor(int[] blk, byte[] out, int pos)
    {
        int minR = 255, minG = 255, minB = 255;
        int maxR = 0, maxG = 0, maxB = 0;
        for (int i = 0; i < 16; i++)
        {
            int c = blk[i];
            int r = (c >> 16) & 0xFF;
            int g = (c >> 8) & 0xFF;
            int b = c & 0xFF;
            if (r < minR) minR = r;
            if (g < minG) minG = g;
            if (b < minB) minB = b;
            if (r > maxR) maxR = r;
            if (g > maxG) maxG = g;
            if (b > maxB) maxB = b;
        }
        int c0 = rgb565(maxR, maxG, maxB);
        int c1 = rgb565(minR, minG, minB);
        if (c0 < c1)
        {
            int t = c0;
            c0 = c1;
            c1 = t;
        }
        int r0 = exp5((c0 >> 11) & 31), g0 = exp6((c0 >> 5) & 63), b0 = exp5(c0 & 31);
        int r1 = exp5((c1 >> 11) & 31), g1 = exp6((c1 >> 5) & 63), b1 = exp5(c1 & 31);
        int[] pr = { r0, r1, (2 * r0 + r1) / 3, (r0 + 2 * r1) / 3 };
        int[] pg = { g0, g1, (2 * g0 + g1) / 3, (g0 + 2 * g1) / 3 };
        int[] pb = { b0, b1, (2 * b0 + b1) / 3, (b0 + 2 * b1) / 3 };
        long bits = 0;
        for (int i = 0; i < 16; i++)
        {
            int c = blk[i];
            int r = (c >> 16) & 0xFF;
            int g = (c >> 8) & 0xFF;
            int b = c & 0xFF;
            int best = 0;
            int bestD = Integer.MAX_VALUE;
            for (int k = 0; k < 4; k++)
            {
                int dr = r - pr[k];
                int dg = g - pg[k];
                int db = b - pb[k];
                int d = dr * dr + dg * dg + db * db;
                if (d < bestD)
                {
                    bestD = d;
                    best = k;
                }
            }
            bits |= ((long)best) << (2 * i);
        }
        out[pos] = (byte)(c0 & 0xFF);
        out[pos + 1] = (byte)((c0 >> 8) & 0xFF);
        out[pos + 2] = (byte)(c1 & 0xFF);
        out[pos + 3] = (byte)((c1 >> 8) & 0xFF);
        out[pos + 4] = (byte)(bits & 0xFF);
        out[pos + 5] = (byte)((bits >> 8) & 0xFF);
        out[pos + 6] = (byte)((bits >> 16) & 0xFF);
        out[pos + 7] = (byte)((bits >> 24) & 0xFF);
    }

    /** BC3 alpha block: two byte endpoints + 3-bit index per pixel (8-value mode when a0 > a1). */
    private static void encodeAlpha(int[] blk, byte[] out, int pos)
    {
        int minA = 255, maxA = 0;
        for (int i = 0; i < 16; i++)
        {
            int a = (blk[i] >>> 24) & 255;
            if (a < minA) minA = a;
            if (a > maxA) maxA = a;
        }
        int a0 = maxA, a1 = minA;
        int[] pal = new int[8];
        pal[0] = a0;
        pal[1] = a1;
        for (int k = 1; k <= 6; k++)
        {
            pal[1 + k] = ((7 - k) * a0 + k * a1) / 7;
        }
        long bits = 0;
        for (int i = 0; i < 16; i++)
        {
            int a = (blk[i] >>> 24) & 255;
            int best = 0;
            int bestD = Integer.MAX_VALUE;
            for (int k = 0; k < 8; k++)
            {
                int d = Math.abs(a - pal[k]);
                if (d < bestD)
                {
                    bestD = d;
                    best = k;
                }
            }
            bits |= ((long)best) << (3 * i);
        }
        out[pos] = (byte)a0;
        out[pos + 1] = (byte)a1;
        for (int i = 0; i < 6; i++)
        {
            out[pos + 2 + i] = (byte)((bits >> (8 * i)) & 0xFF);
        }
    }

    private static void writeDds(File f, int w, int h, String fourcc, byte[] data) throws Exception
    {
        int bw = (w + 3) / 4;
        int bh = (h + 3) / 4;
        int linear = bw * bh * ("DXT5".equals(fourcc) ? 16 : 8);
        ByteBuffer b = ByteBuffer.allocate(128).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x20534444); // "DDS "
        b.putInt(124);        // dwSize
        b.putInt(0x1 | 0x2 | 0x4 | 0x1000 | 0x80000); // caps | height | width | pixelformat | linearsize
        b.putInt(h);
        b.putInt(w);
        b.putInt(linear);
        b.putInt(0); // depth
        b.putInt(1); // mip map count
        for (int i = 0; i < 11; i++)
        {
            b.putInt(0);
        }
        b.putInt(32); // ddspf.dwSize
        b.putInt(4);  // DDPF_FOURCC
        for (int i = 0; i < 4; i++)
        {
            b.put((byte)fourcc.charAt(i));
        }
        b.putInt(0); // dwRGBBitCount
        b.putInt(0); // Rmask
        b.putInt(0); // Gmask
        b.putInt(0); // Bmask
        b.putInt(0); // Amask
        b.putInt(0x1000); // DDSCAPS_TEXTURE
        b.putInt(0);
        b.putInt(0);
        b.putInt(0);
        b.putInt(0);
        FileOutputStream fos = new FileOutputStream(f);
        BufferedOutputStream bos = new BufferedOutputStream(fos);
        try
        {
            bos.write(b.array());
            bos.write(data);
        }
        finally
        {
            bos.close();
        }
    }
}
