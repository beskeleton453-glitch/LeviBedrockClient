package com.leviclient.bedrock.script;

import com.leviclient.bedrock.model.ScriptItem;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ScriptRuntimeEngine {
    public interface MineCallback {
        void onMineBlock(int x, int y, int z);
    }

    public static volatile double playerX = 0;
    public static volatile double playerY = 64;
    public static volatile double playerZ = 0;
    public static volatile float playerYaw = 0;
    public static volatile float playerPitch = 0;
    public static volatile MineCallback mineCallback = null;

    private final List<Function> tickCallbacks = new CopyOnWriteArrayList<Function>();
    private Context rhinoContext;
    private Scriptable rootScope;
    private Thread tickThread;
    private volatile boolean running = false;

    private String readFileUtf8(String path) {
        if (path == null || path.trim().isEmpty()) return "";
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(path);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = fis.read(buf)) != -1) {
                baos.write(buf, 0, len);
            }
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Exception ignored) {}
            }
        }
    }

    public void startWithScripts(List<ScriptItem> scripts) {
        stop();
        if (scripts == null || scripts.isEmpty()) return;

        final List<ScriptItem> active = new ArrayList<ScriptItem>();
        for (ScriptItem s : scripts) {
            if (s.isEnabled()) active.add(s);
        }
        if (active.isEmpty()) return;

        running = true;
        tickThread = new Thread(new Runnable() {
            @Override
            public void run() {
                rhinoContext = Context.enter();
                try {
                    rhinoContext.setOptimizationLevel(-1);
                    rootScope = rhinoContext.initStandardObjects();
                    installBridge(rhinoContext, rootScope);

                    for (ScriptItem item : active) {
                        try {
                            String code = readFileUtf8(item.getFilePath());
                            if (!code.isEmpty()) {
                                rhinoContext.evaluateString(rootScope, code, item.getName(), 1, null);
                            }
                        } catch (Exception ignored) {
                        }
                    }

                    while (running && !Thread.currentThread().isInterrupted()) {
                        for (Function fn : tickCallbacks) {
                            try {
                                fn.call(rhinoContext, rootScope, rootScope, new Object[0]);
                            } catch (Exception ignored) {
                            }
                        }
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException ie) {
                            break;
                        }
                    }
                } finally {
                    Context.exit();
                }
            }
        }, "LeviRhinoScriptThread");
        tickThread.start();
    }

    private void installBridge(final Context cx, final Scriptable scope) {
        NativeObject primeObj = new NativeObject();
        ScriptableObject.putProperty(primeObj, "getPlayer", new BaseFunction() {
            @Override
            public Object call(Context c, Scriptable s, Scriptable thisObj, Object[] args) {
                NativeObject p = new NativeObject();
                ScriptableObject.putProperty(p, "x", playerX);
                ScriptableObject.putProperty(p, "y", playerY);
                ScriptableObject.putProperty(p, "z", playerZ);
                ScriptableObject.putProperty(p, "yaw", playerYaw);
                ScriptableObject.putProperty(p, "pitch", playerPitch);
                return p;
            }
        });
        ScriptableObject.putProperty(scope, "Prime", primeObj);

        ScriptableObject.putProperty(scope, "defineModule", new BaseFunction() {
            @Override
            public Object call(Context c, Scriptable s, Scriptable thisObj, Object[] args) {
                if (args.length < 3 || !(args[2] instanceof Function)) return null;
                Scriptable rawOpts = (args[1] instanceof Scriptable) ? (Scriptable) args[1] : new NativeObject();
                Function moduleInit = (Function) args[2];

                NativeObject ctxObj = new NativeObject();
                NativeObject optValues = new NativeObject();
                for (Object id : rawOpts.getIds()) {
                    Object entryObj = rawOpts.get(id.toString(), rawOpts);
                    if (entryObj instanceof Scriptable) {
                        Object defVal = ((Scriptable) entryObj).get("def", (Scriptable) entryObj);
                        NativeObject holder = new NativeObject();
                        ScriptableObject.putProperty(holder, "value", defVal);
                        ScriptableObject.putProperty(optValues, id.toString(), holder);
                    }
                }
                ScriptableObject.putProperty(ctxObj, "options", optValues);

                ScriptableObject.putProperty(ctxObj, "onTick", new BaseFunction() {
                    @Override
                    public Object call(Context cc, Scriptable ss, Scriptable tt, Object[] a) {
                        if (a.length > 0 && a[0] instanceof Function) {
                            tickCallbacks.add((Function) a[0]);
                        }
                        return null;
                    }
                });

                NativeObject worldObj = new NativeObject();
                ScriptableObject.putProperty(worldObj, "block", new BaseFunction() {
                    @Override
                    public Object call(Context cc, Scriptable ss, Scriptable tt, Object[] a) {
                        NativeObject blk = new NativeObject();
                        ScriptableObject.putProperty(blk, "known", Boolean.TRUE);
                        ScriptableObject.putProperty(blk, "solid", Boolean.TRUE);
                        return blk;
                    }
                });
                ScriptableObject.putProperty(worldObj, "mine", new BaseFunction() {
                    @Override
                    public Object call(Context cc, Scriptable ss, Scriptable tt, Object[] a) {
                        if (a.length >= 3 && mineCallback != null) {
                            int x = (int) Context.toNumber(a[0]);
                            int y = (int) Context.toNumber(a[1]);
                            int z = (int) Context.toNumber(a[2]);
                            mineCallback.onMineBlock(x, y, z);
                        }
                        return null;
                    }
                });
                ScriptableObject.putProperty(ctxObj, "world", worldObj);

                moduleInit.call(c, s, s, new Object[]{ctxObj});
                return null;
            }
        });
    }

    public void stop() {
        running = false;
        tickCallbacks.clear();
        if (tickThread != null) {
            tickThread.interrupt();
            tickThread = null;
        }
    }
}
