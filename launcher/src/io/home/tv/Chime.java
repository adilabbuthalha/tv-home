package io.home.tv;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** A soft two-strike bell, generated in code (no sound file). Played at prayer time, never at Fajr. */
final class Chime {
    private Chime() {}

    static void play() {
        new Thread(() -> {
            AudioTrack track = null;
            try {
                final int sr = 22050;
                final double dur = 3.0;
                final int n = (int) (sr * dur);
                final double[] freq = {659.25, 987.77, 1318.51};
                final double[] amp = {1.0, 0.40, 0.18};
                final double[] decay = {1.7, 2.6, 3.6};
                double[] mix = new double[n];
                for (int strike = 0; strike < 2; strike++) {
                    int off = (int) (strike * 0.7 * sr);
                    double gain = strike == 0 ? 1.0 : 0.7;
                    for (int i = off; i < n; i++) {
                        double t = (i - off) / (double) sr;
                        double attack = 1 - Math.exp(-90 * t);
                        double v = 0;
                        for (int k = 0; k < freq.length; k++) v += amp[k] * Math.exp(-decay[k] * t) * Math.sin(2 * Math.PI * freq[k] * t);
                        mix[i] += gain * attack * v;
                    }
                }
                short[] pcm = new short[n];
                for (int i = 0; i < n; i++) {
                    double fade = Math.min(1.0, (n - i) / (0.25 * sr));   // no click at the end
                    pcm[i] = (short) Math.max(-32767, Math.min(32767, mix[i] * 0.22 * fade * 32767));
                }
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(n * 2).setTransferMode(AudioTrack.MODE_STATIC).build();
                track.write(pcm, 0, n);
                track.play();
                Thread.sleep((long) (dur * 1000) + 400);
            } catch (Exception e) {
                android.util.Log.w("Chime", "could not play the chime", e);
            } finally {
                if (track != null) { try { track.release(); } catch (Exception ignored) {} }
            }
        }, "chime").start();
    }
}
