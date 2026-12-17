package de.robv.android.xposed;

public abstract class XC_MethodHook {
    public static class Unhook {
    }

    public static class MethodHookParam {
        public Object[] args;
        private Object result;

        public Object getResult() {
            return result;
        }

        public void setResult(Object result) {
            this.result = result;
        }
    }

    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
    }
}
