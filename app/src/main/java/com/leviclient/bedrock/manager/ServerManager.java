package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.SharedPreferences;
import com.leviclient.bedrock.model.ServerEntry;
import com.leviclient.bedrock.network.NetworkUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ServerManager {
    private static final String PREFS = "levi_servers_prefs_v7";
    private static final String KEY_LIST = "server_list";
    private final SharedPreferences prefs;

    public ServerManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.contains(KEY_LIST)) {
            seedDefaults();
        }
    }

    private void seedDefaults() {
        List<ServerEntry> defaults = new ArrayList<ServerEntry>();
        defaults.add(new ServerEntry("srv_hive", "The Hive", "geo.hivebedrock.network", 19132, "1.26.62"));
        defaults.add(new ServerEntry("srv_cubecraft", "CubeCraft", "play.cubecraft.net", 19132, "1.26.62"));
        defaults.add(new ServerEntry("srv_galaxite", "Galaxite", "play.galaxite.net", 19132, "1.26.62"));
        defaults.add(new ServerEntry("srv_lan", "Local LAN Relay (IP máy)", NetworkUtils.getLocalIpv4Address(), 19132, "1.26.52 - 1.26.62"));
        saveServers(defaults);
    }

    public List<ServerEntry> getServers() {
        List<ServerEntry> list = new ArrayList<ServerEntry>();
        String raw = prefs.getString(KEY_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) list.add(ServerEntry.fromJson(obj));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void saveServers(List<ServerEntry> servers) {
        JSONArray arr = new JSONArray();
        for (ServerEntry s : servers) {
            try { arr.put(s.toJson()); } catch (Exception ignored) {}
        }
        prefs.edit().putString(KEY_LIST, arr.toString()).apply();
    }

    public void addServer(ServerEntry entry) {
        List<ServerEntry> list = getServers();
        list.add(entry);
        saveServers(list);
    }

    public void removeServer(String id) {
        List<ServerEntry> list = getServers();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(id)) {
                list.remove(i);
                break;
            }
        }
        saveServers(list);
    }

    public ServerEntry findById(String id) {
        for (ServerEntry s : getServers()) {
            if (s.getId().equals(id)) return s;
        }
        return null;
    }
}
