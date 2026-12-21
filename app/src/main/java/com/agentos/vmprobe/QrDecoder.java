package com.agentos.vmprobe;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

/**
 * 3.5.32：二维码离线解码工具（纯 Java，只依赖 zxing-core，可在 PC 上单测）。
 * 相册截图：多方向 + 多种二值化 + 反色重试，应付深色模式/低对比度截图。
 * 相机预览：直接解 NV21 的 Y 平面，先全幅再中间裁剪，自动应对旋转与二维码偏小。
 */
public final class QrDecoder {
    private QrDecoder() {}

    /** 从 ARGB 像素数组识别二维码；失败返回空串。会尝试 4 个方向、两种二值化与反色。 */
    public static String decodeRgba(int[] pixels, int w, int h) {
        if (pixels == null || w <= 0 || h <= 0 || pixels.length < w * h) return "";
        int[] cur = pixels;
        int cw = w, ch = h;
        for (int rot = 0; rot < 4; rot++) {
            if (rot > 0) {
                int[] nxt = new int[cw * ch];
                /* 顺时针转 90°：新[x' = ch-1-y][y' = x] */
                for (int y = 0; y < ch; y++) {
                    int row = y * cw;
                    int base = ch - 1 - y;
                    for (int x = 0; x < cw; x++) nxt[x * ch + base] = cur[row + x];
                }
                cur = nxt;
                int t = cw; cw = ch; ch = t;
            }
            String s = decodeRgbOnce(cur, cw, ch, false);
            if (!s.isEmpty()) return s;
            /* 反色：深色主题截图里二维码是浅色块 */
            String inv = decodeRgbOnce(cur, cw, ch, true);
            if (!inv.isEmpty()) return inv;
        }
        return "";
    }

    private static String decodeRgbOnce(int[] pixels, int w, int h, boolean invert) {
        int[] src = pixels;
        if (invert) {
            src = new int[pixels.length];
            for (int i = 0; i < pixels.length; i++) src[i] = 0xFF000000 | (~pixels[i] & 0x00FFFFFF);
        }
        try {
            LuminanceSource ls = new RGBLuminanceSource(w, h, src);
            String r = tryDecode(ls);
            if (!r.isEmpty()) return r;
        } catch (Throwable ignored) {
        }
        return "";
    }

    /** 从 NV21 预览帧的 Y 平面识别二维码；失败返回空串。 */
    public static String decodeYuv(byte[] yuv, int w, int h) {
        if (yuv == null || w <= 0 || h <= 0 || yuv.length < w * h) return "";
        try {
            String r = decodeY(yuv, w, h, w, h, false);
            if (!r.isEmpty()) return r;
            /* 中间裁剪 80% / 60%：二维码在画面里偏小时更容易定位 */
            for (int pct : new int[]{80, 60}) {
                int cw = Math.max(64, w * pct / 100);
                int ch = Math.max(64, h * pct / 100);
                r = decodeY(yuv, w, h, cw, ch, false);
                if (!r.isEmpty()) return r;
                r = decodeY(yuv, w, h, cw, ch, true);
                if (!r.isEmpty()) return r;
            }
            return decodeY(yuv, w, h, w, h, true);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String decodeY(byte[] yuv, int w, int h, int cw, int ch, boolean invert) {
        int left = Math.max(0, (w - cw) / 2);
        int top = Math.max(0, (h - ch) / 2);
        byte[] data = yuv;
        if (invert) {
            int need = w * h;
            data = new byte[need];
            for (int i = 0; i < need; i++) data[i] = (byte) (255 - (yuv[i] & 0xFF));
        }
        try {
            LuminanceSource ls = new PlanarYUVLuminanceSource(data, w, h, left, top, cw, ch, false);
            return tryDecode(ls);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String tryDecode(LuminanceSource ls) {
        try {
            Result r = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(ls)));
            if (r != null && r.getText() != null && !r.getText().trim().isEmpty()) return r.getText().trim();
        } catch (Throwable ignored) {
        }
        try {
            Result r = new QRCodeReader().decode(new BinaryBitmap(new GlobalHistogramBinarizer(ls)));
            if (r != null && r.getText() != null && !r.getText().trim().isEmpty()) return r.getText().trim();
        } catch (Throwable ignored) {
        }
        return "";
    }
}