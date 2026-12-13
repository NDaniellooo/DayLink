package com.daylauncher.daylink.core.net;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cifrado autenticado extremo a extremo (AES-128-GCM) usando JCE estándar de Java 8.
 * Sin secretos hardcodeados: cada sesión P2P deriva su clave de un token efímero de sala.
 */
public final class CryptoSession {
    private static final int NONCE_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RNG = new SecureRandom();

    private final SecretKey key;
    private final int saltPrefix;
    private final AtomicLong txCounter = new AtomicLong(1L);

    public CryptoSession(byte[] key16) {
        if (key16 == null || key16.length != 16) {
            throw new IllegalArgumentException("Se requiere clave AES de 16 bytes");
        }
        this.key = new SecretKeySpec(key16, "AES");
        this.saltPrefix = RNG.nextInt();
    }

    public static CryptoSession fromSessionToken(String roomToken) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha.digest(("DayLinkP2P::" + roomToken).getBytes(StandardCharsets.UTF_8));
            byte[] key16 = new byte[16];
            System.arraycopy(digest, 0, key16, 0, 16);
            return new CryptoSession(key16);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo derivar clave de sesión", e);
        }
    }

    public static String generateRoomToken() {
        byte[] rnd = new byte[18];
        RNG.nextBytes(rnd);
        StringBuilder sb = new StringBuilder(36);
        for (byte b : rnd) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }

    public byte[] encrypt(byte[] plaintext) throws Exception {
        byte[] nonce = new byte[NONCE_LEN];
        ByteBuffer nb = ByteBuffer.wrap(nonce);
        nb.putInt(saltPrefix);
        nb.putLong(txCounter.getAndIncrement());

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
        byte[] ct = cipher.doFinal(plaintext);

        byte[] packet = new byte[NONCE_LEN + ct.length];
        System.arraycopy(nonce, 0, packet, 0, NONCE_LEN);
        System.arraycopy(ct, 0, packet, NONCE_LEN, ct.length);
        return packet;
    }

    public byte[] decrypt(byte[] packet, int len) throws Exception {
        if (packet == null || len <= NONCE_LEN + 16) {
            throw new IllegalArgumentException("Paquete cifrado truncado");
        }
        byte[] nonce = new byte[NONCE_LEN];
        System.arraycopy(packet, 0, nonce, 0, NONCE_LEN);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
        return cipher.doFinal(packet, NONCE_LEN, len - NONCE_LEN);
    }
}
