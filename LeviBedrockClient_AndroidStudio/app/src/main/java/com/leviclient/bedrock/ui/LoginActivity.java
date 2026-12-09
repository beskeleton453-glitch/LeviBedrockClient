package com.leviclient.bedrock.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import com.leviclient.bedrock.R;
import com.leviclient.bedrock.manager.AccountManager;
import com.leviclient.bedrock.model.AccountProfile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class LoginActivity extends Activity {

    // Client ID chính thức dùng cho Xbox Live Device Code Flow (Minecraft Bedrock / Switch)
    private static final String BEDROCK_CLIENT_ID = "00000000441cc96b";
    private static final String XBL_SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";

    private AccountManager accountManager;
    private WebView webView;
    private TextView txtLoginStatus;
    private TextView txtDeviceCode;
    private volatile boolean isPolling = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        accountManager = new AccountManager(this);
        final EditText edtGamertag = findViewById(R.id.edt_gamertag);
        Button btnLocalLogin = findViewById(R.id.btn_local_login);
        Button btnMsOauth = findViewById(R.id.btn_ms_oauth);
        Button btnCopyCode = findViewById(R.id.btn_copy_device_code);
        Button btnLogout = findViewById(R.id.btn_logout);
        Button btnBack = findViewById(R.id.btn_login_back);
        txtLoginStatus = findViewById(R.id.txt_login_status);
        txtDeviceCode = findViewById(R.id.txt_device_code);
        webView = findViewById(R.id.webview_oauth);

        AccountProfile current = accountManager.getProfile();
        if (current.isLoggedIn()) {
            txtLoginStatus.setText("Đang đăng nhập: " + current.getGamertag() + " (XUID: " + current.getXuid() + ")");
        }

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        webView.setWebViewClient(new WebViewClient());

        btnMsOauth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startDeviceCodeFlow();
            }
        });

        btnCopyCode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String code = txtDeviceCode.getText().toString().replace("Mã xác nhận: ", "").trim();
                if (!code.isEmpty() && !code.startsWith("---")) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("XboxCode", code));
                    Toast.makeText(LoginActivity.this, "Đã copy mã: " + code, Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnLocalLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String tag = edtGamertag.getText().toString().trim();
                if (tag.isEmpty()) {
                    Toast.makeText(LoginActivity.this, "Vui lòng nhập Gamertag", Toast.LENGTH_SHORT).show();
                    return;
                }
                accountManager.saveProfile(new AccountProfile(tag, "LOCAL_" + Math.abs(tag.hashCode()), "LOCAL", "local", true));
                Toast.makeText(LoginActivity.this, "Đã lưu tài khoản: " + tag, Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isPolling = false;
                accountManager.logout();
                txtLoginStatus.setText("Đã đăng xuất");
            }
        });

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isPolling = false;
                finish();
            }
        });
    }

    @Override
    protected void onDestroy() {
        isPolling = false;
        super.onDestroy();
    }

    private void startDeviceCodeFlow() {
        isPolling = false;
        txtLoginStatus.setText("Đang tạo mã đăng nhập Microsoft...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String form = "scope=" + URLEncoder.encode(XBL_SCOPE, "UTF-8")
                            + "&client_id=" + BEDROCK_CLIENT_ID
                            + "&response_type=device_code";
                    JSONObject resp = postForm("https://login.live.com/oauth20_connect.srf", form);

                    final String userCode = resp.getString("user_code");
                    final String deviceCode = resp.getString("device_code");
                    final String verifyUri = resp.optString("verification_uri", "https://www.microsoft.com/link");
                    final int intervalSec = Math.max(3, resp.optInt("interval", 5));

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            txtDeviceCode.setVisibility(View.VISIBLE);
                            txtDeviceCode.setText("Mã xác nhận: " + userCode);
                            txtLoginStatus.setText("Nhập mã trên vào trang Microsoft bên dưới để đăng nhập");
                            webView.setVisibility(View.VISIBLE);
                            webView.loadUrl(verifyUri);
                        }
                    });

                    isPolling = true;
                    pollForToken(deviceCode, intervalSec);
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            txtLoginStatus.setText("Lỗi khởi tạo Device Code: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void pollForToken(final String deviceCode, final int intervalSec) {
        while (isPolling) {
            try {
                Thread.sleep(intervalSec * 1000L);
                if (!isPolling) return;

                String form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:device_code", "UTF-8")
                        + "&client_id=" + BEDROCK_CLIENT_ID
                        + "&device_code=" + URLEncoder.encode(deviceCode, "UTF-8");
                JSONObject tokenResp = postForm("https://login.live.com/oauth20_token.srf", form);

                if (tokenResp.has("access_token")) {
                    isPolling = false;
                    final String accessToken = tokenResp.getString("access_token");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            txtLoginStatus.setText("Đã xác thực Microsoft! Đang lấy Gamertag...");
                        }
                    });
                    exchangeXboxLiveToken(accessToken);
                    return;
                }
            } catch (Exception ignored) {
                // authorization_pending -> tiếp tục đợi người dùng nhập mã
            }
        }
    }

    private void exchangeXboxLiveToken(String msAccessToken) {
        try {
            // Với scope MBI_SSL, RpsTicket dùng tiền tố "t="
            JSONObject xblProps = new JSONObject();
            xblProps.put("AuthMethod", "RPS");
            xblProps.put("SiteName", "user.auth.xboxlive.com");
            xblProps.put("RpsTicket", "t=" + msAccessToken);

            JSONObject xblBody = new JSONObject();
            xblBody.put("Properties", xblProps);
            xblBody.put("RelyingParty", "http://auth.xboxlive.com");
            xblBody.put("TokenType", "JWT");

            JSONObject xblResp = postJson("https://user.auth.xboxlive.com/user/authenticate", xblBody.toString());
            String userToken = xblResp.getString("Token");

            JSONArray userTokens = new JSONArray();
            userTokens.put(userToken);

            JSONObject xstsProps = new JSONObject();
            xstsProps.put("SandboxId", "RETAIL");
            xstsProps.put("UserTokens", userTokens);

            JSONObject xstsBody = new JSONObject();
            xstsBody.put("Properties", xstsProps);
            xstsBody.put("RelyingParty", "http://xboxlive.com");
            xstsBody.put("TokenType", "JWT");

            JSONObject xstsResp = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsBody.toString());
            final String xstsToken = xstsResp.getString("Token");
            JSONObject xui = xstsResp.getJSONObject("DisplayClaims").getJSONArray("xui").getJSONObject(0);
            final String realGamertag = xui.optString("gtg", "XboxUser");
            final String realXuid = xui.optString("xid", "0");

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    accountManager.saveProfile(new AccountProfile(realGamertag, realXuid, "MICROSOFT", xstsToken, true));
                    Toast.makeText(LoginActivity.this, "Xin chào " + realGamertag + "!", Toast.LENGTH_LONG).show();
                    finish();
                }
            });
        } catch (final Exception e) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    txtLoginStatus.setText("Lỗi Xbox Live: " + e.getMessage());
                }
            });
        }
    }

    private JSONObject postForm(String urlStr, String formBody) throws Exception {
        return sendPost(urlStr, formBody, "application/x-www-form-urlencoded", false);
    }

    private JSONObject postJson(String urlStr, String jsonBody) throws Exception {
        return sendPost(urlStr, jsonBody, "application/json", true);
    }

    private JSONObject sendPost(String urlStr, String body, String contentType, boolean addXblHeader) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", contentType);
        conn.setRequestProperty("Accept", "application/json");
        if (addXblHeader) conn.setRequestProperty("x-xbl-contract-version", "1");
        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        OutputStream os = null;
        try {
            os = conn.getOutputStream();
            os.write(body.getBytes(StandardCharsets.UTF_8));
        } finally {
            if (os != null) try { os.close(); } catch (Exception ignored) {}
        }

        int code = conn.getResponseCode();
        BufferedReader br = null;
        StringBuilder sb = new StringBuilder();
        try {
            br = new BufferedReader(new InputStreamReader(
                    code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream(),
                    StandardCharsets.UTF_8
            ));
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        } finally {
            if (br != null) try { br.close(); } catch (Exception ignored) {}
        }
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("HTTP " + code + ": " + sb.toString());
        }
        return new JSONObject(sb.toString());
    }
}
