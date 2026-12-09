package com.leviclient.bedrock.model;

import org.json.JSONException;
import org.json.JSONObject;

public class ClientModule {
    private String id;
    private String name;
    private String category; // Combat, Movement, Visual, Player, World, HUD
    private String description;
    private boolean enabled;
    private String modeValue;
    private int rangeValue;

    public ClientModule(String id, String name, String category, String description,
                        boolean enabled, String modeValue, int rangeValue) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.description = description;
        this.enabled = enabled;
        this.modeValue = modeValue;
        this.rangeValue = rangeValue;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public boolean isEnabled() { return enabled; }
    public String getModeValue() { return modeValue; }
    public int getRangeValue() { return rangeValue; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setModeValue(String modeValue) { this.modeValue = modeValue; }
    public void setRangeValue(int rangeValue) { this.rangeValue = rangeValue; }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("category", category);
        obj.put("description", description);
        obj.put("enabled", enabled);
        obj.put("modeValue", modeValue);
        obj.put("rangeValue", rangeValue);
        return obj;
    }

    public static ClientModule fromJson(JSONObject obj) {
        return new ClientModule(
                obj.optString("id"),
                obj.optString("name"),
                obj.optString("category", "Visual"),
                obj.optString("description", ""),
                obj.optBoolean("enabled", false),
                obj.optString("modeValue", "Default"),
                obj.optInt("rangeValue", 1)
        );
    }
}
