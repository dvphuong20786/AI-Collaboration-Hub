package com.dunggio.gametranslate;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Chỉ chạy từ network worker. Không gửi ảnh màn hình, chỉ gửi chữ OCR tiếng Anh.
final class GeminiTranslationClient {
    private static final String ENDPOINT_PREFIX = "https://generativelanguage.googleapis.com/" +
            "v1beta/models/";
    private static final int MAX_RESPONSE_BYTES = 128 * 1024;

    private GeminiTranslationClient() {}

    static final class Result {
        final Map<String, String> lines;
        final int totalTokens;

        Result(Map<String, String> lines, int totalTokens) {
            this.lines = lines;
            this.totalTokens = totalTokens;
        }
    }

    static Result dichCacDoan(List<String> cacDoanTiengAnh, String khoaApi, String modelMode)
            throws IOException {
        if (cacDoanTiengAnh.isEmpty()) return new Result(new HashMap<>(), 0);
        HttpURLConnection connection = null;
        try {
            JSONArray inputs = new JSONArray();
            for (int i = 0; i < cacDoanTiengAnh.size(); i++) {
                inputs.put(new JSONObject().put("id", i).put("en", cacDoanTiengAnh.get(i)));
            }
            String prompt = "Dịch các đoạn OCR tiếng Anh của giao diện/game sang tiếng Việt tự nhiên. " +
                    "Giữ đúng chỉ số id, số liệu, tên riêng và thuật ngữ thẻ bài. " +
                    "Không giải thích, không tự thêm thông tin, không thay đổi số lượng mục. " +
                    "Chỉ trả JSON object dạng {\"items\":[{\"id\":0,\"vi\":\"bản dịch\"}]}. " +
                    "Các đoạn cùng màn hình, hãy dựa vào ngữ cảnh chung:\n" + inputs;
            JSONObject request = new JSONObject()
                    .put("contents", new JSONArray().put(new JSONObject()
                            .put("role", "user")
                            .put("parts", new JSONArray().put(new JSONObject()
                                    .put("text", prompt)))))
                    .put("generationConfig", new JSONObject()
                            .put("temperature", 0.1)
                            .put("responseMimeType", "application/json")
                            .put("maxOutputTokens", 4096));
            byte[] requestBytes = request.toString().getBytes(StandardCharsets.UTF_8);

            // Model ID lấy từ whitelist, không lấy URL tùy ý từ file người dùng.
            connection = (HttpURLConnection) new URL(ENDPOINT_PREFIX +
                    GeminiModelPolicy.modelId(modelMode) + ":generateContent").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(false);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("x-goog-api-key", khoaApi);
            connection.setFixedLengthStreamingMode(requestBytes.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(requestBytes);
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                // Không đưa response lỗi lên log: có thể chứa dữ liệu game/API.
                throw new IOException("Gemini HTTP " + status);
            }
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] chunk = new byte[4096];
                int read;
                while ((read = input.read(chunk)) != -1) {
                    if (response.size() + read > MAX_RESPONSE_BYTES) {
                        throw new IOException("Phản hồi Gemini quá lớn");
                    }
                    response.write(chunk, 0, read);
                }
            }
            JSONObject payload = new JSONObject(
                    new String(response.toByteArray(), StandardCharsets.UTF_8));
            String jsonText = payload.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                    .getJSONObject(0).getString("text");
            JSONArray translated = new JSONObject(jsonText).getJSONArray("items");
            Map<String, String> results = new HashMap<>();
            for (int i = 0; i < translated.length(); i++) {
                JSONObject item = translated.getJSONObject(i);
                int id = item.getInt("id");
                if (id < 0 || id >= cacDoanTiengAnh.size()) continue;
                String source = cacDoanTiengAnh.get(id);
                String value = item.optString("vi", "").trim();
                if (OcrQualityPolicy.chapNhanBanDich(source, value) &&
                        !source.equalsIgnoreCase(value)) {
                    results.put(source, value);
                }
            }
            if (results.isEmpty()) throw new IOException("Gemini không trả bản dịch hợp lệ");
            JSONObject usage = payload.optJSONObject("usageMetadata");
            int total = usage == null ? 0 : Math.max(0, usage.optInt("totalTokenCount", 0));
            return new Result(results, total);
        } catch (JSONException error) {
            throw new IOException("Gemini trả định dạng JSON không hợp lệ", error);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
