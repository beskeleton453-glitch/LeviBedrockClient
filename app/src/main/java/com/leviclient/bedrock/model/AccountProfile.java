package com.leviclient.bedrock.model;

import org.json.JSONException;
import org.json.JSONObject;

public class AccountProfile {
    private String gamertag;
    private String xuid;
    private String accountType;
    private String accessToken;
    private String mcXstsToken;
    private String uhs;
    private boolean loggedIn;

    public AccountProfile(String gamertag, String xuid, String accountType, String accessToken, boolean loggedIn) {
        this(gamertag, xuid, accountType, accessToken, "", "", loggedIn);
    }

    public AccountProfile(String gamertag, String xuid, String accountType, String accessToken,
                          String mcXstsToken, String uhs, boolean loggedIn) {
        this.gamertag = gamertag;
        this.xuid = xuid;
        this.accountType = accountType;
        this.accessToken = accessToken;
        this.mcXstsToken = mcXstsToken != null ? mcXstsToken : "";
        this.uhs = uhs != null ? uhs : "";
        this.loggedIn = loggedIn;
    }

    public String getGamertag() { return gamertag; }
    public String getXuid() { return xuid; }
    public String getAccountType() { return accountType; }
    public String getAccessToken() { return accessToken; }
    public String getMcXstsToken() { return mcXstsToken; }
    public String getUhs() { return uhs; }
    public boolean isLoggedIn() { return loggedIn; }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("gamertag", gamertag);
        obj.put("xuid", xuid);
        obj.put("accountType", accountType);
        obj.put("accessToken", accessToken);
        obj.put("mcXstsToken", mcXstsToken);
        obj.put("uhs", uhs);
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
                obj.optString("mcXstsToken", ""),
                obj.optString("uhs", ""),
                obj.optBoolean("loggedIn", false)
        );
    }
}
