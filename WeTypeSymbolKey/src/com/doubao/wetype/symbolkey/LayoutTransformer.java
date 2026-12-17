package com.doubao.wetype.symbolkey;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

final class LayoutTransformer {
    private static final Pattern TARGET_LAYOUT =
            Pattern.compile("s(2|3|9|17|28).*(qwertykeyboard|t26keyboard).*\\.json$");

    // WeType 4.0.2: function code 4 is the “符号” panel switch.
    private static final int ACTION_SYMBOL_PANEL = 4;

    private LayoutTransformer() {
    }

    static boolean shouldTransform(String rawPath) {
        if (rawPath == null) {
            return false;
        }
        String path = rawPath.replace('\\', '/').toLowerCase(Locale.ROOT);
        if (!path.endsWith(".json")) {
            return false;
        }
        int slash = path.lastIndexOf('/');
        String base = slash >= 0 ? path.substring(slash + 1) : path;
        return TARGET_LAYOUT.matcher(base).matches();
    }

    static byte[] transform(String path, byte[] original) throws Exception {
        String text = new String(original, StandardCharsets.UTF_8);
        JSONObject root = new JSONObject(text);
        JSONArray rows = root.optJSONArray("keys");
        if (rows == null) {
            return original;
        }

        boolean changed = false;
        for (int r = 0; r < rows.length(); r++) {
            JSONArray row = rows.optJSONArray(r);
            if (row == null) {
                continue;
            }

            JSONObject emoji = null;
            for (int c = 0; c < row.length(); c++) {
                JSONObject key = row.optJSONObject(c);
                if (key != null && "emoji".equals(firstString(key, "id"))) {
                    emoji = key;
                    break;
                }
            }

            if (emoji == null) {
                continue;
            }

            JSONArray oldAction = emoji.optJSONArray("touchFunctionCode");
            int variants = oldAction != null && oldAction.length() > 0
                    ? oldAction.length() : 3;

            emoji.put("touchFunctionCode", repeatedInt(ACTION_SYMBOL_PANEL, variants));
            emoji.put("drawerType", repeatedString("normalType", variants));
            emoji.put("mainText", repeatedString("符", variants));
            emoji.put("mainTextSize", repeatedInt(44, variants));
            emoji.put("isVisible", repeatedBoolean(true, variants));
            emoji.remove("imgSrc");
            emoji.remove("imgSrcPressed");
            changed = true;
        }

        return changed ? root.toString().getBytes(StandardCharsets.UTF_8) : original;
    }

    static byte[] readAll(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        input.close();
        return output.toByteArray();
    }

    private static String firstString(JSONObject object, String field) {
        JSONArray array = object.optJSONArray(field);
        if (array != null && array.length() > 0) {
            return array.optString(0);
        }
        return object.optString(field, "");
    }

    private static JSONArray repeatedString(String value, int count) {
        JSONArray array = new JSONArray();
        for (int i = 0; i < count; i++) {
            array.put(value);
        }
        return array;
    }

    private static JSONArray repeatedInt(int value, int count) {
        JSONArray array = new JSONArray();
        for (int i = 0; i < count; i++) {
            array.put(value);
        }
        return array;
    }

    private static JSONArray repeatedBoolean(boolean value, int count) {
        JSONArray array = new JSONArray();
        for (int i = 0; i < count; i++) {
            array.put(value);
        }
        return array;
    }
}
