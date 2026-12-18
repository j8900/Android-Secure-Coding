package com.android.insecurebankv2;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import java.security.InvalidKeyException;
import java.security.GeneralSecurityException;
import java.io.IOException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class CryptoClass {

    private static final String KEY_ALIAS = "BankEncryptionKey";

    private SecretKey getKey(boolean create) throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            if (!create) {
                throw new InvalidKeyException("Key not found");
            }

            KeyGenerator keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
            );

            keyGenerator.init(
                new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT
                    | KeyProperties.PURPOSE_DECRYPT
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setKeySize(256)
                .build()
            );

            keyGenerator.generateKey();
        }

        return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
    }

    // 암호화
    public String aesEncryptedString(String plainText)
            throws InvalidKeyException {

        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getKey(true));

            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(
                    plainText.getBytes("UTF-8")
            );

            return Base64.encodeToString(iv, Base64.NO_WRAP)
                    + ":"
                    + Base64.encodeToString(encrypted, Base64.NO_WRAP);

        } catch (GeneralSecurityException | IOException e) {
            throw new InvalidKeyException("Encryption failed", e);
        }
    }

    // 복호화
    public String aesDeccryptedString(String encryptedText)
            throws InvalidKeyException {

        try {
            if (encryptedText == null) {
                throw new InvalidKeyException("Missing encrypted data");
            }

            String[] parts = encryptedText.split(":", -1);

            if (parts.length != 2) {
                throw new InvalidKeyException("Invalid encrypted data");
            }

            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] encrypted = Base64.decode(parts[1], Base64.NO_WRAP);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

            cipher.init(
                    Cipher.DECRYPT_MODE,
                    getKey(false),
                    new GCMParameterSpec(128, iv)
            );

            return new String(cipher.doFinal(encrypted), "UTF-8");

        } catch (GeneralSecurityException | IOException
                 | IllegalArgumentException e) {
            throw new InvalidKeyException("Decryption failed", e);
        }
    }
}