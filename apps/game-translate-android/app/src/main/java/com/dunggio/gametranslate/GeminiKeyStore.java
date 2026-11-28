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

// Khóa được nạp từ asset cá nhân hoặc nhập tay, sau đó mã hóa trong Android Keystore.
final class GeminiKeyStore {
    private static final String ALIAS = "game_translate_gemini_user_key";
    private static final String PREF_CIPHER = "gemini_user_key_cipher";
    private static final String PREF_IV = "gemini_user_key_iv";
    private static final String PREF_PROJECTS = "gemini_encrypted_projects";
    private static final String PREF_SELECTED = "gemini_selected_project";
    private static final String PREF_EMBEDDED_IMPORTED = "gemini_embedded_key_imported";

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

    private static JSONObject maHoa(String khoaApi) throws GeneralSecurityException {
        String khoa = khoaApi == null ? "" : khoaApi.trim();
        if (khoa.length() < 20 || khoa.contains(" ") || khoa.contains("\n")) {
            throw new GeneralSecurityException("Khóa API không hợp lệ");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, layKhoaMaHoa(true));
        String maHoa = Base64.encodeToString(
                cipher.doFinal(khoa.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        String iv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
        try {
            return new JSONObject().put("cipher", maHoa).put("iv", iv);
        } catch (JSONException error) {
            throw new GeneralSecurityException("Không lưu được dữ liệu mã hóa", error);
        }
    }

    static void luu(Context context, String khoaApi) throws GeneralSecurityException {
        JSONObject encrypted = maHoa(khoaApi);
        context.getSharedPreferences(GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(PREF_CIPHER, encrypted.optString("cipher"))
                .putString(PREF_IV, encrypted.optString("iv"))
                .putString(PREF_SELECTED, "").apply();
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

    static int nhapDanhSach(Context context, String contents) throws GeneralSecurityException {
        Map<String, String> source = GeminiProjectFileParser.parse(contents);
        JSONArray encrypted = new JSONArray();
        for (Map.Entry<String, String> project : source.entrySet()) {
            JSONObject item = maHoa(project.getValue());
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
        prefs.edit().putString(PREF_PROJECTS, encrypted.toString())
                .putString(PREF_SELECTED, selected).apply();
        return source.size();
    }

    static int napDanhSachDongGoi(Context context, boolean napLai)
            throws IOException, GeneralSecurityException {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        // Người dùng đã xóa key hoặc nhập danh sách riêng: không tự ghi đè sau mỗi lần mở.
        if (!napLai && (prefs.getBoolean(PREF_EMBEDDED_IMPORTED, false)
                || !danhSachDuAn(context).isEmpty())) return 0;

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
            int count = nhapDanhSach(context,
                    new String(output.toByteArray(), StandardCharsets.UTF_8));
            prefs.edit().putBoolean(PREF_EMBEDDED_IMPORTED, true).apply();
            return count;
        } catch (FileNotFoundException absent) {
            // Build thử nghiệm không có asset vẫn cho nhập key thủ công.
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

    static void xoa(Context context) {
        context.getSharedPreferences(GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().remove(PREF_CIPHER).remove(PREF_IV)
                .remove(PREF_PROJECTS).remove(PREF_SELECTED)
                .putBoolean(PREF_EMBEDDED_IMPORTED, true).apply();
    }
}
