package com.akillicihaz.cevirmen;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;

/** Ayarlar: OpenAI API anahtarı (yapıştır), seslendirme seçimi ve gelişmiş model ayarları. */
public class SettingsActivity extends Activity {

    private static final int TEXT_DARK = 0xFF333333;
    private static final int TEXT_SOFT = 0xFF8A8A8A;

    private Prefs prefs;
    private EditText keyField, sttField, textField, ttsField, voiceField;
    private RadioButton openAiVoice, phoneVoice;
    private TextView keyStatus;
    private boolean keyVisible;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);

        // ---- üst çubuk: geri + başlık
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), dp(4), dp(16), dp(4));
        IconButton back = new IconButton(this, IconButton.BACK);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView title = text("Ayarlar", 21, TEXT_DARK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(dp(6), 0, 0, 0);
        bar.addView(title);
        root.addView(bar);

        // ---- içerik
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(8), dp(22), dp(28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        content.addView(sectionTitle("OpenAI API anahtarı"));
        keyField = field("sk-…", prefs.apiKey());
        keyField.setTypeface(Typeface.MONOSPACE);
        setKeyVisible(false);
        content.addView(keyField, fullWidth(dp(6)));

        LinearLayout keyButtons = new LinearLayout(this);
        keyButtons.setOrientation(LinearLayout.HORIZONTAL);
        keyButtons.addView(pill("Yapıştır", false, v -> pasteKey()), wrap(0));
        keyButtons.addView(pill("Göster", false, v -> {
            setKeyVisible(!keyVisible);
            ((TextView) v).setText(keyVisible ? "Gizle" : "Göster");
        }), wrap(dp(8)));
        keyButtons.addView(pill("Test et", false, v -> testKey()), wrap(dp(8)));
        content.addView(keyButtons, fullWidth(dp(10)));

        keyStatus = text("", 14, TEXT_SOFT);
        content.addView(keyStatus, fullWidth(dp(8)));
        content.addView(text("Anahtar yalnızca bu telefonda saklanır. "
                + "platform.openai.com › API keys bölümünden oluşturabilirsiniz.", 14, TEXT_SOFT), fullWidth(dp(4)));

        // ---- seslendirme
        content.addView(sectionTitle("Seslendirme"), fullWidth(dp(26)));
        RadioGroup group = new RadioGroup(this);
        openAiVoice = radio("OpenAI sesi (daha doğal)");
        phoneVoice = radio("Telefonun kendi sesi (ücretsiz)");
        group.addView(openAiVoice);
        group.addView(phoneVoice);
        (prefs.usePhoneVoice() ? phoneVoice : openAiVoice).setChecked(true);
        content.addView(group, fullWidth(dp(4)));

        // ---- gelişmiş
        content.addView(sectionTitle("Gelişmiş"), fullWidth(dp(26)));
        content.addView(text("OpenAI model adlarını değiştirmeniz gerekirse buradan yapabilirsiniz. "
                + "Boş bırakılan alan varsayılanı kullanır.", 14, TEXT_SOFT), fullWidth(dp(4)));
        sttField = labeledField(content, "Konuşmayı yazıya dökme", Prefs.DEF_STT_MODEL, prefs.sttModel());
        textField = labeledField(content, "Çeviri", Prefs.DEF_TEXT_MODEL, prefs.textModel());
        ttsField = labeledField(content, "Seslendirme modeli", Prefs.DEF_TTS_MODEL, prefs.ttsModel());
        voiceField = labeledField(content, "Ses tonu", Prefs.DEF_VOICE, prefs.voice());
        LinearLayout.LayoutParams resetLp = wrap(0);
        resetLp.topMargin = dp(14);
        content.addView(pill("Varsayılanlara dön", false, v -> {
            sttField.setText(Prefs.DEF_STT_MODEL);
            textField.setText(Prefs.DEF_TEXT_MODEL);
            ttsField.setText(Prefs.DEF_TTS_MODEL);
            voiceField.setText(Prefs.DEF_VOICE);
        }), resetLp);

        content.addView(pill("Kaydet", true, v -> {
            save();
            Toast.makeText(this, "Kaydedildi", Toast.LENGTH_SHORT).show();
            finish();
        }), fullWidth(dp(30)));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int[] i = SystemBars.insets(insets, true);
            v.setPadding(i[0], i[1], i[2], i[3]);
            return insets;
        });
        setContentView(root);
        SystemBars.edgeToEdge(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save(); // geri tuşuyla çıkılsa da kaybolmasın
    }

    private void save() {
        prefs.save(keyField.getText().toString(), phoneVoice.isChecked(),
                sttField.getText().toString(), textField.getText().toString(),
                ttsField.getText().toString(), voiceField.getText().toString());
    }

    // ------------------------------------------------------------------ anahtar işlemleri

    private void pasteKey() {
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        ClipData clip = cm == null ? null : cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            Toast.makeText(this, "Panoda metin yok.", Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence t = clip.getItemAt(0).coerceToText(this);
        keyField.setText(t == null ? "" : t.toString().trim());
        keyField.setSelection(keyField.getText().length());
        keyStatus.setText("");
    }

    private void setKeyVisible(boolean visible) {
        keyVisible = visible;
        int sel = keyField.getSelectionEnd();
        keyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | (visible ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : InputType.TYPE_TEXT_VARIATION_PASSWORD));
        keyField.setTypeface(Typeface.MONOSPACE);
        if (sel >= 0) keyField.setSelection(Math.min(sel, keyField.getText().length()));
    }

    private void testKey() {
        String key = keyField.getText().toString().replaceAll("\\s+", "");
        if (key.isEmpty()) {
            keyStatus.setText("Önce anahtarı yapıştırın.");
            return;
        }
        keyStatus.setText("Kontrol ediliyor…");
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String result;
            try {
                new OpenAiClient(key).checkKey();
                result = "✓ Anahtar çalışıyor.";
            } catch (IOException e) {
                result = "✗ " + e.getMessage();
            }
            String r = result;
            main.post(() -> {
                if (!isFinishing()) keyStatus.setText(r);
            });
        }).start();
    }

    // ------------------------------------------------------------------ görünüm yardımcıları

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setLineSpacing(0f, 1.15f);
        return t;
    }

    private TextView sectionTitle(String s) {
        TextView t = text(s, 15, 0xFF555555);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setSingleLine(true);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(TEXT_DARK);
        e.setHintTextColor(0xFFB0B0B0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFF6F6F6);
        bg.setStroke(dp(1), 0xFFDDDDDD);
        bg.setCornerRadius(dp(14));
        e.setBackground(bg);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        return e;
    }

    private EditText labeledField(LinearLayout parent, String label, String hint, String value) {
        parent.addView(text(label, 13, TEXT_SOFT), fullWidth(dp(14)));
        EditText e = field(hint, value);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_URI);
        parent.addView(e, fullWidth(dp(4)));
        return e;
    }

    private RadioButton radio(String s) {
        RadioButton r = new RadioButton(this);
        r.setId(View.generateViewId());
        r.setText(s);
        r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        r.setTextColor(TEXT_DARK);
        r.setButtonTintList(ColorStateList.valueOf(0xFF6F6F6F));
        r.setPadding(dp(6), dp(10), 0, dp(10));
        return r;
    }

    private TextView pill(String label, boolean filled, View.OnClickListener click) {
        TextView b = text(label, 15, filled ? 0xFFFFFFFF : TEXT_DARK);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setPadding(dp(18), dp(filled ? 15 : 10), dp(18), dp(filled ? 15 : 10));
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(24));
        if (filled) {
            shape.setColor(0xFF5E5E5E);
        } else {
            shape.setColor(0xFFFFFFFF);
            shape.setStroke(dp(1), 0xFFD6D6D6);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(dp(24));
        mask.setColor(0xFFFFFFFF);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(filled ? 0x33FFFFFF : 0x1F000000), shape, mask));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(click);
        return b;
    }

    private static LinearLayout.LayoutParams fullWidth(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        return lp;
    }

    private static LinearLayout.LayoutParams wrap(int startMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(startMargin);
        lp.topMargin = 0;
        return lp;
    }
}
