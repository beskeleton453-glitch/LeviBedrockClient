package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import com.leviclient.bedrock.model.ScriptItem;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ScriptManager {
    private static final String PREFS = "levi_scripts_prefs_v3";
    private static final String KEY_SCRIPTS = "scripts_json";
    private final Context context;
    private final SharedPreferences prefs;
    private final File scriptDir;

    public ScriptManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.scriptDir = new File(this.context.getFilesDir(), "client_scripts");
        if (!scriptDir.exists()) scriptDir.mkdirs();
        if (!prefs.contains(KEY_SCRIPTS)) {
            seedSampleScript();
        }
    }

    private void seedSampleScript() {
        String sample = "defineModule(\n"
                + "  { name: \"Custom Nuker\", category: \"misc\" },\n"
                + "  {\n"
                + "    mode: {\n"
                + "      type: \"enum\",\n"
                + "      name: \"Mode\",\n"
                + "      values: [\"Around\", \"In Front\", \"Underneath\"],\n"
                + "      def: \"Around\"\n"
                + "    },\n"
                + "    radius: {\n"
                + "      type: \"number\",\n"
                + "      name: \"Radius\",\n"
                + "      def: 2,\n"
                + "      min: 1,\n"
                + "      max: 5\n"
                + "    }\n"
                + "  },\n"
                + "  function (ctx) {\n"
                + "    ctx.onTick(function () {\n"
                + "      var player = Prime.getPlayer();\n"
                + "      if (!player) return;\n"
                + "      var radius = Math.floor(ctx.options.radius.value);\n"
                + "      var mode = ctx.options.mode.value;\n"
                + "    });\n"
                + "  }\n"
                + ");\n";
        try {
            createScriptFromText("Custom Nuker", sample);
        } catch (Exception ignored) {
        }
    }

    public List<ScriptItem> getScripts() {
        List<ScriptItem> list = new ArrayList<ScriptItem>();
        String raw = prefs.getString(KEY_SCRIPTS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) list.add(ScriptItem.fromJson(obj));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void saveScripts(List<ScriptItem> items) {
        JSONArray arr = new JSONArray();
        for (ScriptItem item : items) {
            try { arr.put(item.toJson()); } catch (Exception ignored) {}
        }
        prefs.edit().putString(KEY_SCRIPTS, arr.toString()).apply();
    }

    public ScriptItem createScriptFromText(String fallbackName, String code) throws Exception {
        File dest = new File(scriptDir, "script_" + System.currentTimeMillis() + ".js");
        writeTextFile(dest, code);
        ScriptItem item = buildItemFromCode("scr_" + System.currentTimeMillis(), fallbackName, dest.getAbsolutePath(), code, true);
        List<ScriptItem> all = getScripts();
        all.add(item);
        saveScripts(all);
        return item;
    }

    public ScriptItem importScriptFromUri(Uri uri) throws Exception {
        String displayName = queryFileName(uri);
        if (displayName == null || displayName.trim().isEmpty()) {
            displayName = "script_" + System.currentTimeMillis() + ".js";
        }
        StringBuilder sb = new StringBuilder();
        InputStream in = null;
        try {
            in = context.getContentResolver().openInputStream(uri);
            if (in == null) throw new IllegalStateException("Không thể đọc file script");
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) > 0) {
                sb.append(new String(buf, 0, len, StandardCharsets.UTF_8));
            }
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
        String code = sb.toString();
        File dest = new File(scriptDir, System.currentTimeMillis() + "_" + displayName);
        writeTextFile(dest, code);

        ScriptItem item = buildItemFromCode("scr_" + System.currentTimeMillis(), displayName.replace(".js", ""), dest.getAbsolutePath(), code, true);
        List<ScriptItem> all = getScripts();
        all.add(item);
        saveScripts(all);
        return item;
    }

    public void updateScriptCode(String id, String newCode) throws Exception {
        List<ScriptItem> all = getScripts();
        for (int i = 0; i < all.size(); i++) {
            ScriptItem old = all.get(i);
            if (old.getId().equals(id)) {
                writeTextFile(new File(old.getFilePath()), newCode);
                all.set(i, buildItemFromCode(old.getId(), old.getName(), old.getFilePath(), newCode, old.isEnabled()));
                break;
            }
        }
        saveScripts(all);
    }

    public ScriptItem duplicateScript(String id) throws Exception {
        for (ScriptItem item : getScripts()) {
            if (item.getId().equals(id)) {
                return createScriptFromText(item.getName() + " Copy", readScriptCode(item.getFilePath()));
            }
        }
        return null;
    }

    public String readScriptCode(String filePath) {
        StringBuilder sb = new StringBuilder();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(new File(filePath)));
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception ignored) {
        } finally {
            if (br != null) try { br.close(); } catch (Exception ignored) {}
        }
        return sb.toString();
    }

    public void toggleScript(String id, boolean enabled) {
        List<ScriptItem> all = getScripts();
        for (ScriptItem item : all) {
            if (item.getId().equals(id)) {
                item.setEnabled(enabled);
                break;
            }
        }
        saveScripts(all);
    }

    public void deleteScript(String id) {
        List<ScriptItem> all = getScripts();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getId().equals(id)) {
                File f = new File(all.get(i).getFilePath());
                if (f.exists()) f.delete();
                all.remove(i);
                break;
            }
        }
        saveScripts(all);
    }

    public int getActiveCount() {
        int count = 0;
        for (ScriptItem item : getScripts()) {
            if (item.isEnabled()) count++;
        }
        return count;
    }

    public String buildInjectedScriptBundle() {
        StringBuilder sb = new StringBuilder();
        for (ScriptItem item : getScripts()) {
            if (!item.isEnabled()) continue;
            sb.append("// === MODULE: ").append(item.getName()).append(" ===\n");
            sb.append(readScriptCode(item.getFilePath())).append("\n");
        }
        return sb.toString();
    }

    private ScriptItem buildItemFromCode(String id, String fallbackName, String path, String code, boolean enabled) {
        String parsedName = extractMetaField(code, "name", fallbackName);
        String parsedCategory = extractMetaField(code, "category", "misc");
        int lines = code.isEmpty() ? 0 : code.split("\r?\n").length;
        return new ScriptItem(id, parsedName, parsedCategory, path, enabled, lines, code.length(), extractOptionsDefaults(code));
    }

    private String extractMetaField(String code, String key, String def) {
        Pattern p = Pattern.compile(key + "\\s*:\\s*[\"']([^\"']+)[\"']");
        Matcher m = p.matcher(code);
        return m.find() ? m.group(1) : def;
    }

    private String extractOptionsDefaults(String code) {
        JSONObject obj = new JSONObject();
        try {
            Pattern pDefStr = Pattern.compile("(\\w+)\\s*:\\s*\\{[^}]*def\\s*:\\s*[\"']([^\"']+)[\"']");
            Matcher m1 = pDefStr.matcher(code);
            while (m1.find()) obj.put(m1.group(1), m1.group(2));
            Pattern pDefNum = Pattern.compile("(\\w+)\\s*:\\s*\\{[^}]*def\\s*:\\s*(\\d+(?:\\.\\d+)?)");
            Matcher m2 = pDefNum.matcher(code);
            while (m2.find()) obj.put(m2.group(1), m2.group(2));
        } catch (Exception ignored) {
        }
        return obj.toString();
    }

    private void writeTextFile(File dest, String content) throws Exception {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(dest);
            out.write(content.getBytes(StandardCharsets.UTF_8));
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }

    private String queryFileName(Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            Cursor cursor = null;
            try {
                cursor = context.getContentResolver().query(uri, null, null, null, null);
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) result = cursor.getString(idx);
                }
            } catch (Exception ignored) {
            } finally {
                if (cursor != null) try { cursor.close(); } catch (Exception ignored) {}
            }
        }
        return result != null ? result : uri.getLastPathSegment();
    }
}
