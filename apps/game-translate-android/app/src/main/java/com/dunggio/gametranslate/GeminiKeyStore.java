package com.dunggio.gametranslate;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

// Khóa từ asset APK cá nhân được mã hóa bằng Android Keystore; dữ liệu
// PREF_CIPHER/PREF_IV vẫn đọc được để tương thích với bản lưu khóa cũ.
final class GeminiKeyStore {
    private static final String ALIAS = "game_translate_gemini_user_key";
    private static final String PREF_CIPHER = "gemini_user_key_cipher";
    private static final String PREF_IV = "gemini_user_key_iv";
    private static final String PREF_PROJECTS = "gemini_encrypted_projects";
    static final String PREF_SELECTED = "gemini_selected_project";
    private static final String PREF_EMBEDDED_FINGERPRINT = "gemini_embedded_key_fingerprint";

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

    private static JSONObject maHoa(String khoaApi, SecretKey key)
            throws GeneralSecurityException {
        String khoa = khoaApi == null ? "" : khoaApi.trim();
        if (khoa.length() < 20 || khoa.contains(" ") || khoa.contains("\n")) {
            throw new GeneralSecurityException("Khóa API không hợp lệ");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        String maHoa = Base64.encodeToString(
                cipher.doFinal(khoa.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        String iv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
        try {
            return new JSONObject().put("cipher", maHoa).put("iv", iv);
        } catch (JSONException error) {
            throw new GeneralSecurityException("Không lưu được dữ liệu mã hóa", error);
        }
    }

    private static String giaiMa(String maHoa, String iv) throws GeneralSecurityException {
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

    private static JSONArray docDanhSach(SharedPreferences prefs) {
        try {
            return new JSONArray(prefs.getString(PREF_PROJECTS, "[]"));
        } catch (JSONException error) {
            return new JSONArray();
        }
    }

    static List<String> danhSachDuAn(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray list = docDanhSach(prefs);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            if (item != null) names.add(item.optString("project"));
        }
        return names;
    }

    static String tenDuAnDaChon(Context context) {
        return context.getSharedPreferences(GameTranslateService.PREFS_NAME,
                Context.MODE_PRIVATE).getString(PREF_SELECTED, "");
    }

    static void chonDuAn(Context context, String name) {
        if (!danhSachDuAn(context).contains(name)) {
            throw new IllegalArgumentException("Project không có trong danh sách");
        }
        context.getSharedPreferences(GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(PREF_SELECTED, name).apply();
    }

    private static int ghiDanhSach(Context context, Map<String, String> source,
            String bundledFingerprint) throws GeneralSecurityException {
        JSONArray encrypted = new JSONArray();
        SecretKey encryptionKey = layKhoaMaHoa(true);
        for (Map.Entry<String, String> project : source.entrySet()) {
            JSONObject item = maHoa(project.getValue(), encryptionKey);
            try {
                item.put("project", project.getKey());
            } catch (JSONException error) {
                throw new GeneralSecurityException("Không lưu được project", error);
            }
            encrypted.put(item);
        }
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        String selected = prefs.getString(PREF_SELECTED, "");
        if (!source.containsKey(selected)) selected = source.keySet().iterator().next();
        prefs.edit()
                .putString(PREF_PROJECTS, encrypted.toString())
                .putString(PREF_SELECTED, selected)
                .putString(PREF_EMBEDDED_FINGERPRINT, bundledFingerprint).apply();
        return source.size();
    }

    static int napDanhSachDongGoi(Context context, boolean napLai)
            throws IOException, GeneralSecurityException {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        try (InputStream input = context.getAssets().open("gemini-key")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (output.size() + read > 65536) {
                    throw new IOException("Danh sách key trong APK vượt quá 64 KB");
                }
                output.write(buffer, 0, read);
            }
            Map<String, String> bundled = GeminiProjectFileParser.parse(
                    new String(output.toByteArray(), StandardCharsets.UTF_8));
            String fingerprint = GeminiProjectFileParser.fingerprint(bundled);
            // Từ bản này danh sách APK là nguồn duy nhất trong giao diện.
            // Đổi key.txt ở lần build kế tiếp sẽ tự đồng bộ project trên máy.
            if (!napLai && !danhSachDuAn(context).isEmpty() && fingerprint.equals(
                    prefs.getString(PREF_EMBEDDED_FINGERPRINT, ""))) return 0;
            return ghiDanhSach(context, bundled, fingerprint);
        } catch (FileNotFoundException absent) {
            // Nếu APK thiếu asset, app vẫn chạy Offline và báo không có project.
            return 0;
        }
    }

    static String docDuAn(Context context, String project) throws GeneralSecurityException {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray list = docDanhSach(prefs);
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            if (item != null && project.equals(item.optString("project"))) {
                return giaiMa(item.optString("cipher", null),
                        item.optString("iv", null));
            }
        }
        return null;
    }

    static String doc(Context context) throws GeneralSecurityException {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        String selected = prefs.getString(PREF_SELECTED, "");
        if (!selected.isEmpty()) {
            return docDuAn(context, selected);
        }
        return giaiMa(prefs.getString(PREF_CIPHER, null),
                prefs.getString(PREF_IV, null));
    }

}
