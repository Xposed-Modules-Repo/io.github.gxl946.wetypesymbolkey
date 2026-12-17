package com.doubao.wetype.symbolkey;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public final class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "WeTypeSymbolKey";
    private static final String TARGET_PACKAGE = "com.tencent.wetype";
    private static final Pattern TARGET_LAYOUT =
            Pattern.compile("s(2|3|9|17|28).*(qwertykeyboard|t26keyboard).*\\.json$");

    // WeType 4.0.2: function code 4 is the “符号” panel switch.
    private static final int ACTION_SYMBOL_PANEL = 4;

    private final Map<String, byte[]> cache = new ConcurrentHashMap<>();

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        if (!TARGET_PACKAGE.equals(lpparam.packageName)) {
            return;
        }

        XC_MethodHook openCallback = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object result = param.getResult();
                    if (!(result instanceof InputStream) || param.args.length == 0
                            || !(param.args[0] instanceof String)) {
                        return;
                    }

                    String path = (String) param.args[0];
                    if (!shouldTransform(path)) {
                        return;
                    }

                    byte[] original = readAll((InputStream) result);
                    byte[] modified = cache.get(path);
                    if (modified == null) {
                        modified = transform(path, original);
                        cache.put(path, modified);
                    }
                    param.setResult(new ByteArrayInputStream(modified));
                } catch (Throwable t) {
                    XposedBridge.log(TAG + ": hook asset failed: " + t);
                }
            }
        };

        XposedHelpers.findAndHookMethod(
                AssetManager.class, "open", String.class, openCallback);
        XposedHelpers.findAndHookMethod(
                AssetManager.class, "open", String.class, int.class, openCallback);

        XposedBridge.log(TAG + ": loaded for " + TARGET_PACKAGE);
    }

    private static boolean shouldTransform(String rawPath) {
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

    private static byte[] transform(String path, byte[] original) throws Exception {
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
                if (key == null) {
                    continue;
                }
                if ("emoji".equals(firstString(key, "id"))) {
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

            XposedBridge.log(TAG + ": replaced emoji action in " + path
                    + " with symbol panel code " + ACTION_SYMBOL_PANEL);
        }

        return changed ? root.toString().getBytes(StandardCharsets.UTF_8) : original;
    }

    private static String firstString(JSONObject object, String field) {
        JSONArray array = object.optJSONArray(field);
        if (array != null && array.length() > 0) {
            return array.optString(0);
        }
        return object.optString(field, "");
    }

    private static JSONArray firstArray(JSONObject object, String field) {
        return object.optJSONArray(field);
    }

    private static JSONArray copyArray(JSONArray source) {
        JSONArray target = new JSONArray();
        for (int i = 0; i < source.length(); i++) {
            target.put(source.opt(i));
        }
        return target;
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

    private static byte[] readAll(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        input.close();
        return output.toByteArray();
    }
}
