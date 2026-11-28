package com.akillicihaz.cevirmen;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.RippleDrawable;
import android.view.View;

/** Kodla çizilen basit ikon butonları: ayarlar (dişli) ve geri (ok). */
@SuppressLint("ViewConstructor")
final class IconButton extends View {
    static final int GEAR = 0;
    static final int BACK = 1;

    private final int kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    IconButton(Context c, int kind) {
        super(c);
        this.kind = kind;
        setClickable(true);
        setFocusable(true);
        setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), null, null));
        setContentDescription(kind == GEAR ? "Ayarlar" : "Geri");
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        path.reset();
        float cx = w / 2f, cy = h / 2f;
        float s = Math.min(w, h) * 0.56f; // ikon boyu (dokunma alanından küçük)
        if (kind == GEAR) {
            int teeth = 8;
            float ro = s * 0.50f, ri = s * 0.38f;
            double step = 2 * Math.PI / teeth;
            for (int i = 0; i < teeth; i++) {
                double a = i * step;
                double[] angles = {a - step * 0.30, a - step * 0.17, a + step * 0.17, a + step * 0.30};
                float[] radii = {ri, ro, ro, ri};
                for (int k = 0; k < 4; k++) {
                    float x = cx + (float) (radii[k] * Math.cos(angles[k]));
                    float y = cy + (float) (radii[k] * Math.sin(angles[k]));
                    if (i == 0 && k == 0) path.moveTo(x, y);
                    else path.lineTo(x, y);
                }
            }
            path.close();
            path.addCircle(cx, cy, s * 0.16f, Path.Direction.CCW);
            path.setFillType(Path.FillType.EVEN_ODD);
        } else {
            float l = cx - s * 0.42f, r = cx + s * 0.42f, half = s * 0.36f;
            path.moveTo(r, cy);
            path.lineTo(l, cy);
            path.moveTo(l + half, cy - half);
            path.lineTo(l, cy);
            path.lineTo(l + half, cy + half);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        if (kind == GEAR) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF8E8E8E);
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f * d);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(0xFF4A4A4A);
        }
        c.drawPath(path, paint);
    }
}
