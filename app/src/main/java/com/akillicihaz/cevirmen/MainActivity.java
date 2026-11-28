package com.akillicihaz.cevirmen;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bas-konuş çevirmen.
 * Türk bayrağına basılı tut → konuş → bırak: Türkçe metin Bulgarcaya çevrilip seslendirilir.
 * Bulgar bayrağı tersini yapar. Çeviri ve seslendirme süresince S kıvrımı "nefes alır".
 */
public class MainActivity extends Activity implements FlagButton.Listener {

    private static final int REQ_MIC = 41;
    private static final long MIN_RECORD_MS = 500;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newCachedThreadPool();
    private final AudioRecorder recorder = new AudioRecorder();

    private Prefs prefs;
    private StageLayout stage;
    private FlagButton flagBg, flagTr;
    private TextView captionBg, captionTr;
    private PhoneTts phoneTts;
    private MediaPlayer player;

    private int generation;       // her yeni konuşmada artar; eski işlerin sonuçları yok sayılır
    private Lang recordingLang;   // şu an kayıt yapılan dil (yoksa null)
    private File recordingFile;
    private int fileCounter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        prefs = new Prefs(this);

        flagBg = new FlagButton(this, Lang.BG);
        flagTr = new FlagButton(this, Lang.TR);
        flagBg.setListener(this);
        flagTr.setListener(this);
        captionBg = caption(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        captionTr = caption(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        IconButton gear = new IconButton(this, IconButton.GEAR);
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        // Bulgar bayrağı üstte (karşıdaki kişi), Türk bayrağı altta (sizin tarafınız).
        stage = new StageLayout(this, flagBg, flagTr, captionBg, captionTr, gear);
        setContentView(stage);
        SystemBars.edgeToEdge(this);

        phoneTts = new PhoneTts(this);
        cleanCache();
    }

    /** Önceki oturumdan kalan ses dosyalarını siler. */
    private void cleanCache() {
        File[] old = getCacheDir().listFiles();
        if (old == null) return;
        for (File f : old) {
            String n = f.getName();
            if (n.startsWith("konusma_") || n.startsWith("ceviri_")) deleteQuietly(f);
        }
    }

    private TextView caption(int gravity) {
        TextView t = new TextView(this);
        t.setGravity(gravity);
        t.setTextColor(0xFF7A7A7A);
        t.setLineSpacing(0f, 1.1f);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setAutoSizeTextTypeUniformWithConfiguration(11, 18, 1, TypedValue.COMPLEX_UNIT_SP);
        return t;
    }

    private TextView captionFor(Lang lang) {
        return lang == Lang.BG ? captionBg : captionTr;
    }

    private FlagButton flagFor(Lang lang) {
        return lang == Lang.BG ? flagBg : flagTr;
    }

    // ------------------------------------------------------------------ bas-konuş

    @Override
    public void onPressStart(Lang lang) {
        if (recordingLang != null) return; // aynı anda tek kayıt
        if (prefs.apiKey().isEmpty()) {
            toast("Önce sağ alttaki ayarlardan OpenAI API anahtarını girin.");
            stage.nudgeGear();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        cancelCurrent(); // konuşma sürüyorsa kes, yeni kayda geç

        File f = new File(getCacheDir(), "konusma_" + (++fileCounter) + ".m4a");
        if (!recorder.start(this, f)) {
            toast("Mikrofon başlatılamadı.");
            return;
        }
        recordingLang = lang;
        recordingFile = f;
        stage.setRecording(flagFor(lang));
        captionFor(lang).setText(lang.listening);
        captionFor(lang.other()).setText("");
    }

    @Override
    public void onPressEnd(Lang lang) {
        if (recordingLang != lang) return;
        File f = recordingFile;
        long ms = stopRecording();
        if (ms < MIN_RECORD_MS) {
            captionFor(lang).setText(lang.holdHint);
            deleteQuietly(f);
            return;
        }
        runPipeline(lang, f);
    }

    @Override
    public void onPressCancel(Lang lang) {
        if (recordingLang != lang) return;
        File f = recordingFile;
        stopRecording();
        deleteQuietly(f);
        captionFor(lang).setText("");
    }

    private long stopRecording() {
        recordingLang = null;
        recordingFile = null;
        stage.setRecording(null);
        return recorder.stop();
    }

    // ------------------------------------------------------------------ çeviri akışı

    private void runPipeline(Lang from, File audio) {
        final int gen = ++generation;
        final Lang to = from.other();
        final String key = prefs.apiKey();
        final String sttModel = prefs.sttModel();
        final String textModel = prefs.textModel();
        final String ttsModel = prefs.ttsModel();
        final String voice = prefs.voice();
        final boolean phoneVoice = prefs.usePhoneVoice();

        stage.setBreathing(true);
        captionFor(from).setText("…");
        captionFor(to).setText("");

        worker.execute(() -> {
            OpenAiClient api = new OpenAiClient(key);
            try {
                String heard = api.transcribe(audio, from, sttModel);
                deleteQuietly(audio);
                if (heard.isEmpty()) {
                    onMain(gen, () -> {
                        captionFor(from).setText(from.notUnderstood);
                        endSpeaking(gen);
                    });
                    return;
                }
                onMain(gen, () -> captionFor(from).setText(heard));

                String translated = api.translate(heard, from, to, textModel);
                onMain(gen, () -> captionFor(to).setText(translated));
                if (translated.isEmpty()) {
                    onMain(gen, () -> endSpeaking(gen));
                    return;
                }

                if (phoneVoice) {
                    onMain(gen, () -> speakWithPhone(gen, translated, to));
                    return;
                }
                try {
                    byte[] wav = api.speak(translated, to, ttsModel, voice);
                    File out = new File(getCacheDir(), "ceviri_" + gen + ".wav");
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(wav);
                    }
                    onMain(gen, () -> play(gen, out));
                } catch (IOException ttsError) {
                    // OpenAI sesi olmazsa telefonun kendi sesiyle oku
                    onMain(gen, () -> speakWithPhone(gen, translated, to));
                }
            } catch (IOException e) {
                deleteQuietly(audio);
                String msg = e.getMessage() == null ? "Bağlantı hatası." : e.getMessage();
                onMain(gen, () -> {
                    toast(msg);
                    captionFor(from).setText("");
                    endSpeaking(gen);
                });
            }
        });
    }

    private void play(int gen, File wav) {
        releasePlayer();
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            mp.setDataSource(wav.getAbsolutePath());
            mp.setOnCompletionListener(m -> {
                deleteQuietly(wav);
                endSpeaking(gen);
            });
            mp.setOnErrorListener((m, what, extra) -> {
                toast("Ses çalınamadı.");
                endSpeaking(gen);
                return true;
            });
            mp.prepare();
            player = mp;
            mp.start();
        } catch (IOException | RuntimeException e) {
            mp.release();
            toast("Ses çalınamadı.");
            endSpeaking(gen);
        }
    }

    private void speakWithPhone(int gen, String text, Lang lang) {
        phoneTts.speak(text, lang.locale, (ok, error) -> {
            if (gen != generation) return;
            if (!ok && error != null) toast(error);
            endSpeaking(gen);
        });
    }

    /** Konuşma bitti: nefes animasyonu durur. */
    private void endSpeaking(int gen) {
        if (gen != generation) return;
        stage.setBreathing(false);
        releasePlayer();
    }

    /** Devam eden çeviri/konuşmayı iptal eder. */
    private void cancelCurrent() {
        generation++;
        releasePlayer();
        phoneTts.stop();
        stage.setBreathing(false);
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                player.stop();
            } catch (IllegalStateException ignored) {
            }
            player.release();
            player = null;
        }
    }

    private void onMain(int gen, Runnable r) {
        main.post(() -> {
            if (gen == generation && !isFinishing() && !isDestroyed()) r.run();
        });
    }

    // ------------------------------------------------------------------ yaşam döngüsü

    @Override
    protected void onPause() {
        super.onPause();
        if (recordingLang != null) {
            File f = recordingFile;
            Lang l = recordingLang;
            stopRecording();
            deleteQuietly(f);
            captionFor(l).setText("");
        }
        cancelCurrent();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        recorder.release();
        releasePlayer();
        phoneTts.shutdown();
        worker.shutdownNow();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != REQ_MIC) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            toast("Mikrofon hazır. Bayrağa basılı tutarak konuşun.");
        } else {
            toast("Mikrofon izni olmadan çeviri yapılamaz.");
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private static void deleteQuietly(File f) {
        if (f != null && f.exists()) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }
}
