package dev.cheesecosmetic.net;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class Epa {
    private Epa() {
    }

    public static final class EpaException extends Exception {
        public EpaException(String message) {
            super(message);
        }

        public EpaException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public record Unwrapped(byte[] dataKey) {
    }

    public static boolean validAssetId(String value) {
        if (value == null || value.length() != 32) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) return false;
        }
        return true;
    }

    public static byte[] hmacSha256(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] realKey = key.length == 0 ? new byte[32] : key;
            mac.init(new SecretKeySpec(realKey, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    public static byte[] hkdfSha256(byte[] ikm, byte[] salt, byte[] info, int length) {
        byte[] prk = hmacSha256(salt.length == 0 ? new byte[32] : salt, ikm);
        byte[] output = new byte[length];
        byte[] previous = new byte[0];
        int at = 0;
        int counter = 1;
        while (at < length) {
            byte[] input = new byte[previous.length + info.length + 1];
            System.arraycopy(previous, 0, input, 0, previous.length);
            System.arraycopy(info, 0, input, previous.length, info.length);
            input[input.length - 1] = (byte) counter;
            previous = hmacSha256(prk, input);
            int take = Math.min(previous.length, length - at);
            System.arraycopy(previous, 0, output, at, take);
            at += take;
            counter++;
        }
        return output;
    }

    public static byte[] sessionKey(byte[] tokenUtf8, String wrapSalt, String wrapInfo) {
        byte[] salt = wrapSalt == null ? new byte[0] : wrapSalt.getBytes(StandardCharsets.UTF_8);
        byte[] info = wrapInfo == null ? new byte[0] : wrapInfo.getBytes(StandardCharsets.UTF_8);
        return hkdfSha256(tokenUtf8, salt, info, 32);
    }

    private static byte[] aesGcmDecrypt(byte[] key, byte[] nonce, byte[] ciphertextWithTag, byte[] aad) throws EpaException {
        if (key == null || key.length != 32) throw new EpaException("invalid data key");
        if (nonce == null || nonce.length != 12) throw new EpaException("invalid nonce");
        if (ciphertextWithTag == null || ciphertextWithTag.length < 16) throw new EpaException("corrupted ciphertext");
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            if (aad != null && aad.length > 0) cipher.updateAAD(aad);
            return cipher.doFinal(ciphertextWithTag);
        } catch (GeneralSecurityException e) {
            throw new EpaException("asset decryption failed", e);
        }
    }

    public static byte[] unwrapDataKey(byte[] sessionKey, String wrapNonceHex, String wrappedKeyBase64, String assetIdLower) throws EpaException {
        byte[] wrapNonce;
        try {
            wrapNonce = HexFormat.of().parseHex(wrapNonceHex == null ? "" : wrapNonceHex.trim());
        } catch (IllegalArgumentException e) {
            throw new EpaException("invalid wrapNonce");
        }
        if (wrapNonce.length != 12) throw new EpaException("invalid wrapNonce");
        byte[] wrapped;
        try {
            wrapped = Base64.getDecoder().decode(wrappedKeyBase64 == null ? "" : wrappedKeyBase64.trim());
        } catch (IllegalArgumentException e) {
            throw new EpaException("invalid wrappedKey");
        }
        if (wrapped.length < 17) throw new EpaException("corrupted wrappedKey");
        byte[] dataKey = aesGcmDecrypt(sessionKey, wrapNonce, wrapped, assetIdLower.getBytes(StandardCharsets.UTF_8));
        if (dataKey.length != 32) throw new EpaException("corrupted data key");
        return dataKey;
    }

    public static byte[] decryptContainer(byte[] dataKey, byte[] container) throws EpaException {
        if (container == null || container.length < 36) throw new EpaException("unknown asset container");
        if (container[0] != 'E' || container[1] != 'P' || container[2] != 'C' || container[3] != 'A' || container[4] != 1) {
            throw new EpaException("unknown asset container");
        }
        byte[] header = Arrays.copyOfRange(container, 0, 8);
        byte[] nonce = Arrays.copyOfRange(container, 8, 20);
        byte[] rest = Arrays.copyOfRange(container, 20, container.length);
        return aesGcmDecrypt(dataKey, nonce, rest, header);
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static boolean sha256Equals(byte[] data, String expectedHex) {
        if (expectedHex == null) return false;
        return sha256Hex(data).equalsIgnoreCase(expectedHex.trim());
    }

    public static byte[] decryptAsset(byte[] tokenUtf8, String assetId, Envelope envelope, byte[] container) throws EpaException {
        if (!validAssetId(assetId)) throw new EpaException("invalid asset id");
        if (!"AES-256-GCM".equals(envelope.alg())) throw new EpaException("unsupported key algorithm");
        if (!"HKDF-SHA256".equals(envelope.wrap())) throw new EpaException("unsupported key wrapping");
        String id = assetId.toLowerCase(Locale.ROOT);
        byte[] session = sessionKey(tokenUtf8, envelope.wrapSalt(), envelope.wrapInfo());
        byte[] dataKey = unwrapDataKey(session, envelope.wrapNonce(), envelope.wrappedKey(), id);
        byte[] plain = decryptContainer(dataKey, container);
        if (!sha256Equals(plain, envelope.sha256())) throw new EpaException("asset checksum mismatch");
        return plain;
    }
}
