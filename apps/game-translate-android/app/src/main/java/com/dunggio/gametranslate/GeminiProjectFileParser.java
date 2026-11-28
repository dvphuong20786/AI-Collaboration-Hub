package com.dunggio.gametranslate;

import java.util.LinkedHashMap;
import java.util.Map;

// Định dạng UTF-8: project=key. Không bao giờ ghi kết quả parse ra log.
final class GeminiProjectFileParser {
    static final int MAX_PROJECTS = 30;
    private GeminiProjectFileParser() {}

    static Map<String, String> parse(String text) {
        if (text == null || text.length() > 65536) {
            throw new IllegalArgumentException("File gemini-key vượt quá 64 KB");
        }
        Map<String, String> projects = new LinkedHashMap<>();
        String[] lines = text.replace("\uFEFF", "").split("\\r?\\n", -1);
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index].trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int eq = line.indexOf('=');
            if (eq < 1 || eq == line.length() - 1) {
                throw new IllegalArgumentException("Dòng " + (index + 1) +
                        " phải có dạng project=key");
            }
            String name = line.substring(0, eq).trim();
            String key = line.substring(eq + 1).trim();
            if (!name.matches("[A-Za-z0-9_-]{1,64}")) {
                throw new IllegalArgumentException("Tên project không hợp lệ ở dòng " +
                        (index + 1));
            }
            if (key.length() < 20 || key.length() > 256 ||
                    !key.matches("[^\\s=]+")) {
                throw new IllegalArgumentException("Khóa Gemini không hợp lệ ở dòng " +
                        (index + 1));
            }
            if (projects.containsKey(name)) {
                throw new IllegalArgumentException("Project bị trùng: " + name);
            }
            projects.put(name, key);
            if (projects.size() > MAX_PROJECTS) {
                throw new IllegalArgumentException("Tối đa 30 project trong một file");
            }
        }
        if (projects.isEmpty()) throw new IllegalArgumentException("File gemini-key rỗng");
        return projects;
    }

    // Dấu vân tay ổn định theo thứ tự project=key; chỉ dùng để nhận ra
    // danh sách APK cũ, không dùng như mã hóa hay chữ ký bảo mật.
    static String fingerprint(Map<String, String> projects) {
        long hash = 0xcbf29ce484222325L;
        for (Map.Entry<String, String> project : projects.entrySet()) {
            String line = project.getKey() + "=" + project.getValue() + "\n";
            for (int i = 0; i < line.length(); i++) {
                hash ^= line.charAt(i);
                hash *= 0x100000001b3L;
            }
        }
        return Long.toHexString(hash);
    }
}
