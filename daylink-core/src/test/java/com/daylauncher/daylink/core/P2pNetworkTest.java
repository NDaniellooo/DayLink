package com.daylauncher.daylink.core;

import com.daylauncher.daylink.core.net.CryptoSession;
import com.daylauncher.daylink.core.net.P2pTunnel;
import com.daylauncher.daylink.core.net.StunClient;
import org.junit.Assert;
import org.junit.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class P2pNetworkTest {
    @Test
    public void aesGcmEncryptDecryptAndTamperDetection() throws Exception {
        String token = CryptoSession.generateRoomToken();
        CryptoSession s1 = CryptoSession.fromSessionToken(token);
        CryptoSession s2 = CryptoSession.fromSessionToken(token);

        byte[] msg = "Hola desde Bolivia a Estados Unidos".getBytes(StandardCharsets.UTF_8);
        byte[] enc = s1.encrypt(msg);
        byte[] dec = s2.decrypt(enc, enc.length);
        Assert.assertArrayEquals(msg, dec);

        // Alterar 1 bit debe fallar la autenticación GCM
        enc[enc.length - 1] ^= 0x01;
        boolean failed = false;
        try {
            s2.decrypt(enc, enc.length);
        } catch (Exception expected) {
            failed = true;
        }
        Assert.assertTrue("AES-GCM debe rechazar paquetes manipulados", failed);
    }

    @Test
    public void stunXorMappedAddressParsesCorrectly() {
        byte[] txId = new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
        int cookie = 0x2112A442;
        int targetPort = 25565;
        byte[] targetIp = new byte[] {(byte) 203, 0, 113, 42};

        ByteBuffer resp = ByteBuffer.allocate(32);
        resp.putShort((short) 0x0101); // Binding Response
        resp.putShort((short) 12);     // attr length
        resp.putInt(cookie);
        resp.put(txId);
        resp.putShort((short) 0x0020); // XOR-MAPPED-ADDRESS
        resp.putShort((short) 8);
        resp.put((byte) 0);
        resp.put((byte) 1); // IPv4
        resp.putShort((short) (targetPort ^ ((cookie >>> 16) & 0xFFFF)));
        resp.put((byte) (targetIp[0] ^ ((cookie >>> 24) & 0xFF)));
        resp.put((byte) (targetIp[1] ^ ((cookie >>> 16) & 0xFF)));
        resp.put((byte) (targetIp[2] ^ ((cookie >>> 8) & 0xFF)));
        resp.put((byte) (targetIp[3] ^ (cookie & 0xFF)));

        InetSocketAddress parsed = StunClient.parseBindingResponse(resp.array(), resp.position(), txId);
        Assert.assertNotNull(parsed);
        Assert.assertEquals("203.0.113.42", parsed.getAddress().getHostAddress());
        Assert.assertEquals(25565, parsed.getPort());
    }

    @Test
    public void p2pEncryptedTunnelForwardsTcpAndVoice() throws Exception {
        final String token = CryptoSession.generateRoomToken();
        final ServerSocket fakeLanServer = new ServerSocket(0);
        final CountDownLatch voiceLatch = new CountDownLatch(1);
        final AtomicReference<String> receivedUuid = new AtomicReference<String>();

        Thread echo = new Thread(new Runnable() {
            @Override
            public void run() {
                try (Socket s = fakeLanServer.accept()) {
                    InputStream is = s.getInputStream();
                    OutputStream os = s.getOutputStream();
                    byte[] b = new byte[64];
                    int n = is.read(b);
                    if (n > 0) {
                        os.write(b, 0, n);
                        os.flush();
                    }
                } catch (Exception ignored) {}
            }
        });
        echo.setDaemon(true);
        echo.start();

        P2pTunnel host = new P2pTunnel(token);
        P2pTunnel guest = new P2pTunnel(token);
        try {
            host.setVoiceReceiver(new P2pTunnel.VoiceReceiver() {
                @Override
                public void onRemoteVoice(String senderUuid, byte[] muLawFrame) {
                    receivedUuid.set(senderUuid);
                    voiceLatch.countDown();
                }
            });
            // Sin STUN externo para test determinista offline (inmune a NAT)
            host.startAsHost(fakeLanServer.getLocalPort(), "NONE");
            int proxyPort = guest.startAsGuest(new InetSocketAddress("127.0.0.1", host.getLocalUdpPort()), "NONE");

            // Probar voz 3D P2P cifrada
            guest.sendVoiceFrame("player-uuid-123", new byte[] {10, 20, 30, 40});
            Assert.assertTrue(voiceLatch.await(3, TimeUnit.SECONDS));
            Assert.assertEquals("player-uuid-123", receivedUuid.get());

            // Probar stream TCP de Minecraft sobre el túnel UDP cifrado
            try (Socket mcClient = new Socket("127.0.0.1", proxyPort)) {
                mcClient.setSoTimeout(3000);
                mcClient.getOutputStream().write("MC_PING".getBytes(StandardCharsets.UTF_8));
                mcClient.getOutputStream().flush();
                byte[] reply = new byte[16];
                int n = mcClient.getInputStream().read(reply);
                Assert.assertEquals("MC_PING", new String(reply, 0, n, StandardCharsets.UTF_8));
            }
        } finally {
            guest.stop();
            host.stop();
            fakeLanServer.close();
        }
    }
}
