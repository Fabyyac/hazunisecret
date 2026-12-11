package com.hazuni.secret.nativeapp;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

final class PinStorage {
    enum Verification {
        SUCCESS,
        WRONG,
        LOCKED
    }

    private static final String KEY_ALIAS = "hazuni.pin.verifier";
    private static final String PREFS = "hazuni_private_settings";
    private static final int PIN_LENGTH = 6;
    private static final int ITERATIONS = 150_000;
    private static final int MAX_ATTEMPTS = 5;
    private static final long BASE_LOCKOUT_MS = TimeUnit.SECONDS.toMillis(30);
    private static final long MAX_LOCKOUT_MS = TimeUnit.MINUTES.toMillis(30);

    private final android.content.SharedPreferences preferences;
    private final SecureRandom random = new SecureRandom();

    PinStorage(android.content.Context context) {
        preferences = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE);
    }

    boolean hasPin() {
        return preferences.contains("pin_verifier");
    }

    void setPin(char[] pin) throws GeneralSecurityException {
        if (pin.length != PIN_LENGTH) {
            Arrays.fill(pin, '\0');
            throw new IllegalArgumentException("O PIN precisa ter seis dígitos.");
        }

        byte[] salt = new byte[32];
        byte[] verifier = null;
        try {
            random.nextBytes(salt);
            verifier = deriveVerifier(pin, salt);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] encryptedVerifier = cipher.doFinal(verifier);

            preferences.edit()
                    .putString("pin_salt", encode(salt))
                    .putString("pin_iv", encode(cipher.getIV()))
                    .putString("pin_verifier", encode(encryptedVerifier))
                    .putInt("failed_attempts", 0)
                    .putLong("locked_until", 0L)
                    .apply();
        } finally {
            Arrays.fill(pin, '\0');
            Arrays.fill(salt, (byte) 0);
            if (verifier != null) {
                Arrays.fill(verifier, (byte) 0);
            }
        }
    }

    Verification verify(char[] pin) throws GeneralSecurityException {
        if (getLockRemainingMillis() > 0) {
            Arrays.fill(pin, '\0');
            return Verification.LOCKED;
        }

        byte[] salt = null;
        byte[] storedVerifier = null;
        byte[] candidateVerifier = null;
        try {
            salt = decodeRequired("pin_salt");
            byte[] iv = decodeRequired("pin_iv");
            byte[] encryptedVerifier = decodeRequired("pin_verifier");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
            storedVerifier = cipher.doFinal(encryptedVerifier);
            candidateVerifier = deriveVerifier(pin, salt);

            boolean matches = MessageDigest.isEqual(storedVerifier, candidateVerifier);
            if (matches) {
                preferences.edit().putInt("failed_attempts", 0).putLong("locked_until", 0L).apply();
                return Verification.SUCCESS;
            }

            recordFailure();
            return getLockRemainingMillis() > 0 ? Verification.LOCKED : Verification.WRONG;
        } finally {
            Arrays.fill(pin, '\0');
            if (salt != null) {
                Arrays.fill(salt, (byte) 0);
            }
            if (storedVerifier != null) {
                Arrays.fill(storedVerifier, (byte) 0);
            }
            if (candidateVerifier != null) {
                Arrays.fill(candidateVerifier, (byte) 0);
            }
        }
    }

    long getLockRemainingMillis() {
        return Math.max(0L, preferences.getLong("locked_until", 0L) - System.currentTimeMillis());
    }

    private void recordFailure() {
        int failures = preferences.getInt("failed_attempts", 0) + 1;
        android.content.SharedPreferences.Editor editor =
                preferences.edit().putInt("failed_attempts", failures);

        if (failures % MAX_ATTEMPTS == 0) {
            int level = Math.min((failures / MAX_ATTEMPTS) - 1, 6);
            long delay = Math.min(MAX_LOCKOUT_MS, BASE_LOCKOUT_MS << level);
            editor.putLong("locked_until", System.currentTimeMillis() + delay);
        }
        editor.apply();
    }

    private SecretKey getOrCreateKey() throws GeneralSecurityException {
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            java.security.Key existingKey = keyStore.getKey(KEY_ALIAS, null);
            if (existingKey instanceof SecretKey) {
                return (SecretKey) existingKey;
            }

            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            return generator.generateKey();
        } catch (java.io.IOException | java.security.UnrecoverableKeyException
                 | java.security.cert.CertificateException e) {
            throw new GeneralSecurityException("Não foi possível acessar o Android Keystore.", e);
        }
    }

    private byte[] deriveVerifier(char[] pin, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(pin, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private byte[] decodeRequired(String key) throws GeneralSecurityException {
        String value = preferences.getString(key, null);
        if (value == null) {
            throw new GeneralSecurityException("Dados do PIN ausentes.");
        }
        return Base64.decode(value, Base64.NO_WRAP);
    }

    private String encode(byte[] bytes) {
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }
}
