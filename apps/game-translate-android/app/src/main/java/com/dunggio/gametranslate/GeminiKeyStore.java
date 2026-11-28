package com.dunggio.gametranslate;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

// Khóa do chính người dùng nhập; không có khóa Gemini nào trong APK hoặc GitHub.
final class GeminiKeyStore {
    private static final String ALIAS = "game_translate_gemini_user_key";
    private static final String PREF_CIPHER = "gemini_user_key_cipher";
    private static final String PREF_IV = "gemini_user_key_iv";

    private GeminiKeyStore() {}

    private static SecretKey layKhoaMaHoa(boolean choPhepTao)
            throws GeneralSecurityException {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        try {
            store.load(null);
        } catch (java.io.IOException error) {
            throw new GeneralSecurityException("Không đọc được Android Keystore", error);
        }
        if (store.containsAlias(ALIAS)) {
            return (SecretKey) store.getKey(ALIAS, null);
        }
        if (!choPhepTao) return null;
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return generator.generateKey();
    }

    static void luu(Context context, String khoaApi) throws GeneralSecurityException {
        String khoa = khoaApi == null ? "" : khoaApi.trim();
        if (khoa.length() < 20 || khoa.contains(" ") || khoa.contains("\n")) {
            throw new GeneralSecurityException("Khóa API không hợp lệ");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, layKhoaMaHoa(true));
        String maHoa = Base64.encodeToString(
                cipher.doFinal(khoa.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        String iv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
        context.getSharedPreferences(GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(PREF_CIPHER, maHoa).putString(PREF_IV, iv).apply();
    }

    static String doc(Context context) throws GeneralSecurityException {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        String maHoa = prefs.getString(PREF_CIPHER, null);
        String iv = prefs.getString(PREF_IV, null);
        if (maHoa == null || iv == null) return null;
        SecretKey key = layKhoaMaHoa(false);
        if (key == null) throw new GeneralSecurityException("Khóa đã mất, vui lòng nhập lại");
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key,
                    new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(maHoa, Base64.NO_WRAP)),
                    StandardCharsets.UTF_8);
        } catch (IllegalArgumentException error) {
            throw new GeneralSecurityException("Dữ liệu khóa không hợp lệ", error);
        }
    }

    static void xoa(Context context) {
        context.getSharedPreferences(GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().remove(PREF_CIPHER).remove(PREF_IV).apply();
    }
}
