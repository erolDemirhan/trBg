package com.akillicihaz.cevirmen;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;

/** Yuvarlak, gölgeli bayrak butonu. Basılı tutulduğu sürece kayıt yapılır. */
@SuppressLint("ViewConstructor")
final class FlagButton extends View {

    interface Listener {
        void onPressStart(Lang lang);
        void onPressEnd(Lang lang);
        void onPressCancel(Lang lang);
    }

    final Lang lang;
    private Listener listener;
    private boolean down;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path circle = new Path();
    private final Path star = new Path();

    FlagButton(Context c, Lang lang) {
        super(c);
        this.lang = lang;
        setClickable(true);
        setFocusable(true);
        setContentDescription(lang == Lang.TR ? "Türkçe konuşmak için basılı tutun" : "Задръжте, за да говорите на български");
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setOval(0, 0, v.getWidth(), v.getHeight());
            }
        });
        setClipToOutline(true);
        setElevation(dp(10));
    }

    void setListener(Listener l) {
        listener = l;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = true;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                animate().scaleX(0.93f).scaleY(0.93f).setDuration(120).start();
                if (listener != null) listener.onPressStart(lang);
                return true;
            case MotionEvent.ACTION_UP:
                if (down) {
                    down = false;
                    animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                    if (listener != null) listener.onPressEnd(lang);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (down) {
                    down = false;
                    animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                    if (listener != null) listener.onPressCancel(lang);
                }
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        circle.reset();
        circle.addCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        c.save();
        c.clipPath(circle);
        paint.setStyle(Paint.Style.FILL);
        if (lang == Lang.BG) drawBulgaria(c, w, h);
        else drawTurkey(c, w, h);
        c.restore();

        // ince gri kenar: beyaz şerit beyaz zeminde kaybolmasın
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.5f));
        paint.setColor(0x26000000);
        c.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f - dp(0.75f), paint);
    }

    private void drawBulgaria(Canvas c, float w, float h) {
        float s = h / 3f;
        paint.setColor(0xFFFFFFFF);
        c.drawRect(0, 0, w, s, paint);
        paint.setColor(0xFF00966E);
        c.drawRect(0, s, w, 2 * s, paint);
        paint.setColor(0xFFD62612);
        c.drawRect(0, 2 * s, w, h, paint);
    }

    /** Türk Bayrağı Kanunu oranları (G = çap). */
    private void drawTurkey(Canvas c, float w, float h) {
        final int red = 0xFFE30A17;
        paint.setColor(red);
        c.drawRect(0, 0, w, h, paint);

        float g = Math.min(w, h);          // bayrak yüksekliği yerine buton çapı
        float cy = h / 2f;
        float ox = w / 2f - 0.087f * g;    // amblemi yatayda ortalar
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(ox, cy, 0.25f * g, paint);              // dış hilal dairesi
        paint.setColor(red);
        c.drawCircle(ox + 0.0625f * g, cy, 0.2f * g, paint);  // iç hilal dairesi

        float sx = ox + 0.3229f * g, r = 0.125f * g;          // yıldız
        star.reset();
        double[] deg = {180, 36, 252, 108, 324};
        for (int i = 0; i < deg.length; i++) {
            double a = Math.toRadians(deg[i]);
            float x = sx + (float) (r * Math.cos(a));
            float y = cy + (float) (r * Math.sin(a));
            if (i == 0) star.moveTo(x, y);
            else star.lineTo(x, y);
        }
        star.close();
        star.setFillType(Path.FillType.WINDING);
        paint.setColor(0xFFFFFFFF);
        c.drawPath(star, paint);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
