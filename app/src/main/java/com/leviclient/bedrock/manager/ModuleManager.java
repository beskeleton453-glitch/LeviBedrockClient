package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.SharedPreferences;
import com.leviclient.bedrock.model.ClientModule;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    private static final String PREFS = "levi_modules_prefs_v12";
    private static final String KEY_MODULES = "modules_json";
    private final SharedPreferences prefs;

    public ModuleManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.contains(KEY_MODULES)) {
            seedDefaults();
        }
    }

    private void seedDefaults() {
        List<ClientModule> list = new ArrayList<ClientModule>();

        // COMBAT
        list.add(new ClientModule("mod_killaura", "KillAura", "Combat", "Tự động tấn công mục tiêu xung quanh", false, "4.2m", 4));
        list.add(new ClientModule("mod_packetaura", "PacketAura", "Combat", "Đánh gói tin tốc độ cao", false, "Silent", 4));
        list.add(new ClientModule("mod_reach", "Reach", "Combat", "Mở rộng tầm đánh hợp lý", false, "3.5", 4));
        list.add(new ClientModule("mod_triggerbot", "TriggerBot", "Combat", "Tự đánh khi vào tầm cận chiến", false, "Legit", 3));
        list.add(new ClientModule("mod_critaura", "CritAura", "Combat", "Tự động nhảy chí mạng khi đánh", false, "Packet", 1));

        // MOVEMENT
        list.add(new ClientModule("mod_autosprint", "Sprint", "Movement", "Tự động chạy nhanh khi di chuyển", true, "Always", 1));
        list.add(new ClientModule("mod_speed", "Speed", "Movement", "Tăng tốc độ di chuyển (Effect/Packet)", false, "1.3x", 2));
        list.add(new ClientModule("mod_fly", "Fly", "Movement", "Mở khóa bay qua UpdateAbilitiesPacket", false, "Abilities", 3));
        list.add(new ClientModule("mod_nofall", "NoFall", "Movement", "Giảm sát thương rơi khi tiếp đất", false, "Packet", 1));
        list.add(new ClientModule("mod_velocity", "AntiKnockback", "Movement", "Chặn lực đẩy lùi khi bị đánh", false, "0% H/V", 0));

        // VISUAL / ESP
        list.add(new ClientModule("mod_esp_player", "ESP", "Visual", "Vẽ khung 2D người chơi qua Overlay + MITM", false, "2D Box", 64));
        list.add(new ClientModule("mod_nametags", "NameTag", "Visual", "Hiển thị tên & khoảng cách người chơi", false, "Overlay", 64));
        list.add(new ClientModule("mod_minimap", "Minimap", "Visual", "Bản đồ radar thu nhỏ góc màn hình", false, "Radar", 48));
        list.add(new ClientModule("mod_fullbright", "FullBright", "Visual", "Sáng rõ toàn bộ hang động (Night Vision)", true, "Gamma", 100));
        list.add(new ClientModule("mod_freecam", "FreeCamera", "Visual", "Chuyển Spectator phía client để do thám", false, "Spectator", 32));
        list.add(new ClientModule("mod_nohurtcam", "NoHurtCam", "Visual", "Tắt rung màn hình khi bị đánh", false, "Off", 1));
        list.add(new ClientModule("mod_arraylist", "ArrayList", "Visual", "Hiển thị danh sách module đang bật trên HUD", true, "TopRight", 1));
        list.add(new ClientModule("mod_watermark", "Watermark", "Visual", "Hiển thị logo & thông tin client", true, "Levi", 1));

        // PLAYER
        list.add(new ClientModule("mod_fastbreak", "FastBreak", "Player", "Đào block nhanh hơn (Haste Packet)", false, "Haste II", 2));

        // WORLD / MISC
        list.add(new ClientModule("mod_nuker", "Nuker", "World", "Phá block xung quanh qua Script", false, "Around", 2));
        list.add(new ClientModule("mod_antiafk", "AntiAFK", "World", "Tránh bị kick do đứng yên quá lâu", false, "Packet", 1));

        saveModules(list);
    }

    public List<ClientModule> getModules() {
        List<ClientModule> list = new ArrayList<ClientModule>();
        String raw = prefs.getString(KEY_MODULES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) list.add(ClientModule.fromJson(obj));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public List<ClientModule> getByCategory(String category) {
        List<ClientModule> all = getModules();
        if ("All".equalsIgnoreCase(category)) return all;
        List<ClientModule> filtered = new ArrayList<ClientModule>();
        for (ClientModule m : all) {
            if (m.getCategory().equalsIgnoreCase(category)) filtered.add(m);
        }
        return filtered;
    }

    public List<ClientModule> getEnabledModules() {
        List<ClientModule> enabled = new ArrayList<ClientModule>();
        for (ClientModule m : getModules()) {
            if (m.isEnabled()) enabled.add(m);
        }
        return enabled;
    }

    public void saveModules(List<ClientModule> list) {
        JSONArray arr = new JSONArray();
        for (ClientModule m : list) {
            try { arr.put(m.toJson()); } catch (Exception ignored) {}
        }
        prefs.edit().putString(KEY_MODULES, arr.toString()).apply();
    }

    public void toggleModule(String id, boolean enabled) {
        List<ClientModule> all = getModules();
        for (ClientModule m : all) {
            if (m.getId().equals(id)) {
                m.setEnabled(enabled);
                break;
            }
        }
        saveModules(all);
    }

    public void updateModuleConfig(String id, String modeValue, int rangeValue) {
        List<ClientModule> all = getModules();
        for (ClientModule m : all) {
            if (m.getId().equals(id)) {
                m.setModeValue(modeValue);
                m.setRangeValue(rangeValue);
                break;
            }
        }
        saveModules(all);
    }

    public int getEnabledCount() {
        int c = 0;
        for (ClientModule m : getModules()) {
            if (m.isEnabled()) c++;
        }
        return c;
    }
}
