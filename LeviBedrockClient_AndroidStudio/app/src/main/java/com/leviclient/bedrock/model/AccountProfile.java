package com.leviclient.bedrock.model;

import org.json.JSONException;
import org.json.JSONObject;

public class AccountProfile {
    private String gamertag;
    private String xuid;
    private String accountType;
    private String accessToken;
    private boolean loggedIn;

    public AccountProfile(String gamertag, String xuid, String accountType, String accessToken, boolean loggedIn) {
        this.gamertag = gamertag;
        this.xuid = xuid;
        this.accountType = accountType;
        this.accessToken = accessToken;
        this.loggedIn = loggedIn;
    }

    public String getGamertag() { return gamertag; }
    public String getXuid() { return xuid; }
    public String getAccountType() { return accountType; }
    public String getAccessToken() { return accessToken; }
    public boolean isLoggedIn() { return loggedIn; }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("gamertag", gamertag);
        obj.put("xuid", xuid);
        obj.put("accountType", accountType);
        obj.put("accessToken", accessToken);
        obj.put("loggedIn", loggedIn);
        return obj;
    }

    public static AccountProfile fromJson(JSONObject obj) {
        if (obj == null) return null;
        return new AccountProfile(
                obj.optString("gamertag", "Chưa đăng nhập"),
                obj.optString("xuid", "---"),
                obj.optString("accountType", "LOCAL"),
                obj.optString("accessToken", ""),
                obj.optBoolean("loggedIn", false)
        );
    }
}
