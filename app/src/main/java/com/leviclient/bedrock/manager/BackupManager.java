package com.leviclient.bedrock.manager;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import com.leviclient.bedrock.model.AccountProfile;
import com.leviclient.bedrock.model.ClientModule;
import com.leviclient.bedrock.model.NetworkMode;
import com.leviclient.bedrock.model.ScriptItem;
import com.leviclient.bedrock.model.ServerEntry;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class BackupManager {

    private static final String AUTO_BACKUP_NAME = "levi_auto_backup.json";
    private static final String RELATIVE_DOCS_DIR = Environment.DIRECTORY_DOCUMENTS + "/LeviBedrockClient";

    public static JSONObject buildBackupJson(Context context) throws Exception {
        PrefsManager prefs = new PrefsManager(context);
        AccountManager accountManager = new AccountManager(context);
        ServerManager serverManager = new ServerManager(context);
        ModuleManager moduleManager = new ModuleManager(context);
        ScriptManager scriptManager = new ScriptManager(context);

        JSONObject root = new JSONObject();
        root.put("formatVersion", 2);
        root.put("exportedAt", System.currentTimeMillis());

        JSONObject prefsObj = new JSONObject();
        prefsObj.put("targetPackage", prefs.getTargetPackage());
        prefsObj.put("targetAppName", prefs.getTargetAppName());
        prefsObj.put("mcVersion", prefs.getMcVersion());
        prefsObj.put("networkMode", prefs.getNetworkMode().name());
        prefsObj.put("activeServerId", prefs.getActiveServerId());
        prefsObj.put("popupAlpha", prefs.getPopupAlphaPercent());
        prefsObj.put("hudEnabled", prefs.isHudEnabled());
        root.put("prefs", prefsObj);

        JSONObject accObj = new JSONObject();
        accObj.put("activeProfile", accountManager.getProfile().toJson());
        JSONArray savedAccs = new JSONArray();
        for (AccountProfile p : accountManager.getSavedAccounts()) {
            savedAccs.put(p.toJson());
        }
        accObj.put("savedAccounts", savedAccs);
        root.put("accounts", accObj);

        JSONArray srvArr = new JSONArray();
        for (ServerEntry s : serverManager.getServers()) {
            srvArr.put(s.toJson());
        }
        root.put("servers", srvArr);

        JSONArray modArr = new JSONArray();
        for (ClientModule m : moduleManager.getModules()) {
            modArr.put(m.toJson());
        }
        root.put("modules", modArr);

        JSONArray scrArr = new JSONArray();
        for (ScriptItem s : scriptManager.getScripts()) {
            JSONObject so = new JSONObject();
            so.put("id", s.getId());
            so.put("name", s.getName());
            so.put("category", s.getCategory());
            so.put("enabled", s.isEnabled());
            so.put("code", scriptManager.readScriptCode(s.getFilePath()));
            scrArr.put(so);
        }
        root.put("scripts", scrArr);

        return root;
    }

    public static void exportToUri(Context context, Uri uri) throws Exception {
        String json = buildBackupJson(context).toString(2);
        OutputStream out = null;
        try {
            out = context.getContentResolver().openOutputStream(uri);
            if (out == null) throw new IllegalStateException("Không thể ghi vào tệp sao lưu");
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }

    public static String importFromUri(Context context, Uri uri) throws Exception {
        InputStream in = null;
        String raw;
        try {
            in = context.getContentResolver().openInputStream(uri);
            if (in == null) throw new IllegalStateException("Không thể đọc tệp sao lưu");
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) > 0) {
                baos.write(buf, 0, len);
            }
            raw = new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
        return restoreFromJson(context, raw);
    }

    public static String restoreFromJson(Context context, String rawJson) throws Exception {
        JSONObject root = new JSONObject(rawJson);
        PrefsManager prefs = new PrefsManager(context);
        AccountManager accountManager = new AccountManager(context);
        ServerManager serverManager = new ServerManager(context);
        ModuleManager moduleManager = new ModuleManager(context);
        ScriptManager scriptManager = new ScriptManager(context);

        int restoredItems = 0;

        JSONObject prefsObj = root.optJSONObject("prefs");
        if (prefsObj != null) {
            prefs.setTargetApp(
                    prefsObj.optString("targetPackage", "com.mojang.minecraftpe"),
                    prefsObj.optString("targetAppName", "Minecraft")
            );
            prefs.setNetworkMode(NetworkMode.fromName(prefsObj.optString("networkMode", NetworkMode.MITM_CLOUDBURST.name())));
            prefs.setActiveServerId(prefsObj.optString("activeServerId", "srv_hive"));
            prefs.setPopupAlphaPercent(prefsObj.optInt("popupAlpha", 98));
            prefs.setHudEnabled(prefsObj.optBoolean("hudEnabled", true));
        }

        JSONObject accObj = root.optJSONObject("accounts");
        if (accObj != null) {
            JSONArray savedArr = accObj.optJSONArray("savedAccounts");
            if (savedArr != null) {
                for (int i = 0; i < savedArr.length(); i++) {
                    AccountProfile p = AccountProfile.fromJson(savedArr.optJSONObject(i));
                    if (p != null && p.isLoggedIn()) {
                        accountManager.saveProfile(p);
                        restoredItems++;
                    }
                }
            }
            AccountProfile active = AccountProfile.fromJson(accObj.optJSONObject("activeProfile"));
            if (active != null && active.isLoggedIn()) {
                accountManager.saveProfile(active);
            }
        }

        JSONArray srvArr = root.optJSONArray("servers");
        if (srvArr != null && srvArr.length() > 0) {
            List<ServerEntry> list = new ArrayList<ServerEntry>();
            for (int i = 0; i < srvArr.length(); i++) {
                ServerEntry s = ServerEntry.fromJson(srvArr.optJSONObject(i));
                if (s != null) {
                    list.add(s);
                    restoredItems++;
                }
            }
            if (!list.isEmpty()) serverManager.saveServers(list);
        }

        JSONArray modArr = root.optJSONArray("modules");
        if (modArr != null && modArr.length() > 0) {
            List<ClientModule> list = new ArrayList<ClientModule>();
            for (int i = 0; i < modArr.length(); i++) {
                ClientModule m = ClientModule.fromJson(modArr.optJSONObject(i));
                if (m != null) {
                    list.add(m);
                    restoredItems++;
                }
            }
            if (!list.isEmpty()) moduleManager.saveModules(list);
        }

        JSONArray scrArr = root.optJSONArray("scripts");
        if (scrArr != null) {
            for (ScriptItem old : scriptManager.getScripts()) {
                scriptManager.deleteScript(old.getId());
            }
            for (int i = 0; i < scrArr.length(); i++) {
                JSONObject so = scrArr.optJSONObject(i);
                if (so == null) continue;
                String name = so.optString("name", "RestoredScript");
                String code = so.optString("code", "");
                boolean enabled = so.optBoolean("enabled", true);
                if (!code.isEmpty()) {
                    ScriptItem created = scriptManager.createScriptFromText(name, code);
                    scriptManager.toggleScript(created.getId(), enabled);
                    restoredItems++;
                }
            }
        }

        return "Đã khôi phục " + restoredItems + " mục (Tài khoản, Server, Modules, Scripts)!";
    }

    public static void saveAutoSnapshot(Context context) {
        try {
            String json = buildBackupJson(context).toString();
            File dir = context.getExternalFilesDir(null);
            if (dir != null) {
                File outFile = new File(dir, AUTO_BACKUP_NAME);
                FileOutputStream fos = new FileOutputStream(outFile);
                fos.write(json.getBytes(StandardCharsets.UTF_8));
                fos.close();
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToMediaStoreDocs(context, json);
            }
        } catch (Exception ignored) {
        }
    }

    public static boolean tryAutoRestoreIfEmpty(Context context) {
        try {
            AccountManager am = new AccountManager(context);
            if (am.getProfile().isLoggedIn()) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Uri existing = findMediaStoreBackupUri(context);
                if (existing != null) {
                    importFromUri(context, existing);
                    return am.getProfile().isLoggedIn();
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static void saveToMediaStoreDocs(Context context, String json) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        try {
            ContentResolver cr = context.getContentResolver();
            Uri existing = findMediaStoreBackupUri(context);
            if (existing != null) {
                try {
                    OutputStream os = cr.openOutputStream(existing, "wt");
                    if (os != null) {
                        os.write(json.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                        os.close();
                        return;
                    }
                } catch (Exception ignored) {
                    cr.delete(existing, null, null);
                }
            }
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, AUTO_BACKUP_NAME);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_DOCS_DIR);
            Uri uri = cr.insert(MediaStore.Files.getContentUri("external"), cv);
            if (uri != null) {
                OutputStream os = cr.openOutputStream(uri);
                if (os != null) {
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                    os.flush();
                    os.close();
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static Uri findMediaStoreBackupUri(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null;
        Cursor cursor = null;
        try {
            ContentResolver cr = context.getContentResolver();
            Uri collection = MediaStore.Files.getContentUri("external");
            String[] projection = new String[]{MediaStore.MediaColumns._ID};
            String selection = MediaStore.MediaColumns.DISPLAY_NAME + "=?";
            String[] args = new String[]{AUTO_BACKUP_NAME};
            cursor = cr.query(collection, projection, selection, args, MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(0);
                return Uri.withAppendedPath(collection, String.valueOf(id));
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) try { cursor.close(); } catch (Exception ignored) {}
        }
        return null;
    }
}
