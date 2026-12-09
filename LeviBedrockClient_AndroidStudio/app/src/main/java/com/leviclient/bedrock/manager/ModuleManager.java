package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.SharedPreferences;
import com.leviclient.bedrock.model.ClientModule;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    private static final String PREFS = "levi_modules_prefs_v9";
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

        // COMBAT (Prime Client style)
        list.add(new ClientModule("mod_killaura", "KillAura", "Combat", "Tự động tấn công mục tiêu xung quanh", false, "Multi", 4));
        list.add(new ClientModule("mod_packetaura", "PacketAura", "Combat", "Đánh gói tin tốc độ cao", false, "Silent", 4));
        list.add(new ClientModule("mod_reach", "Reach", "Combat", "Mở rộng tầm đánh hợp lý", false, "3.2", 3));
        list.add(new ClientModule("mod_hitbox", "Hitbox", "Combat", "Mở rộng vùng va chạm mục tiêu", false, "0.25", 2));
        list.add(new ClientModule("mod_autoclicker", "AutoClicker", "Combat", "Tự động click đánh theo CPS", false, "12 CPS", 12));
        list.add(new ClientModule("mod_triggerbot", "TriggerBot", "Combat", "Tự đánh khi tâm ngắm vào địch", false, "Legit", 3));
        list.add(new ClientModule("mod_critaura", "CritAura", "Combat", "Tự động nhảy chí mạng khi đánh", false, "Packet", 1));
        list.add(new ClientModule("mod_crystalaura", "CrystalAura", "Combat", "Đặt & kích nổ End Crystal thông minh", false, "Safe", 5));
        list.add(new ClientModule("mod_anchoraura", "AutoAnchor", "Combat", "Tự nạp Glowstone & kích nổ Anchor", false, "Normal", 4));
        list.add(new ClientModule("mod_bedaura", "BedAura", "Combat", "Tự động phá giường xung quanh", false, "ThroughWall", 4));
        list.add(new ClientModule("mod_bowspam", "BowSpam", "Combat", "Bắn cung liên thanh", false, "Fast", 5));
        list.add(new ClientModule("mod_autoweapon", "AutoWeapon", "Combat", "Tự đổi sang kiếm/rìu mạnh nhất", false, "Sword", 1));

        // MOVEMENT (Motion)
        list.add(new ClientModule("mod_autosprint", "Sprint", "Movement", "Tự động chạy nhanh khi di chuyển", true, "Always", 1));
        list.add(new ClientModule("mod_speed", "Speed", "Movement", "Tăng tốc độ di chuyển (Strafe/Bhop)", false, "Bhop", 2));
        list.add(new ClientModule("mod_fly", "Fly", "Movement", "Bay tự do trên không", false, "Vanilla", 3));
        list.add(new ClientModule("mod_jetpack", "Jetpack", "Movement", "Bay theo hướng nhìn", false, "Smooth", 3));
        list.add(new ClientModule("mod_nofall", "NoFall", "Movement", "Giảm sát thương rơi khi tiếp đất", false, "Packet", 1));
        list.add(new ClientModule("mod_velocity", "AntiKnockback", "Movement", "Giảm lực đẩy lùi khi bị đánh", false, "0% H/V", 0));
        list.add(new ClientModule("mod_scaffold", "WScaffold", "Movement", "Tự đặt block dưới chân khi chạy", false, "Normal", 2));
        list.add(new ClientModule("mod_safewalk", "SafeWalk", "Movement", "Không bị rơi mép block", false, "Sneak", 1));
        list.add(new ClientModule("mod_antivoid", "AntiVoid", "Movement", "Tự kéo lại khi rơi xuống hư không", false, "Motion", 4));
        list.add(new ClientModule("mod_step", "Step", "Movement", "Bước lên block cao không cần nhảy", false, "1.5", 2));
        list.add(new ClientModule("mod_jesus", "Jesus", "Movement", "Đi trên mặt nước", false, "Solid", 1));
        list.add(new ClientModule("mod_phase", "Phase / NoClip", "Movement", "Đi xuyên qua tường/block", false, "Clip", 1));

        // VISUAL / ESP
        list.add(new ClientModule("mod_esp_player", "ESP", "Visual", "Hiển thị khung & khoảng cách người chơi", true, "2D Box", 64));
        list.add(new ClientModule("mod_esp_item", "ItemESP", "Visual", "Đánh dấu vật phẩm rơi trên đất", false, "Label", 48));
        list.add(new ClientModule("mod_nametags", "NameTag", "Visual", "Hiển thị tên, máu và giáp rõ hơn", false, "Full", 64));
        list.add(new ClientModule("mod_fullbright", "FullBright", "Visual", "Sáng rõ toàn bộ hang động", true, "Gamma", 100));
        list.add(new ClientModule("mod_xray", "Xray", "Visual", "Nhìn xuyên block tìm quặng & rương", false, "Diamond+Debris", 32));
        list.add(new ClientModule("mod_freecam", "FreeCamera", "Visual", "Camera bay tự do do thám xung quanh", false, "Spectate", 32));
        list.add(new ClientModule("mod_arraylist", "ArrayList", "Visual", "Hiển thị danh sách module đang bật trên HUD", true, "TopRight", 1));
        list.add(new ClientModule("mod_watermark", "Watermark", "Visual", "Hiển thị logo & thông tin client", true, "Prime", 1));
        list.add(new ClientModule("mod_minimap", "Minimap", "Visual", "Bản đồ thu nhỏ người chơi & quái", false, "Radar", 48));
        list.add(new ClientModule("mod_nohurtcam", "NoHurtCamera", "Visual", "Tắt rung màn hình khi bị đánh", false, "Off", 1));
        list.add(new ClientModule("mod_customfov", "CustomFov", "Visual", "Tùy chỉnh góc nhìn FOV", false, "100", 100));

        // PLAYER
        list.add(new ClientModule("mod_fastbreak", "FastBreak", "Player", "Đào block nhanh hơn", false, "Packet", 2));
        list.add(new ClientModule("mod_fastplace", "FastPlace", "Player", "Đặt block không delay", false, "0-tick", 1));
        list.add(new ClientModule("mod_autototem", "AutoTotem", "Player", "Tự cầm Totem vào tay phụ", false, "Offhand", 1));
        list.add(new ClientModule("mod_autoeat", "AutoEat", "Player", "Tự động ăn khi đói", false, "Food", 10));
        list.add(new ClientModule("mod_cheststealer", "ChestStealer", "Player", "Lấy nhanh vật phẩm trong rương", false, "Fast", 2));
        list.add(new ClientModule("mod_invhelper", "InvHelper", "Player", "Tự sắp xếp túi đồ & giáp", false, "Auto", 1));

        // WORLD / MISC
        list.add(new ClientModule("mod_nuker", "Nuker", "World", "Phá nhanh block xung quanh / phía trước", false, "Around", 2));
        list.add(new ClientModule("mod_automine", "AutoMine", "World", "Tự động đào quặng chỉ định", false, "Ores", 3));
        list.add(new ClientModule("mod_chunkfinder", "ChunkFinder", "World", "Đánh dấu chunk mới / stash", false, "NewChunk", 64));
        list.add(new ClientModule("mod_antiafk", "AntiAFK", "World", "Tránh bị kick do đứng yên quá lâu", false, "Jump", 1));
        list.add(new ClientModule("mod_timer", "Timer", "World", "Tăng tốc độ tick game", false, "1.2x", 1));
        list.add(new ClientModule("mod_spammer", "Spammer", "World", "Tự động gửi tin nhắn chat", false, "3s", 3));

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
