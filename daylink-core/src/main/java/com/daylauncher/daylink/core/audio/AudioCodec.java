package com.daylauncher.daylink.core.audio;

/**
 * Códec de voz G.711 μ-law (estándar ITU-T G.711, libre de patentes y compatible con Java 8 puro).
 * Compresión 2:1 (16-bit PCM -> 8-bit) con latencia cero por muestra y sin dependencias nativas.
 */
public final class AudioCodec {
    private static final int BIAS = 0x84;
    private static final int CLIP = 32635;
    private static final short[] DECODE_TABLE = new short[256];

    static {
        for (int i = 0; i < 256; i++) {
            int u = ~i & 0xFF;
            int sign = u & 0x80;
            int exp = (u >> 4) & 0x07;
            int mant = u & 0x0F;
            int sample = ((mant << 3) + BIAS) << exp;
            sample -= BIAS;
            DECODE_TABLE[i] = (short) (sign != 0 ? -sample : sample);
        }
    }

    private AudioCodec() {}

    public static byte[] encodeMuLaw(short[] pcm) {
        byte[] out = new byte[pcm.length];
        for (int i = 0; i < pcm.length; i++) {
            int s = pcm[i];
            int sign = (s < 0) ? 0x80 : 0;
            if (s < 0) s = -s;
            if (s > CLIP) s = CLIP;
            s += BIAS;
            int exp = 7;
            for (int mask = 0x4000; (s & mask) == 0 && exp > 0; exp--, mask >>= 1) {
            }
            int mant = (s >> (exp + 3)) & 0x0F;
            out[i] = (byte) (~(sign | (exp << 4) | mant));
        }
        return out;
    }

    public static short[] decodeMuLaw(byte[] encoded) {
        short[] out = new short[encoded.length];
        for (int i = 0; i < encoded.length; i++) {
            out[i] = DECODE_TABLE[encoded[i] & 0xFF];
        }
        return out;
    }
}
