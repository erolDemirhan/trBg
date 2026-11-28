package com.akillicihaz.cevirmen;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;

import java.io.File;

/** Bas-konuş kaydı: AAC / .m4a dosyasına yazar. */
final class AudioRecorder {
    private MediaRecorder recorder;
    private long startedAt;

    boolean isRecording() {
        return recorder != null;
    }

    boolean start(Context ctx, File out) {
        release();
        if (out.exists()) //noinspection ResultOfMethodCallIgnored
            out.delete();
        MediaRecorder r = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(ctx) : new MediaRecorder();
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioChannels(1);
            r.setAudioSamplingRate(44_100);
            r.setAudioEncodingBitRate(64_000);
            r.setOutputFile(out.getAbsolutePath());
            r.prepare();
            r.start();
            recorder = r;
            startedAt = SystemClock.elapsedRealtime();
            return true;
        } catch (Exception e) {
            r.release();
            return false;
        }
    }

    /** Kaydı durdurur. Süreyi (ms) döndürür; kayıt bozulduysa -1. */
    long stop() {
        if (recorder == null) return -1;
        long duration = SystemClock.elapsedRealtime() - startedAt;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            duration = -1; // çok kısa basışlarda MediaRecorder hata verir
        }
        recorder.release();
        recorder = null;
        return duration;
    }

    void release() {
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException ignored) {
            }
            recorder.release();
            recorder = null;
        }
    }
}
