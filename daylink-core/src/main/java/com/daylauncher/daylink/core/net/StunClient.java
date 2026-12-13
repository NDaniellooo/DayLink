package com.daylauncher.daylink.core.net;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/**
 * Cliente STUN RFC 5389 en Java 8 puro.
 * Descubre la IP y puerto públicos del router Wi-Fi local (XOR-MAPPED-ADDRESS)
 * para realizar UDP hole-punching directo entre dos jugadores (ej. Bolivia <-> EE.UU.)
 * sin necesidad de alquilar ningún servidor de Minecraft.
 */
public final class StunClient {
    private static final int MAGIC_COOKIE = 0x2112A442;
    private static final int BINDING_REQUEST = 0x0001;
    private static final int BINDING_RESPONSE = 0x0101;
    private static final int ATTR_MAPPED_ADDRESS = 0x0001;
    private static final int ATTR_XOR_MAPPED_ADDRESS = 0x0020;

    private static final String[] DEFAULT_STUN_SERVERS = {
            "stun.l.google.com:19302",
            "stun1.l.google.com:19302",
            "stun.cloudflare.com:3478"
    };

    private static final SecureRandom RNG = new SecureRandom();

    private StunClient() {}

    public static byte[] buildBindingRequest(byte[] transactionId12) {
        ByteBuffer buf = ByteBuffer.allocate(20);
        buf.putShort((short) BINDING_REQUEST);
        buf.putShort((short) 0); // length
        buf.putInt(MAGIC_COOKIE);
        buf.put(transactionId12, 0, 12);
        return buf.array();
    }

    public static InetSocketAddress parseBindingResponse(byte[] data, int len, byte[] expectedTxId) {
        if (data == null || len < 20) return null;
        ByteBuffer buf = ByteBuffer.wrap(data, 0, len);
        int msgType = buf.getShort() & 0xFFFF;
        int msgLen = buf.getShort() & 0xFFFF;
        int cookie = buf.getInt();
        if (msgType != BINDING_RESPONSE || cookie != MAGIC_COOKIE) return null;

        byte[] txId = new byte[12];
        buf.get(txId);
        if (expectedTxId != null && expectedTxId.length == 12) {
            for (int i = 0; i < 12; i++) {
                if (txId[i] != expectedTxId[i]) return null;
            }
        }

        int end = Math.min(len, 20 + msgLen);
        InetSocketAddress fallbackMapped = null;
        while (buf.position() + 4 <= end) {
            int attrType = buf.getShort() & 0xFFFF;
            int attrLen = buf.getShort() & 0xFFFF;
            if (buf.position() + attrLen > end) break;
            int attrStart = buf.position();

            if ((attrType == ATTR_XOR_MAPPED_ADDRESS || attrType == ATTR_MAPPED_ADDRESS) && attrLen >= 8) {
                buf.get(); // reserved
                int family = buf.get() & 0xFF;
                int rawPort = buf.getShort() & 0xFFFF;
                if (family == 0x01) { // IPv4
                    byte[] ip = new byte[4];
                    buf.get(ip);
                    int port = rawPort;
                    if (attrType == ATTR_XOR_MAPPED_ADDRESS) {
                        port = rawPort ^ ((MAGIC_COOKIE >>> 16) & 0xFFFF);
                        ip[0] ^= (byte) ((MAGIC_COOKIE >>> 24) & 0xFF);
                        ip[1] ^= (byte) ((MAGIC_COOKIE >>> 16) & 0xFF);
                        ip[2] ^= (byte) ((MAGIC_COOKIE >>> 8) & 0xFF);
                        ip[3] ^= (byte) (MAGIC_COOKIE & 0xFF);
                    }
                    try {
                        InetSocketAddress addr = new InetSocketAddress(InetAddress.getByAddress(ip), port);
                        if (attrType == ATTR_XOR_MAPPED_ADDRESS) return addr;
                        fallbackMapped = addr;
                    } catch (Exception ignored) {
                    }
                }
            }
            int padded = (attrLen + 3) & ~3;
            buf.position(Math.min(end, attrStart + padded));
        }
        return fallbackMapped;
    }

    public static InetSocketAddress discoverPublicEndpoint(DatagramSocket socket, String customStunHostPort) {
        if ("NONE".equalsIgnoreCase(customStunHostPort) || "OFF".equalsIgnoreCase(customStunHostPort)) {
            return null;
        }
        String[] candidates = (customStunHostPort != null && !customStunHostPort.trim().isEmpty())
                ? new String[] { customStunHostPort.trim(), DEFAULT_STUN_SERVERS[0], DEFAULT_STUN_SERVERS[2] }
                : DEFAULT_STUN_SERVERS;

        int prevTimeout = 0;
        try {
            prevTimeout = socket.getSoTimeout();
            socket.setSoTimeout(1800);
            for (String server : candidates) {
                String[] parts = server.split(":");
                if (parts.length != 2) continue;
                String host = parts[0].trim();
                int port = Integer.parseInt(parts[1].trim());
                byte[] txId = new byte[12];
                RNG.nextBytes(txId);
                byte[] req = buildBindingRequest(txId);
                try {
                    InetAddress addr = InetAddress.getByName(host);
                    socket.send(new DatagramPacket(req, req.length, addr, port));
                    byte[] respBuf = new byte[512];
                    DatagramPacket resp = new DatagramPacket(respBuf, respBuf.length);
                    socket.receive(resp);
                    InetSocketAddress mapped = parseBindingResponse(resp.getData(), resp.getLength(), txId);
                    if (mapped != null) return mapped;
                } catch (IOException ignored) {
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { socket.setSoTimeout(prevTimeout); } catch (Exception ignored) {}
        }
        return null;
    }
}
