package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.SharedPreferences;
import com.leviclient.bedrock.model.NetworkMode;

public class PrefsManager {
    private static final String PREFS_NAME = "levi_bedrock_prefs_v3";
    private static final String KEY_TARGET_PACKAGE = "target_package";
    private static final String KEY_TARGET_APP_NAME = "target_app_name";
    private static final String KEY_MC_VERSION = "mc_version";
    private static final String KEY_NETWORK_MODE = "network_mode";
    private static final String KEY_ACTIVE_SERVER_ID = "active_server_id";
    private static final String KEY_POPUP_ALPHA = "popup_alpha";
    private static final String KEY_HUD_ENABLED = "hud_enabled";
    private static final String KEY_LOCAL_PROXY_PORT = "local_proxy_port";

    public static final String[] SUPPORTED_VERSIONS = {
            "1.26.52", "1.26.53", "1.26.54", "1.26.55",
            "1.26.56", "1.26.58", "1.26.60", "1.26.62"
    };

    private final SharedPreferences prefs;

    public PrefsManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getTargetPackage() {
        return prefs.getString(KEY_TARGET_PACKAGE, "com.mojang.minecraftpe");
    }

    public String getTargetAppName() {
        return prefs.getString(KEY_TARGET_APP_NAME, "Minecraft (Mặc định)");
    }

    public void setTargetApp(String packageName, String appName) {
        prefs.edit()
                .putString(KEY_TARGET_PACKAGE, packageName)
                .putString(KEY_TARGET_APP_NAME, appName)
                .apply();
    }

    public String getMcVersion() {
        return prefs.getString(KEY_MC_VERSION, "1.26.62");
    }

    public void setMcVersion(String version) {
        prefs.edit().putString(KEY_MC_VERSION, version).apply();
    }

    public NetworkMode getNetworkMode() {
        return NetworkMode.fromName(prefs.getString(KEY_NETWORK_MODE, NetworkMode.MITM_CLOUDBURST.name()));
    }

    public void setNetworkMode(NetworkMode mode) {
        prefs.edit().putString(KEY_NETWORK_MODE, mode.name()).apply();
    }

    public String getActiveServerId() {
        return prefs.getString(KEY_ACTIVE_SERVER_ID, "srv_lan");
    }

    public void setActiveServerId(String serverId) {
        prefs.edit().putString(KEY_ACTIVE_SERVER_ID, serverId).apply();
    }

    public int getPopupAlphaPercent() {
        return prefs.getInt(KEY_POPUP_ALPHA, 98);
    }

    public void setPopupAlphaPercent(int alpha) {
        prefs.edit().putInt(KEY_POPUP_ALPHA, Math.max(55, Math.min(100, alpha))).apply();
    }

    public boolean isHudEnabled() {
        return prefs.getBoolean(KEY_HUD_ENABLED, true);
    }

    public void setHudEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HUD_ENABLED, enabled).apply();
    }

    public int getLocalProxyPort() {
        return prefs.getInt(KEY_LOCAL_PROXY_PORT, 19132);
    }
}
