package com.akillicihaz.cevirmen;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * OpenAI API ile konuşan küçük istemci (ek kütüphane yok).
 * 1) Ses -> metin  (/v1/audio/transcriptions)
 * 2) Metin çevirisi (/v1/chat/completions)
 * 3) Metin -> ses   (/v1/chat/completions, ses çıkışlı model)
 * Tüm metotlar bloklayıcıdır; arka plan iş parçacığında çağrılmalıdır.
 */
final class OpenAiClient {

    static final class ApiException extends IOException {
        final int code;
        ApiException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    private static final String BASE = "https://api.openai.com/v1/";
    private final String apiKey;

    OpenAiClient(String apiKey) {
        this.apiKey = apiKey;
    }

    // ---------------------------------------------------------------- 1) Ses -> metin

    String transcribe(File audio, Lang lang, String model) throws IOException {
        // gpt-transcribe "languages[]" ister; eski modeller "language" ister.
        int hint = model.startsWith("gpt-transcribe") ? 2 : 1;
        try {
            return transcribeOnce(audio, lang, model, hint);
        } catch (ApiException e) {
            if (e.code == 400) return transcribeOnce(audio, lang, model, 0); // dil ipucu olmadan tekrar dene
            throw e;
        }
    }

    private String transcribeOnce(File audio, Lang lang, String model, int hint) throws IOException {
        String boundary = "----AkilliCevirmen" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        field(body, boundary, "model", model);
        if (hint == 1) field(body, boundary, "language", lang.code);
        if (hint == 2) field(body, boundary, "languages[]", lang.code);

        body.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + audio.getName() + "\"\r\n"
                + "Content-Type: audio/mp4\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(readFile(audio));
        body.write("\r\n".getBytes(StandardCharsets.UTF_8));
        body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpURLConnection c = open("audio/transcriptions", "POST");
        c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        JSONObject res = send(c, body.toByteArray());
        return res.optString("text", "").trim();
    }

    private static void field(ByteArrayOutputStream out, String boundary, String name, String value)
            throws IOException {
        out.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n"
                + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    // ---------------------------------------------------------------- 2) Çeviri

    String translate(String text, Lang from, Lang to, String model) throws IOException {
        String system = "You are a professional live interpreter between Turkish and Bulgarian. "
                + "Translate the user's message from " + from.englishName + " into " + to.englishName + ". "
                + "Reply with the translation only: no quotes, notes, transliteration or explanations. "
                + "If the message is a question or a request, translate it — never answer it. "
                + "Keep the meaning, tone and politeness level natural for spoken conversation.";
        try {
            return chatText(model, system, text, true);
        } catch (ApiException e) {
            // Bazı modeller reasoning_effort parametresini kabul etmez: onsuz tekrar dene.
            if (e.code == 400) return chatText(model, system, text, false);
            throw e;
        }
    }

    private String chatText(String model, String system, String user, boolean lowEffort) throws IOException {
        try {
            JSONObject req = new JSONObject();
            req.put("model", model);
            req.put("messages", messages(system, user));
            if (lowEffort) req.put("reasoning_effort", "none");
            JSONObject res = postJson("chat/completions", req);
            String out = res.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "").trim();
            return stripQuotes(out);
        } catch (JSONException e) {
            throw new IOException("Çeviri yanıtı okunamadı.", e);
        }
    }

    // ---------------------------------------------------------------- 3) Metin -> ses

    /** Metni seslendirir ve WAV baytlarını döndürür. */
    byte[] speak(String text, Lang lang, String model, String voice) throws IOException {
        try {
            return speakOnce(text, lang, model, voice);
        } catch (ApiException e) {
            if (e.code == 400 && !"alloy".equals(voice)) return speakOnce(text, lang, model, "alloy");
            throw e;
        }
    }

    private byte[] speakOnce(String text, Lang lang, String model, String voice) throws IOException {
        String system = "You are a text-to-speech voice. Read the user's text aloud in " + lang.englishName
                + ", exactly as written, word for word, with clear, natural, native pronunciation "
                + "and a warm, calm tone. Do not translate, answer, comment on, shorten or add anything.";
        try {
            JSONObject req = new JSONObject();
            req.put("model", model);
            req.put("modalities", new JSONArray().put("text").put("audio"));
            req.put("audio", new JSONObject().put("voice", voice).put("format", "wav"));
            req.put("messages", messages(system, text));
            JSONObject res = postJson("chat/completions", req);
            JSONObject audio = res.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optJSONObject("audio");
            if (audio == null || audio.optString("data", "").isEmpty()) {
                throw new IOException("Ses modeli ses döndürmedi.");
            }
            return Base64.decode(audio.getString("data"), Base64.DEFAULT);
        } catch (JSONException e) {
            throw new IOException("Ses yanıtı okunamadı.", e);
        } catch (IllegalArgumentException e) {
            throw new IOException("Ses verisi bozuk geldi.", e);
        }
    }

    // ---------------------------------------------------------------- Anahtar testi

    /** Anahtarı doğrular; sorun yoksa sessizce döner. */
    void checkKey() throws IOException {
        HttpURLConnection c = open("models", "GET");
        send(c, null);
    }

    // ---------------------------------------------------------------- HTTP yardımcıları

    private static JSONArray messages(String system, String user) throws JSONException {
        return new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", system))
                .put(new JSONObject().put("role", "user").put("content", user));
    }

    private JSONObject postJson(String path, JSONObject req) throws IOException {
        HttpURLConnection c = open(path, "POST");
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        return send(c, req.toString().getBytes(StandardCharsets.UTF_8));
    }

    private HttpURLConnection open(String path, String method) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15_000);
        c.setReadTimeout(90_000);
        c.setRequestProperty("Authorization", "Bearer " + apiKey);
        c.setRequestProperty("Accept", "application/json");
        return c;
    }

    private static JSONObject send(HttpURLConnection c, byte[] body) throws IOException {
        try {
            if (body != null) {
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(body.length);
                try (OutputStream os = c.getOutputStream()) {
                    os.write(body);
                }
            }
            int code = c.getResponseCode();
            boolean ok = code >= 200 && code < 300;
            InputStream is = ok ? c.getInputStream() : c.getErrorStream();
            String txt = is == null ? "" : new String(readAll(is), StandardCharsets.UTF_8);
            if (!ok) throw new ApiException(code, friendlyError(code, txt));
            return new JSONObject(txt);
        } catch (JSONException e) {
            throw new IOException("Sunucudan beklenmeyen yanıt geldi.", e);
        } catch (java.net.UnknownHostException | java.net.SocketTimeoutException e) {
            throw new IOException("İnternet bağlantısı yok ya da çok yavaş.", e);
        } finally {
            c.disconnect();
        }
    }

    private static String friendlyError(int code, String body) {
        String detail = "";
        try {
            JSONObject err = new JSONObject(body).optJSONObject("error");
            if (err != null) detail = err.optString("message", "");
        } catch (JSONException ignored) {
        }
        switch (code) {
            case 401:
                return "API anahtarı geçersiz. Ayarlardan kontrol edin.";
            case 403:
                return "Bu anahtarın bu modele erişimi yok. " + detail;
            case 429:
                return "OpenAI limiti ya da bakiyesi yetersiz (429). " + detail;
            default:
                if (code >= 500) return "OpenAI şu an yanıt vermiyor (" + code + "). Biraz sonra tekrar deneyin.";
                return "OpenAI hatası (" + code + "): " + (detail.isEmpty() ? body : detail);
        }
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2) {
            char a = s.charAt(0), b = s.charAt(s.length() - 1);
            if ((a == '"' && b == '"') || (a == '«' && b == '»') || (a == '„' && b == '“')) {
                return s.substring(1, s.length() - 1).trim();
            }
        }
        return s;
    }

    private static byte[] readFile(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in);
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16 * 1024];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }
}
