package com.local.waylith.port;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/**
 * 模拟局内屏幕的预览（照 1.7 的实际布局）：中间是殖民者条，左上资源列表，右边提示列，底部主菜单栏，
 * 右下角是倍速 + 视图按钮 + 日期信息，右上是教学提示。按游戏的算法：元素逻辑尺寸乘 UI 缩放变成像素；
 * 分区缩放绕各自的锚点（左上 / 下中 / 右下）再乘自己的系数。只作示意用。
 */
final class HudPreviewView extends View
{
    private float uiScale = 1.6f;
    private float fGlobal = 1f, fMain = 1f, fRes = 1f;
    private boolean sync;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    HudPreviewView(Context c)
    {
        super(c);
    }

    void update(float ui, float g, float m, float r, boolean s)
    {
        uiScale = Math.max(0.5f, ui);
        fGlobal = g;
        fMain = m;
        fRes = r;
        sync = s;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec)
    {
        int w = MeasureSpec.getSize(wSpec);
        if (w <= 0)
        {
            w = 600;
        }
        setMeasuredDimension(w, (int)(w * 0.45f));
    }

    private float k, ox, oy, LW, LH;

    private float X(float ax, float f, float x)
    {
        return ox + (ax + f * (x - ax)) * k;
    }

    private float Y(float ay, float f, float y)
    {
        return oy + (ay + f * (y - ay)) * k;
    }

    private void rect(Canvas cv, float ax, float ay, float f, float x, float y, float w, float h, int color)
    {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        cv.drawRect(X(ax, f, x), Y(ay, f, y), X(ax, f, x + w), Y(ay, f, y + h), p);
    }

    private void text(Canvas cv, float ax, float ay, float f, String s, float x, float y, float size, int color, boolean bold)
    {
        p.setColor(color);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setTextSize(Math.max(4f, size * f * k));
        cv.drawText(s, X(ax, f, x), Y(ay, f, y), p);
    }

    @Override
    protected void onDraw(Canvas cv)
    {
        try
        {
            int W = getWidth();
            int H = getHeight();
            cv.drawColor(0xFF10141A);
            float sc = Math.min(W / 2400f, H / 1080f);
            ox = (W - 2400f * sc) * 0.5f;
            oy = (H - 1080f * sc) * 0.5f;
            k = uiScale * sc;
            LW = 2400f / uiScale;
            LH = 1080f / uiScale;

            // --- the map (just colours) ---
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2B3A2A);
            cv.drawRect(ox, oy, ox + 2400f * sc, oy + 1080f * sc, p);
            mapRect(cv, sc, 0xFF33452F, 0.05f, 0.10f, 0.30f, 0.30f);
            mapRect(cv, sc, 0xFF2A3340, 0.62f, 0.04f, 0.20f, 0.18f);
            mapRect(cv, sc, 0xFF3E3527, 0.40f, 0.55f, 0.28f, 0.22f);
            mapRect(cv, sc, 0xFF2F3B2B, 0.10f, 0.62f, 0.26f, 0.20f);
            // a few blue dots (things)
            for (int i = 0; i < 10; i++)
            {
                mapRect(cv, sc, 0xFF3E7B7A, 0.06f + (i * 37 % 83) / 100f, 0.12f + (i * 53 % 73) / 100f, 0.012f, 0.02f);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f);
            p.setColor(0xFF3C4856);
            cv.drawRect(ox + 1f, oy + 1f, ox + 2400f * sc - 1f, oy + 1080f * sc - 1f, p);
            p.setStyle(Paint.Style.FILL);

            // --- colonist bar (top centre; follows the UI scale) ---
            String[] names = { "Woodward", "Lero", "Kaleun", "Niko" };
            float pw = 44f, pgap = 3f;
            float ptotal = names.length * pw + (names.length - 1) * pgap;
            float p0 = LW * 0.5f - ptotal * 0.5f;
            for (int i = 0; i < names.length; i++)
            {
                float x = p0 + i * (pw + pgap);
                rect(cv, 0f, 0f, 1f, x, 6f, pw, pw, i % 2 == 0 ? 0xFF53687A : 0xFF5B6E54);
                rect(cv, 0f, 0f, 1f, x + 5f, 11f, pw - 10f, pw - 16f, 0xFF8A7566);
                text(cv, LW * 0.5f, 0f, 1f, names[i], x - 2f, 6f + pw + 13f, 11f, 0xFFDAD4C4, false);
            }

            // --- resource readout (top-left; zone "res", anchor top-left) ---
            String[] res = { "银 0", "食物 120", "钢铁 240", "医药 12" };
            for (int i = 0; i < res.length; i++)
            {
                float y = 92f + i * 26f;
                rect(cv, 0f, 0f, fRes, 8f, y, 16f, 16f, 0xFF8A95A1);
                text(cv, 0f, 0f, fRes, res[i], 30f, y + 14f, 16f, 0xFFD6D0C0, false);
            }
            text(cv, 0f, 0f, fRes, "左上资源 " + Math.round(fRes * 100) + "%", 8f, 80f, 12f, 0xFF7FD1FF, false);

            // --- alerts (right; anchor bottom-right; follow the corner when sync is on) ---
            float fAlerts = sync ? fGlobal : 1f;
            String[] alerts = { "不相容", "需要治疗", "猎杀人类" };
            for (int i = 0; i < alerts.length; i++)
            {
                float y = LH - 235f - (alerts.length - 1 - i) * 34f;
                float w = 118f;
                rect(cv, LW, LH, fAlerts, LW - w - 8f, y, w, 28f, i == 0 ? 0xFF5A4A2E : 0xFF3E3526);
                text(cv, LW, LH, fAlerts, alerts[i], LW - w - 2f, y + 20f, 16f, 0xFFEDE2C6, false);
            }

            // --- learning helper (top right) ---
            rect(cv, 0f, 0f, 1f, LW - 138f, 70f, 130f, 26f, 0xFF2D343D);
            text(cv, 0f, 0f, 1f, "右上教学 " + Math.round(fGlobal * 100) + "%", LW - 132f, 89f, 13f, 0xFF7FD1FF, false);

            // --- main button bar (bottom centre; zone "main", anchor bottom-centre) ---
            String[] bar = { "建筑", "工作", "方案", "动物", "研究", "世界", "历史", "派系", "记忆", "娱乐", "区域", "整洁" };
            float bw = 46f, bgap = 4f;
            float total = bar.length * bw + (bar.length - 1) * bgap;
            for (int i = 0; i < bar.length; i++)
            {
                float x = LW * 0.5f - total * 0.5f + i * (bw + bgap);
                float y = LH - 46f;
                rect(cv, LW * 0.5f, LH, fMain, x, y, bw, 40f, i == 4 ? 0xFF4A3B24 : 0xFF2D343D);
                text(cv, LW * 0.5f, LH, fMain, bar[i], x + 7f, y + 26f, 15f, 0xFFE8DFC8, false);
            }
            text(cv, LW * 0.5f, LH, fMain, "底栏 " + Math.round(fMain * 100) + "%", LW * 0.5f - 34f, LH - 52f, 12f, 0xFF7FD1FF, false);

            // --- bottom-right corner (speed, view buttons, date; zone "global", anchor bottom-right) ---
            float cw = LW, ch = LH;
            // speed buttons
            String[] times = { "II", ">", ">>", ">>>" };
            for (int i = 0; i < times.length; i++)
            {
                float x = cw - 128f + i * 30f;
                rect(cv, LW, LH, fGlobal, x, ch - 120f, 26f, 24f, i == 0 ? 0xFF4A3B24 : 0xFF2D343D);
                text(cv, LW, LH, fGlobal, times[i], x + 5f, ch - 103f, 14f, 0xFFE8DFC8, false);
            }
            // view buttons (2 rows of 4)
            for (int r = 0; r < 2; r++)
            {
                for (int i = 0; i < 4; i++)
                {
                    float x = cw - 128f + i * 30f;
                    float y = ch - 92f + r * 28f;
                    rect(cv, LW, LH, fGlobal, x, y, 26f, 26f, 0xFF2D343D);
                    rect(cv, LW, LH, fGlobal, x + 8f, y + 9f, 10f, 8f, 0xFF8A95A1);
                }
            }
            // date / time readout (right aligned above the controls)
            text(cv, LW, LH, fGlobal, "5500年 翠象 第11天", cw - 132f, ch - 168f, 13f, 0xFFD6D0C0, true);
            text(cv, LW, LH, fGlobal, "春季 16时", cw - 132f, ch - 150f, 13f, 0xFFD6D0C0, false);
            text(cv, LW, LH, fGlobal, "右下按钮 " + Math.round(fGlobal * 100) + "%", cw - 132f, ch - 126f, 12f, 0xFF7FD1FF, false);
            text(cv, LW, LH, fGlobal, sync ? "右下信息 " + Math.round(fGlobal * 100) + "%" : "右下信息 100%", cw - 132f, ch - 206f, 12f, 0xFF7FD1FF, false);
        }
        catch (Throwable ignored)
        {
        }
    }

    // rect in fractions of the whole screen (physical 2400x1080), for the map colours
    private void mapRect(Canvas cv, float sc, int color, float fx, float fy, float fw, float fh)
    {
        p.setColor(color);
        cv.drawRect(ox + fx * 2400f * sc, oy + fy * 1080f * sc, ox + (fx + fw) * 2400f * sc, oy + (fy + fh) * 1080f * sc, p);
    }
}
