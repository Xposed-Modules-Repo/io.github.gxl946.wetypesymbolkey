package com.doubao.wetype.symbolkey;

import android.content.res.AssetManager;
import android.util.Log;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;

public final class Hook extends XposedModule {
    private static final String TAG = "WeTypeSymbolKey";
    private static final String TARGET_PACKAGE = "com.tencent.wetype";

    private final Map<String, byte[]> cache = new ConcurrentHashMap<>();

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!TARGET_PACKAGE.equals(param.getPackageName())) {
            return;
        }

        try {
            Class<?> assetManager = Class.forName(
                    AssetManager.class.getName(), false, param.getClassLoader());
            hookOpen(assetManager, String.class);
            hookOpen(assetManager, String.class, int.class);
            log(Log.INFO, TAG, "loaded for " + TARGET_PACKAGE + " (libxposed 102)");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "init failed", t);
        }
    }

    private void hookOpen(Class<?> assetManager, Class<?>... parameterTypes) throws Exception {
        Method method = assetManager.getDeclaredMethod("open", parameterTypes);
        method.setAccessible(true);

        hook(method).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object result = chain.proceed();
            List<Object> args = chain.getArgs();

            if (!(result instanceof InputStream) || args.isEmpty()
                    || !(args.get(0) instanceof String)) {
                return result;
            }

            String path = (String) args.get(0);
            if (!LayoutTransformer.shouldTransform(path)) {
                return result;
            }

            byte[] original = LayoutTransformer.readAll((InputStream) result);
            byte[] modified = cache.get(path);
            if (modified == null) {
                modified = LayoutTransformer.transform(path, original);
                cache.put(path, modified);
            }
            return new ByteArrayInputStream(modified);
        });
    }
}
