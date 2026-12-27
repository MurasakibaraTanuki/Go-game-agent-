package org.gomasters.mobile;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Short, original stone-on-wood sound. SoundPool decodes the sample asynchronously once. */
final class StoneSound implements AutoCloseable {
    private static final int SAMPLE_RATE = 22050;
    private static final int FRAMES = SAMPLE_RATE * 70 / 1000;
    private SoundPool pool;
    private File sample;
    private int soundId;
    private boolean ready;

    StoneSound(Context context) {
        try {
            sample = File.createTempFile("go-stone-", ".wav", context.getCacheDir());
            writeSample(sample);
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            pool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build();
            pool.setOnLoadCompleteListener(this::loaded);
            synchronized (this) {
                soundId = pool.load(sample.getAbsolutePath(), 1);
                if (soundId == 0) close();
            }
        } catch (IOException | RuntimeException ignored) {
            // Optional feedback must never interfere with the board.
            close();
        }
    }

    private synchronized void loaded(SoundPool source, int id, int status) {
        if (pool != source || soundId != id) return;
        ready = status == 0;
        removeSample();
    }

    synchronized void play(float volume) {
        if (!ready || pool == null || !Float.isFinite(volume) || volume <= 0) return;
        float gain = Math.min(1, volume);
        pool.play(soundId, gain, gain, 1, 0, 1f);
    }

    private void removeSample() {
        if (sample != null) {
            sample.delete();
            sample = null;
        }
    }

    @Override public synchronized void close() {
        ready = false;
        if (pool != null) {
            pool.setOnLoadCompleteListener(null);
            pool.release();
            pool = null;
        }
        removeSample();
    }

    private static void writeSample(File file) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeBytes("RIFF"); littleInt(out, 36 + FRAMES * 2);
            out.writeBytes("WAVEfmt "); littleInt(out, 16);
            littleShort(out, 1); littleShort(out, 1); // PCM, mono
            littleInt(out, SAMPLE_RATE); littleInt(out, SAMPLE_RATE * 2);
            littleShort(out, 2); littleShort(out, 16);
            out.writeBytes("data"); littleInt(out, FRAMES * 2);

            int noiseSeed = 0x51f0d1a3;
            for (int i = 0; i < FRAMES; i++) {
                double t = (double) i / SAMPLE_RATE;
                noiseSeed ^= noiseSeed << 13;
                noiseSeed ^= noiseSeed >>> 17;
                noiseSeed ^= noiseSeed << 5;
                double noise = ((noiseSeed >>> 8) / 8388607.5 - 1.0) * 0.12 * Math.exp(-t / 0.0016);
                double strike = 0.13 * tone(t, 1970) * Math.exp(-t / 0.0024)
                    + 0.10 * tone(t, 3220) * Math.exp(-t / 0.0013);
                double body = (0.22 * tone(t, 620) + 0.10 * tone(t, 970)) * Math.exp(-t / 0.010);
                double envelope = Math.min(1, i / 9.0) * Math.min(1, (FRAMES - 1 - i) / 100.0);
                littleShort(out, (int) Math.round(15000 * envelope * (noise + strike + body)));
            }
        }
    }

    private static double tone(double time, double frequency) {
        return Math.sin(2 * Math.PI * time * frequency);
    }

    private static void littleShort(DataOutputStream out, int value) throws IOException {
        out.writeByte(value); out.writeByte(value >>> 8);
    }

    private static void littleInt(DataOutputStream out, int value) throws IOException {
        littleShort(out, value); littleShort(out, value >>> 16);
    }
}
