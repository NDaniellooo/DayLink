package com.daylauncher.daylink.core.audio;

import com.daylauncher.daylink.core.api.AcousticsMode;
import com.daylauncher.daylink.core.api.GameState;
import com.daylauncher.daylink.core.api.Platform;
import com.daylauncher.daylink.core.config.DayLinkConfig;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Motor de audio independiente basado en javax.sound (NO depende de OpenAL de Minecraft).
 * Garantía: mientras voiceEnabled == false, no existe ningún hilo activo ni se toca ningún dispositivo.
 */
public final class VoiceEngine {
    public static final int SAMPLE_RATE = 16000;
    public static final int FRAME_SAMPLES = 320; // 20 ms

    public interface VoicePacketSink {
        void onEncodedFrame(byte[] muLawFrame);
    }

    private final DayLinkConfig config;
    private final Platform platform;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Map<String, OutputChannel> remoteChannels = new ConcurrentHashMap<String, OutputChannel>();
    private final OutputChannel selfTestChannel = new OutputChannel();

    private volatile GameState latestState = GameState.EMPTY;
    private volatile VoicePacketSink packetSink;
    private volatile boolean selfTestEnabled = false;
    private volatile boolean localTalking = false;
    private volatile float currentMicLevel = 0.0f;

    private float hpPrevIn = 0f;
    private float hpPrevOut = 0f;

    public VoiceEngine(DayLinkConfig config, Platform platform) {
        this.config = config;
        this.platform = platform;
    }

    public void setPacketSink(VoicePacketSink sink) {
        this.packetSink = sink;
    }

    public void updateGameState(GameState state) {
        if (state != null) {
            this.latestState = state;
        }
    }

    public boolean isRunning() { return running.get(); }
    public boolean isSelfTestEnabled() { return selfTestEnabled; }
    public boolean isLocalTalking() { return localTalking; }
    public float getCurrentMicLevel() { return currentMicLevel; }

    public void setSelfTestEnabled(boolean enabled) {
        if (!config.voiceEnabled) {
            selfTestEnabled = false;
            return;
        }
        selfTestEnabled = enabled;
    }

    public AcousticsMode getEffectiveEnvironment() {
        AcousticsMode configured = config.getAcousticsModeEnum();
        if (configured != AcousticsMode.AUTO) {
            return configured;
        }
        return latestState.detectedEnvironment != null ? latestState.detectedEnvironment : AcousticsMode.OUTDOOR;
    }

    public void syncWithConfig() {
        if (config.voiceEnabled) {
            startIfNeeded();
        } else {
            stop();
        }
    }

    public void startIfNeeded() {
        if (!config.voiceEnabled) return;
        if (!running.compareAndSet(false, true)) return;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                captureLoop();
            }
        }, "DayLink-Voice3D-Capture");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        running.set(false);
        selfTestEnabled = false;
        localTalking = false;
        currentMicLevel = 0f;
        for (OutputChannel ch : remoteChannels.values()) {
            ch.close();
        }
        remoteChannels.clear();
        selfTestChannel.close();
    }

    public void onIncomingVoice(String senderUuid, byte[] muLawFrame) {
        if (!config.voiceEnabled || config.deafened || muLawFrame == null || muLawFrame.length == 0) {
            return;
        }
        GameState st = latestState;
        if (!st.inWorld || senderUuid == null || senderUuid.equals(st.playerUuid)) return;
        GameState.RemotePlayer rp = st.remotePlayers.get(senderUuid);
        if (rp == null) return;

        VoiceDsp3D.SpatialParams sp = VoiceDsp3D.computeSpatial(
                st.x, st.y, st.z, st.yaw,
                rp.x, rp.y, rp.z,
                config.maxHearDistance, rp.occluded, getEffectiveEnvironment()
        );
        if (sp.distance >= sp.maxDistance) return;

        short[] pcm = AudioCodec.decodeMuLaw(muLawFrame);
        OutputChannel ch = remoteChannels.get(senderUuid);
        if (ch == null) {
            ch = new OutputChannel();
            OutputChannel prev = remoteChannels.putIfAbsent(senderUuid, ch);
            if (prev != null) ch = prev;
        }
        ch.play(pcm, sp, config.masterVolume);
    }

    private void captureLoop() {
        AudioFormat fmt = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        TargetDataLine mic = null;
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
            if (!AudioSystem.isLineSupported(info)) {
                platform.logWarn("[DayLink] Micrófono no disponible en el sistema.");
                return;
            }
            mic = (TargetDataLine) AudioSystem.getLine(info);
            mic.open(fmt, FRAME_SAMPLES * 4);
            mic.start();

            byte[] rawBuf = new byte[FRAME_SAMPLES * 2];
            short[] pcm = new short[FRAME_SAMPLES];
            int hangFrames = 0;

            while (running.get() && config.voiceEnabled) {
                int read = mic.read(rawBuf, 0, rawBuf.length);
                if (read < rawBuf.length) continue;

                double sumSq = 0.0;
                float gain = Math.max(0.0f, config.micGain);
                for (int i = 0; i < FRAME_SAMPLES; i++) {
                    float x = (short) ((rawBuf[i * 2] & 0xFF) | (rawBuf[i * 2 + 1] << 8));
                    float y = 0.965f * (hpPrevOut + x - hpPrevIn);
                    hpPrevIn = x;
                    hpPrevOut = y;
                    float boosted = Math.max(-32767f, Math.min(32767f, y * gain));
                    pcm[i] = (short) boosted;
                    double f = boosted / 32768.0;
                    sumSq += f * f;
                }
                float rms = (float) Math.sqrt(sumSq / FRAME_SAMPLES);
                currentMicLevel = Math.min(1.0f, Math.max(rms * 3.8f, currentMicLevel * 0.72f));

                if (config.micMuted) {
                    localTalking = false;
                    continue;
                }

                boolean transmit;
                if (config.pushToTalk) {
                    transmit = platform.isPushToTalkKeyDown();
                } else {
                    if (rms >= config.getNoiseGateRmsThreshold()) {
                        hangFrames = 14;
                    }
                    transmit = hangFrames > 0;
                    if (hangFrames > 0) hangFrames--;
                }
                localTalking = transmit;
                if (!transmit) continue;

                if (selfTestEnabled && !config.deafened) {
                    VoiceDsp3D.SpatialParams testSp = new VoiceDsp3D.SpatialParams(
                            6.0f, config.maxHearDistance, 0.0f, 0.0f, false, getEffectiveEnvironment()
                    );
                    selfTestChannel.play(pcm, testSp, config.masterVolume);
                }

                VoicePacketSink sink = packetSink;
                if (sink != null && latestState.inWorld) {
                    sink.onEncodedFrame(AudioCodec.encodeMuLaw(pcm));
                }
            }
        } catch (Exception e) {
            platform.logWarn("[DayLink] Captura de voz detenida de forma segura: " + e.getMessage());
        } finally {
            if (mic != null) {
                try { mic.stop(); mic.close(); } catch (Exception ignored) {}
            }
            running.set(false);
            localTalking = false;
        }
    }

    private static final class OutputChannel {
        private final VoiceDsp3D dsp = new VoiceDsp3D();
        private SourceDataLine line;

        private void ensureOpen() {
            if (line != null && line.isOpen()) return;
            try {
                AudioFormat stereoFmt = new AudioFormat(SAMPLE_RATE, 16, 2, true, false);
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, stereoFmt);
                if (AudioSystem.isLineSupported(info)) {
                    line = (SourceDataLine) AudioSystem.getLine(info);
                    line.open(stereoFmt, FRAME_SAMPLES * 8);
                    line.start();
                }
            } catch (Exception ignored) {
            }
        }

        synchronized void play(short[] pcm, VoiceDsp3D.SpatialParams sp, float masterVol) {
            ensureOpen();
            if (line == null) return;
            byte[] stereo = dsp.processStereoFrame(pcm, sp, masterVol);
            line.write(stereo, 0, stereo.length);
        }

        synchronized void close() {
            if (line != null) {
                try { line.stop(); line.close(); } catch (Exception ignored) {}
                line = null;
            }
        }
    }
}
