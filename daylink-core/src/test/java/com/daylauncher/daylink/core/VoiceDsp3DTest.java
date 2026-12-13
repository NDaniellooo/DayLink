package com.daylauncher.daylink.core;

import com.daylauncher.daylink.core.api.AcousticsMode;
import com.daylauncher.daylink.core.audio.AudioCodec;
import com.daylauncher.daylink.core.audio.VoiceDsp3D;
import org.junit.Assert;
import org.junit.Test;

public class VoiceDsp3DTest {
    @Test
    public void muLawCodecRoundTripPreservesSignal() {
        short[] pcm = new short[320];
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = (short) (Math.sin(i * 0.2) * 14000);
        }
        byte[] enc = AudioCodec.encodeMuLaw(pcm);
        short[] dec = AudioCodec.decodeMuLaw(enc);
        Assert.assertEquals(320, enc.length);
        Assert.assertEquals(320, dec.length);
        Assert.assertTrue(Math.abs(dec[10] - pcm[10]) < 800);
    }

    @Test
    public void outOfRangeProducesSilence() {
        VoiceDsp3D dsp = new VoiceDsp3D();
        short[] pcm = new short[320];
        for (int i = 0; i < pcm.length; i++) pcm[i] = 12000;
        VoiceDsp3D.SpatialParams far = VoiceDsp3D.computeSpatial(0, 64, 0, 0f, 60, 64, 0, 48f, false, AcousticsMode.OUTDOOR);
        byte[] stereo = dsp.processStereoFrame(pcm, far, 1.0f);
        for (byte b : stereo) {
            Assert.assertEquals(0, b);
        }
    }
}
