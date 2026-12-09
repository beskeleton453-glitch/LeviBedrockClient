package com.leviclient.bedrock.model;

import org.json.JSONException;
import org.json.JSONObject;

public class ServerEntry {
    private String id;
    private String name;
    private String host;
    private int port;
    private String targetVersion;
    private String lastPingStatus;

    public ServerEntry(String id, String name, String host, int port, String targetVersion) {
        this.id = id;
        this.name = name;
        this.host = host;
        this.port = port;
        this.targetVersion = targetVersion;
        this.lastPingStatus = "Chưa kiểm tra";
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getTargetVersion() { return targetVersion; }
    public String getLastPingStatus() { return lastPingStatus; }

    public void setLastPingStatus(String status) { this.lastPingStatus = status; }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("host", host);
        obj.put("port", port);
        obj.put("targetVersion", targetVersion);
        return obj;
    }

    public static ServerEntry fromJson(JSONObject obj) {
        return new ServerEntry(
                obj.optString("id", String.valueOf(System.currentTimeMillis())),
                obj.optString("name", "Bedrock Server"),
                obj.optString("host", "127.0.0.1"),
                obj.optInt("port", 19132),
                obj.optString("targetVersion", "1.26.62")
        );
    }
}
