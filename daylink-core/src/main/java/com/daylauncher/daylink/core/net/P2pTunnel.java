package com.daylauncher.daylink.core.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Túnel P2P Wi-Fi a Wi-Fi (UDP Hole-Punching + AES-GCM + Multiplexado Minecraft TCP y Voz 3D).
 * Permite que un jugador en cualquier país se una al mundo local del anfitrión sin servidor dedicado:
 * - Anfitrión: abre puerto LAN local + UDP hole-punching; reenvía streams encriptados a 127.0.0.1:<lanPort>.
 * - Invitado: abre proxy TCP local en 127.0.0.1:<proxyPort> al que Minecraft se conecta normalmente;
 *   el tráfico de juego y el audio 3D viajan cifrados directo por UDP hasta el PC del anfitrión.
 */
public final class P2pTunnel {
    public static final byte TYPE_PUNCH = 0x01;
    public static final byte TYPE_TCP_OPEN = 0x02;
    public static final byte TYPE_TCP_DATA = 0x03;
    public static final byte TYPE_TCP_CLOSE = 0x04;
    public static final byte TYPE_VOICE_3D = 0x05;

    public interface VoiceReceiver {
        void onRemoteVoice(String senderUuid, byte[] muLawFrame);
    }

    private final CryptoSession crypto;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger nextStreamId = new AtomicInteger(1);
    private final Map<Integer, Socket> activeStreams = new ConcurrentHashMap<Integer, Socket>();

    private DatagramSocket udpSocket;
    private ServerSocket guestProxyServer;
    private volatile InetSocketAddress remotePeer;
    private volatile InetSocketAddress publicEndpoint;
    private volatile int localLanPort = -1;
    private volatile int guestProxyPort = -1;
    private volatile boolean isHost = false;
    private volatile VoiceReceiver voiceReceiver;

    public P2pTunnel(String roomToken) {
        this.crypto = CryptoSession.fromSessionToken(roomToken);
    }

    public void setVoiceReceiver(VoiceReceiver receiver) {
        this.voiceReceiver = receiver;
    }

    public InetSocketAddress getPublicEndpoint() { return publicEndpoint; }
    public int getLocalUdpPort() { return udpSocket != null ? udpSocket.getLocalPort() : -1; }
    public int getGuestProxyPort() { return guestProxyPort; }
    public boolean isRunning() { return running.get(); }

    public InetSocketAddress startAsHost(int lanPort, String customStun) throws IOException {
        if (!running.compareAndSet(false, true)) return publicEndpoint;
        this.isHost = true;
        this.localLanPort = lanPort;
        this.udpSocket = new DatagramSocket(0);
        this.publicEndpoint = StunClient.discoverPublicEndpoint(udpSocket, customStun);
        if (this.publicEndpoint == null) {
            this.publicEndpoint = new InetSocketAddress("127.0.0.1", udpSocket.getLocalPort());
        }
        startUdpLoops();
        return this.publicEndpoint;
    }

    public int startAsGuest(InetSocketAddress hostEndpoint, String customStun) throws IOException {
        if (!running.compareAndSet(false, true)) return guestProxyPort;
        this.isHost = false;
        this.remotePeer = hostEndpoint;
        this.udpSocket = new DatagramSocket(0);
        this.publicEndpoint = StunClient.discoverPublicEndpoint(udpSocket, customStun);
        this.guestProxyServer = new ServerSocket(0);
        this.guestProxyPort = guestProxyServer.getLocalPort();

        startUdpLoops();
        startGuestAcceptLoop();
        sendEncrypted(TYPE_PUNCH, 0, new byte[0]);
        return this.guestProxyPort;
    }

    public void connectToPeer(InetSocketAddress peer) {
        this.remotePeer = peer;
        if (running.get() && peer != null) {
            sendEncrypted(TYPE_PUNCH, 0, new byte[0]);
        }
    }

    public void sendVoiceFrame(String senderUuid, byte[] muLawFrame) {
        if (!running.get() || remotePeer == null || muLawFrame == null || muLawFrame.length == 0) return;
        byte[] idBytes = (senderUuid == null ? "" : senderUuid).getBytes(StandardCharsets.UTF_8);
        ByteBuffer payload = ByteBuffer.allocate(2 + idBytes.length + muLawFrame.length);
        payload.putShort((short) idBytes.length);
        payload.put(idBytes);
        payload.put(muLawFrame);
        sendEncrypted(TYPE_VOICE_3D, 0, payload.array());
    }

    private void startUdpLoops() {
        Thread rx = new Thread(new Runnable() {
            @Override
            public void run() {
                udpReceiveLoop();
            }
        }, "DayLink-P2P-RX");
        rx.setDaemon(true);
        rx.start();

        Thread ka = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running.get()) {
                    try {
                        if (remotePeer != null) {
                            sendEncrypted(TYPE_PUNCH, 0, new byte[0]);
                        }
                        Thread.sleep(3000L);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }, "DayLink-P2P-KeepAlive");
        ka.setDaemon(true);
        ka.start();
    }

    private void startGuestAcceptLoop() {
        Thread acc = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running.get() && guestProxyServer != null && !guestProxyServer.isClosed()) {
                    try {
                        Socket localClient = guestProxyServer.accept();
                        int sid = nextStreamId.getAndIncrement();
                        activeStreams.put(sid, localClient);
                        sendEncrypted(TYPE_TCP_OPEN, sid, new byte[0]);
                        pumpTcpToUdp(sid, localClient);
                    } catch (IOException ignored) {
                    }
                }
            }
        }, "DayLink-P2P-GuestProxy");
        acc.setDaemon(true);
        acc.start();
    }

    private void udpReceiveLoop() {
        byte[] buf = new byte[65507];
        DatagramPacket pkt = new DatagramPacket(buf, buf.length);
        while (running.get() && udpSocket != null && !udpSocket.isClosed()) {
            try {
                udpSocket.receive(pkt);
                byte[] plain = crypto.decrypt(pkt.getData(), pkt.getLength());
                if (plain.length < 5) continue;

                // Actualizar dirección remota real tras NAT traversal
                remotePeer = new InetSocketAddress(pkt.getAddress(), pkt.getPort());

                ByteBuffer bb = ByteBuffer.wrap(plain);
                byte type = bb.get();
                int streamId = bb.getInt();
                byte[] body = new byte[plain.length - 5];
                bb.get(body);

                handleFrame(type, streamId, body);
            } catch (Exception ignored) {
            }
        }
    }

    private void handleFrame(byte type, int streamId, byte[] body) {
        if (type == TYPE_PUNCH) {
            return;
        }
        if (type == TYPE_VOICE_3D) {
            VoiceReceiver vr = voiceReceiver;
            if (vr != null && body.length > 2) {
                ByteBuffer bb = ByteBuffer.wrap(body);
                int idLen = bb.getShort() & 0xFFFF;
                if (2 + idLen < body.length) {
                    byte[] idBytes = new byte[idLen];
                    bb.get(idBytes);
                    byte[] audio = new byte[body.length - 2 - idLen];
                    bb.get(audio);
                    vr.onRemoteVoice(new String(idBytes, StandardCharsets.UTF_8), audio);
                }
            }
            return;
        }
        if (type == TYPE_TCP_OPEN && isHost && localLanPort > 0) {
            try {
                Socket lanSock = new Socket("127.0.0.1", localLanPort);
                activeStreams.put(streamId, lanSock);
                pumpTcpToUdp(streamId, lanSock);
            } catch (IOException e) {
                sendEncrypted(TYPE_TCP_CLOSE, streamId, new byte[0]);
            }
            return;
        }
        if (type == TYPE_TCP_DATA) {
            Socket s = activeStreams.get(streamId);
            if (s != null && !s.isClosed()) {
                try {
                    OutputStream os = s.getOutputStream();
                    os.write(body);
                    os.flush();
                } catch (IOException e) {
                    closeStream(streamId);
                }
            }
            return;
        }
        if (type == TYPE_TCP_CLOSE) {
            closeStream(streamId);
        }
    }

    private void pumpTcpToUdp(final int streamId, final Socket sock) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                byte[] chunk = new byte[1200]; // Seguro bajo MTU 1500
                try {
                    InputStream is = sock.getInputStream();
                    int n;
                    while (running.get() && (n = is.read(chunk)) != -1) {
                        byte[] copy = new byte[n];
                        System.arraycopy(chunk, 0, copy, 0, n);
                        sendEncrypted(TYPE_TCP_DATA, streamId, copy);
                    }
                } catch (IOException ignored) {
                } finally {
                    sendEncrypted(TYPE_TCP_CLOSE, streamId, new byte[0]);
                    closeStream(streamId);
                }
            }
        }, "DayLink-P2P-Stream-" + streamId);
        t.setDaemon(true);
        t.start();
    }

    private void sendEncrypted(byte type, int streamId, byte[] body) {
        InetSocketAddress peer = remotePeer;
        if (peer == null || udpSocket == null || udpSocket.isClosed()) return;
        try {
            ByteBuffer plain = ByteBuffer.allocate(5 + body.length);
            plain.put(type);
            plain.putInt(streamId);
            plain.put(body);
            byte[] enc = crypto.encrypt(plain.array());
            udpSocket.send(new DatagramPacket(enc, enc.length, peer));
        } catch (Exception ignored) {
        }
    }

    private void closeStream(int streamId) {
        Socket s = activeStreams.remove(streamId);
        if (s != null) {
            try { s.close(); } catch (IOException ignored) {}
        }
    }

    public void stop() {
        running.set(false);
        for (Socket s : activeStreams.values()) {
            try { s.close(); } catch (IOException ignored) {}
        }
        activeStreams.clear();
        if (guestProxyServer != null) {
            try { guestProxyServer.close(); } catch (IOException ignored) {}
            guestProxyServer = null;
        }
        if (udpSocket != null) {
            udpSocket.close();
            udpSocket = null;
        }
    }
}
