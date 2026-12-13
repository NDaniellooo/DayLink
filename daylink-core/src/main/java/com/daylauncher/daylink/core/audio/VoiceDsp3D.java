package com.daylauncher.daylink.core.audio;

import com.daylauncher.daylink.core.api.AcousticsMode;

/**
 * Motor DSP 3D espacial puro en Java 8:
 * - Atenuación por distancia hasta Alcance 3D
 * - Paneo estéreo según yaw del oyente + retardo interaural (ITD) + sombra acústica de la cabeza
 * - Reverb Schroeder (4 filtros Comb + 2 All-Pass) para Cueva, Cerrado y Aire libre
 * - Atenuación por oclusión tras paredes
 */
public final class VoiceDsp3D {
    public static final class SpatialParams {
        public float distance;
        public float maxDistance;
        public float stereoPan;     // -1.0 izquierda .. +1.0 derecha
        public float behindFactor;  // 0.0 frente .. 1.0 detrás
        public boolean occluded;
        public AcousticsMode environment;

        public SpatialParams(float distance, float maxDistance, float stereoPan, float behindFactor, boolean occluded, AcousticsMode environment) {
            this.distance = distance;
            this.maxDistance = maxDistance;
            this.stereoPan = stereoPan;
            this.behindFactor = behindFactor;
            this.occluded = occluded;
            this.environment = environment == null ? AcousticsMode.OUTDOOR : environment;
        }
    }

    private final float[] c1 = new float[557];
    private final float[] c2 = new float[613];
    private final float[] c3 = new float[677];
    private final float[] c4 = new float[733];
    private final float[] a1 = new float[113];
    private final float[] a2 = new float[179];
    private final float[] pd = new float[640];
    private final float[] itd = new float[16];
    private int i1, i2, i3, i4, ia1, ia2, ipd, iitd;
    private float lpAir, lpDamp, lpSl, lpSr;

    public static SpatialParams computeSpatial(
            double listenerX, double listenerY, double listenerZ, float listenerYawDeg,
            double speakerX, double speakerY, double speakerZ,
            float maxDistance, boolean occluded, AcousticsMode env
    ) {
        double dx = speakerX - listenerX;
        double dy = speakerY - listenerY;
        double dz = speakerZ - listenerZ;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        float pan = 0f;
        float behind = 0f;
        if (dist > 0.2) {
            double yawRad = Math.toRadians(listenerYawDeg);
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);
            double horiz = Math.hypot(dx, dz);
            if (horiz > 0.05) {
                pan = (float) Math.max(-1.0, Math.min(1.0, (dx * rightX + dz * rightZ) / horiz));
                double fwdDot = (dx * fwdX + dz * fwdZ) / horiz;
                behind = (float) Math.max(0.0, -fwdDot);
            }
        }
        return new SpatialParams((float) dist, maxDistance, pan, behind, occluded, env);
    }

    /** Procesa un frame mono PCM16 y genera bytes PCM16 estéreo (little-endian). */
    public byte[] processStereoFrame(short[] pcm, SpatialParams p, float masterVolume) {
        byte[] out = new byte[pcm.length * 4];
        if (p.distance >= p.maxDistance || masterVolume <= 0.001f) {
            return out;
        }

        float d = Math.max(0f, p.distance);
        float maxD = Math.max(1f, p.maxDistance);
        float roll = Math.max(0f, 1f - (d / maxD));
        float distGain = (float) ((1.0 / (1.0 + 0.14 * d)) * Math.pow(roll, 0.85));
        float airAlpha = Math.max(0.24f, 1.0f - 0.68f * (d / maxD));

        if (p.occluded) {
            distGain *= 0.56f;
            airAlpha = Math.min(airAlpha, 0.24f);
        }
        if (p.behindFactor > 0f) {
            distGain *= (1.0f - 0.18f * p.behindFactor);
            airAlpha = Math.min(airAlpha, 1.0f - 0.28f * p.behindFactor);
        }

        float wetMix, fb, damp;
        int pdOff;
        if (p.environment == AcousticsMode.CAVE) {
            wetMix = 0.54f; fb = 0.78f; damp = 0.22f; pdOff = 320;
        } else if (p.environment == AcousticsMode.INDOOR) {
            wetMix = 0.24f; fb = 0.42f; damp = 0.48f; pdOff = 96;
            airAlpha = Math.min(airAlpha, 0.78f);
        } else {
            wetMix = 0.0f; fb = 0.0f; damp = 0.5f; pdOff = 1;
        }

        float pan = Math.max(-1f, Math.min(1f, p.stereoPan));
        int itdSamples = Math.round(Math.abs(pan) * 10f);
        int delayL = pan > 0 ? itdSamples : 0;
        int delayR = pan < 0 ? itdSamples : 0;
        float shadowL = Math.max(0.42f, 1.0f - 0.50f * Math.max(0f, pan));
        float shadowR = Math.max(0.42f, 1.0f - 0.50f * Math.max(0f, -pan));

        float gainL = (float) Math.sqrt(0.5 * (1.0 - pan * 0.88)) * distGain * masterVolume;
        float gainR = (float) Math.sqrt(0.5 * (1.0 + pan * 0.88)) * distGain * masterVolume;
        float wetGain = (0.45f + 0.55f * distGain) * wetMix * masterVolume;
        float dryScale = 1.0f - wetMix * 0.28f;

        for (int k = 0; k < pcm.length; k++) {
            float dry = pcm[k] / 32768.0f;
            lpAir += airAlpha * (dry - lpAir);
            float sig = airAlpha < 0.999f ? lpAir : dry;

            itd[iitd] = sig;
            float rawL = itd[(iitd - delayL) & 15];
            float rawR = itd[(iitd - delayR) & 15];
            iitd = (iitd + 1) & 15;

            lpSl += shadowL * (rawL - lpSl);
            lpSr += shadowR * (rawR - lpSr);
            float dirL = shadowL < 0.99f ? lpSl : rawL;
            float dirR = shadowR < 0.99f ? lpSr : rawR;

            float revL = 0f;
            float revR = 0f;
            if (wetMix > 0.01f) {
                pd[ipd] = sig;
                float delayedIn = pd[(ipd - pdOff + pd.length) % pd.length];
                ipd = (ipd + 1) % pd.length;

                float y1 = c1[i1], y2 = c2[i2], y3 = c3[i3], y4 = c4[i4];
                lpDamp += (1.0f - damp) * ((y1 + y2 + y3 + y4) * 0.25f - lpDamp);
                c1[i1] = delayedIn + y1 * fb;
                c2[i2] = delayedIn + y2 * (fb * 0.97f);
                c3[i3] = delayedIn + y3 * (fb * 0.94f);
                c4[i4] = delayedIn + y4 * (fb * 0.91f);
                i1 = (i1 + 1) % c1.length; i2 = (i2 + 1) % c2.length;
                i3 = (i3 + 1) % c3.length; i4 = (i4 + 1) % c4.length;

                float ap1In = (y1 + y3) * 0.5f, ap1Buf = a1[ia1];
                float ap1Out = -0.5f * ap1In + ap1Buf;
                a1[ia1] = ap1In + 0.5f * ap1Buf;
                ia1 = (ia1 + 1) % a1.length;

                float ap2In = (y2 + y4) * 0.5f, ap2Buf = a2[ia2];
                float ap2Out = -0.5f * ap2In + ap2Buf;
                a2[ia2] = ap2In + 0.5f * ap2Buf;
                ia2 = (ia2 + 1) % a2.length;

                revL = ap1Out * 0.72f + lpDamp * 0.28f;
                revR = ap2Out * 0.72f + lpDamp * 0.28f;
            }

            float mixL = dirL * gainL * dryScale + revL * wetGain;
            float mixR = dirR * gainR * dryScale + revR * wetGain;
            if (Math.abs(mixL) > 0.92f) mixL = (float) Math.tanh(mixL);
            if (Math.abs(mixR) > 0.92f) mixR = (float) Math.tanh(mixR);

            int sL = (int) (mixL * 32767f);
            int sR = (int) (mixR * 32767f);
            int off = k * 4;
            out[off] = (byte) (sL & 0xFF);
            out[off + 1] = (byte) ((sL >> 8) & 0xFF);
            out[off + 2] = (byte) (sR & 0xFF);
            out[off + 3] = (byte) ((sR >> 8) & 0xFF);
        }
        return out;
    }
}
