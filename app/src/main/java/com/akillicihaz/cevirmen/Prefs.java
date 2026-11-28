package com.akillicihaz.cevirmen;

import android.content.Context;
import android.content.SharedPreferences;

/** Ayarlar: API anahtarı, seslendirme tercihi ve model adları. Yalnızca bu cihazda saklanır. */
final class Prefs {
    static final String DEF_STT_MODEL = "gpt-transcribe";
    static final String DEF_TEXT_MODEL = "gpt-6-luna";
    static final String DEF_TTS_MODEL = "gpt-audio-1.5";
    static final String DEF_VOICE = "marin";

    private static final String K_API_KEY = "api_key";
    private static final String K_PHONE_VOICE = "phone_voice";
    private static final String K_STT = "stt_model";
    private static final String K_TEXT = "text_model";
    private static final String K_TTS = "tts_model";
    private static final String K_VOICE = "voice";

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("ayarlar", Context.MODE_PRIVATE);
    }

    String apiKey() { return sp.getString(K_API_KEY, "").trim(); }
    boolean usePhoneVoice() { return sp.getBoolean(K_PHONE_VOICE, false); }
    String sttModel() { return orDefault(sp.getString(K_STT, ""), DEF_STT_MODEL); }
    String textModel() { return orDefault(sp.getString(K_TEXT, ""), DEF_TEXT_MODEL); }
    String ttsModel() { return orDefault(sp.getString(K_TTS, ""), DEF_TTS_MODEL); }
    String voice() { return orDefault(sp.getString(K_VOICE, ""), DEF_VOICE); }

    void save(String apiKey, boolean phoneVoice, String stt, String text, String tts, String voice) {
        sp.edit()
                .putString(K_API_KEY, clean(apiKey))
                .putBoolean(K_PHONE_VOICE, phoneVoice)
                .putString(K_STT, clean(stt))
                .putString(K_TEXT, clean(text))
                .putString(K_TTS, clean(tts))
                .putString(K_VOICE, clean(voice))
                .apply();
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "");
    }

    private static String orDefault(String v, String def) {
        return v == null || v.trim().isEmpty() ? def : v.trim();
    }
}
