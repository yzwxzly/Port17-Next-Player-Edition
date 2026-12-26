// Ported from VirtualPad 1.3.0 (MIT) LayoutIO.cs
using System;
using System.Collections.Generic;
using System.Text;
using UnityEngine;
using Verse;

namespace PortMobile
{
    // Clipboard JSON for layout sharing. Format is a flat array description so
    // it stays readable and easy to parse without a JSON library.
    public static class LayoutIO
    {
        static void S(StringBuilder b, string s)
        {
            if (s == null) s = "";
            b.Append('"');
            for (int i = 0; i < s.Length; i++)
            {
                char c = s[i];
                if (c == '"' || c == '\\') b.Append('\\').Append(c);
                else if (c == '\n') b.Append("\\n");
                else if (c == '\r') { }
                else b.Append(c);
            }
            b.Append('"');
        }

        static void N(StringBuilder b, float v) { b.Append(v.ToString("F4", System.Globalization.CultureInfo.InvariantCulture)); }

        public static string Export(PadSettings s)
        {
            if (s == null) return "";
            StringBuilder b = new StringBuilder();
            b.Append("{\"v\":1,\"chip\":[");
            N(b, s.chipNX); b.Append(','); N(b, s.chipNY); b.Append(',');
            N(b, s.chipScale); b.Append(','); N(b, s.chipW); b.Append(',');
            N(b, s.chipH); b.Append(','); N(b, s.chipAlpha); b.Append("],\"controls\":[");
            for (int i = 0; i < s.controls.Count; i++)
            {
                PadControl c = s.controls[i];
                if (c == null) continue;
                if (b[b.Length - 1] != '[') b.Append(',');
                b.Append('[');
                b.Append(c.kind).Append(',');
                S(b, c.label); b.Append(',');
                N(b, c.nx); b.Append(','); N(b, c.ny); b.Append(','); N(b, c.scale); b.Append(',');
                N(b, c.wScale); b.Append(','); N(b, c.hScale); b.Append(',');
                b.Append(c.style).Append(',').Append(c.tint).Append(',');
                N(b, c.sides); b.Append(','); N(b, c.rot); b.Append(',');
                S(b, c.keyName); b.Append(',');
                b.Append(c.tap ? 1 : 0).Append(',');
                b.Append(c.customColor ? 1 : 0).Append(',');
                N(b, c.cr); b.Append(','); N(b, c.cg); b.Append(','); N(b, c.cb); b.Append(','); N(b, c.ca); b.Append(',');
                b.Append(c.borderOn ? 1 : 0).Append(',');
                N(b, c.borderW); b.Append(',');
                N(b, c.borderR); b.Append(','); N(b, c.borderG); b.Append(',');
                N(b, c.borderB); b.Append(','); N(b, c.borderA); b.Append(',');
                b.Append(c.knobTint).Append(',');
                b.Append(c.knobCustom ? 1 : 0).Append(',');
                N(b, c.kcr); b.Append(','); N(b, c.kcg); b.Append(','); N(b, c.kcb); b.Append(','); N(b, c.kca);
                b.Append(',').Append(c.borderMode).Append(',');
                S(b, c.borderStyle);
                b.Append(']');
            }
            b.Append("]}");
            return b.ToString();
        }

        // ---- tiny parser ----
        struct Rd
        {
            public string s; public int i;
            public char Cur { get { return i < s.Length ? s[i] : '\0'; } }
            public void Ws() { while (i < s.Length && char.IsWhiteSpace(s[i])) i++; }
            public bool Eat(char c) { Ws(); if (Cur != c) return false; i++; return true; }
            public string Str()
            {
                Ws();
                if (Cur != '"') throw new Exception("str");
                i++;
                StringBuilder b = new StringBuilder();
                while (i < s.Length)
                {
                    char c = s[i++];
                    if (c == '"') return b.ToString();
                    if (c == '\\' && i < s.Length)
                    {
                        char d = s[i++];
                        if (d == 'n') b.Append('\n');
                        else b.Append(d);
                    }
                    else b.Append(c);
                }
                throw new Exception("eof");
            }
            public float F()
            {
                Ws();
                int st = i;
                while (i < s.Length && (char.IsDigit(s[i]) || s[i] == '-' || s[i] == '.' || s[i] == '+' || s[i] == 'e' || s[i] == 'E')) i++;
                return float.Parse(s.Substring(st, i - st), System.Globalization.CultureInfo.InvariantCulture);
            }
        }

        static PadControl ReadControl(Rd r)
        {
            PadControl c = new PadControl();
            r.Eat('[');
            c.kind = (int)r.F(); r.Eat(',');
            c.label = r.Str(); r.Eat(',');
            c.nx = r.F(); r.Eat(',');
            c.ny = r.F(); r.Eat(',');
            c.scale = r.F(); r.Eat(',');
            c.wScale = r.F(); r.Eat(',');
            c.hScale = r.F(); r.Eat(',');
            c.style = (int)r.F(); r.Eat(',');
            c.tint = (int)r.F(); r.Eat(',');
            c.sides = r.F(); r.Eat(',');
            c.rot = r.F(); r.Eat(',');
            c.keyName = r.Str(); r.Eat(',');
            c.tap = r.F() > 0.5f; r.Eat(',');
            c.customColor = r.F() > 0.5f; r.Eat(',');
            c.cr = r.F(); r.Eat(','); c.cg = r.F(); r.Eat(','); c.cb = r.F(); r.Eat(','); c.ca = r.F(); r.Eat(',');
            c.borderOn = r.F() > 0.5f; r.Eat(',');
            c.borderW = r.F(); r.Eat(',');
            c.borderR = r.F(); r.Eat(','); c.borderG = r.F(); r.Eat(','); c.borderB = r.F(); r.Eat(','); c.borderA = r.F(); r.Eat(',');
            c.knobTint = (int)r.F(); r.Eat(',');
            c.knobCustom = r.F() > 0.5f; r.Eat(',');
            c.kcr = r.F(); r.Eat(','); c.kcg = r.F(); r.Eat(','); c.kcb = r.F(); r.Eat(','); c.kca = r.F();
            // optional trailing fields (older exports have none): borderMode, borderStyle
            r.Ws();
            if (r.Cur == ',')
            {
                r.Eat(',');
                c.borderMode = (int)r.F();
                r.Ws();
                if (r.Cur == ',') { r.Eat(','); c.borderStyle = r.Str(); }
            }
            r.Eat(']');
            c.CaptureDefaults();
            return c;
        }

        public static bool Import(string text, PadSettings s, out string msg)
        {
            msg = null;
            if (s == null || string.IsNullOrEmpty(text)) { msg = "empty"; return false; }
            try
            {
                Rd r = new Rd(); r.s = text; r.i = 0;
                r.Eat('{'); 
                // skip "v":1
                while (r.Cur != '[') { if (r.Cur == '\0') throw new Exception("eof"); r.i++; }
                List<float> chip = new List<float>();
                r.Eat('[');
                for (int k = 0; k < 6; k++)
                {
                    chip.Add(r.F());
                    if (k < 5) r.Eat(',');
                }
                r.Eat(']');
                while (r.Cur != '[') { if (r.Cur == '\0') throw new Exception("eof"); r.i++; }
                List<PadControl> list = new List<PadControl>();
                r.Eat('[');
                r.Ws();
                if (r.Cur == ']') { r.Eat(']'); }
                else
                {
                    while (true)
                    {
                        list.Add(ReadControl(r));
                        r.Ws();
                        if (r.Cur == ',') { r.Eat(','); continue; }
                        if (r.Cur == ']') { r.Eat(']'); break; }
                        throw new Exception("list");
                    }
                }
                if (list.Count == 0) { msg = "nohit"; return false; }
                s.controls = list;
                s.listMigrated = true;
                s.chipNX = chip[0]; s.chipNY = chip[1]; s.chipScale = chip[2];
                s.chipW = chip[3]; s.chipH = chip[4]; s.chipAlpha = chip[5];
                return true;
            }
            catch (Exception e)
            {
                msg = e.Message;
                return false;
            }
        }
    }
}
