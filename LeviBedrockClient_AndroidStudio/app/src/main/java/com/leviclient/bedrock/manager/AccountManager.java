package com.leviclient.bedrock.manager;

import android.content.Context;
import android.content.SharedPreferences;
import com.leviclient.bedrock.model.AccountProfile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class AccountManager {
    private static final String PREFS = "levi_account_prefs_v3";
    private static final String KEY_PROFILE = "active_profile";
    private static final String KEY_ACCOUNTS = "saved_accounts";
    private final SharedPreferences prefs;

    public AccountManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public AccountProfile getProfile() {
        String raw = prefs.getString(KEY_PROFILE, null);
        if (raw == null) {
            return new AccountProfile("Chưa đăng nhập", "---", "LOCAL", "", false);
        }
        try {
            return AccountProfile.fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return new AccountProfile("Chưa đăng nhập", "---", "LOCAL", "", false);
        }
    }

    public List<AccountProfile> getSavedAccounts() {
        List<AccountProfile> list = new ArrayList<AccountProfile>();
        String raw = prefs.getString(KEY_ACCOUNTS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                AccountProfile p = AccountProfile.fromJson(arr.optJSONObject(i));
                if (p != null) list.add(p);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void saveProfile(AccountProfile profile) {
        try {
            prefs.edit().putString(KEY_PROFILE, profile.toJson().toString()).apply();
            List<AccountProfile> saved = getSavedAccounts();
            boolean updated = false;
            for (int i = 0; i < saved.size(); i++) {
                if (saved.get(i).getGamertag().equalsIgnoreCase(profile.getGamertag())) {
                    saved.set(i, profile);
                    updated = true;
                    break;
                }
            }
            if (!updated) saved.add(profile);
            JSONArray arr = new JSONArray();
            for (AccountProfile p : saved) arr.put(p.toJson());
            prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public void logout() {
        prefs.edit().remove(KEY_PROFILE).apply();
    }
}
