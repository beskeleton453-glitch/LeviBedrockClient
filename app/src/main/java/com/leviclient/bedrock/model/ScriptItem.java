package com.leviclient.bedrock.model;

import org.json.JSONException;
import org.json.JSONObject;

public class ScriptItem {
    private String id;
    private String name;
    private String category;
    private String filePath;
    private boolean enabled;
    private int lineCount;
    private int charCount;
    private String optionsJson;

    public ScriptItem(String id, String name, String category, String filePath,
                      boolean enabled, int lineCount, int charCount, String optionsJson) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.filePath = filePath;
        this.enabled = enabled;
        this.lineCount = lineCount;
        this.charCount = charCount;
        this.optionsJson = optionsJson;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getFilePath() { return filePath; }
    public boolean isEnabled() { return enabled; }
    public int getLineCount() { return lineCount; }
    public int getCharCount() { return charCount; }
    public String getOptionsJson() { return optionsJson; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("category", category);
        obj.put("filePath", filePath);
        obj.put("enabled", enabled);
        obj.put("lineCount", lineCount);
        obj.put("charCount", charCount);
        obj.put("optionsJson", optionsJson);
        return obj;
    }

    public static ScriptItem fromJson(JSONObject obj) {
        return new ScriptItem(
                obj.optString("id"),
                obj.optString("name", "Unnamed Script"),
                obj.optString("category", "misc"),
                obj.optString("filePath"),
                obj.optBoolean("enabled", false),
                obj.optInt("lineCount", 0),
                obj.optInt("charCount", 0),
                obj.optString("optionsJson", "{}")
        );
    }
}
