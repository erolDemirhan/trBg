package com.akillicihaz.cevirmen;

import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** Telefonun kendi seslendirme motoru (ücretsiz, OpenAI sesi kullanılamazsa yedek). */
final class PhoneTts {
    interface Done {
        void onDone(boolean ok, String error);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextToSpeech tts;
    private boolean initDone;
    private boolean ready;
    private Runnable pending;
    private Done currentDone;
    private String currentId;
    private int counter;

    PhoneTts(Context ctx) {
        tts = new TextToSpeech(ctx.getApplicationContext(), status -> main.post(() -> {
            initDone = true;
            ready = status == TextToSpeech.SUCCESS;
            Runnable p = pending;
            pending = null;
            if (p != null) p.run();
        }));
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { finish(id, true, null); }
            @Override public void onError(String id) { finish(id, false, "Telefonun seslendirmesi başarısız oldu."); }
            @Override public void onError(String id, int code) { onError(id); }
        });
    }

    void speak(String text, Locale locale, Done done) {
        Runnable job = () -> {
            if (!ready) {
                done.onDone(false, "Telefonda kullanılabilir bir seslendirme motoru yok.");
                return;
            }
            int res = tts.setLanguage(locale);
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                done.onDone(false, "Telefonda bu dilin ses paketi yüklü değil (Ayarlar › Metin okuma).");
                return;
            }
            currentDone = done;
            currentId = "u" + (++counter);
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, currentId) != TextToSpeech.SUCCESS) {
                currentDone = null;
                done.onDone(false, "Telefonun seslendirmesi başlatılamadı.");
            }
        };
        if (initDone) job.run();
        else pending = job;
    }

    private void finish(String id, boolean ok, String err) {
        main.post(() -> {
            if (id == null || !id.equals(currentId) || currentDone == null) return;
            Done d = currentDone;
            currentDone = null;
            d.onDone(ok, err);
        });
    }

    void stop() {
        pending = null;
        currentDone = null;
        currentId = null;
        if (initDone && ready) tts.stop();
    }

    void shutdown() {
        stop();
        tts.shutdown();
    }
}
