package com.leviclient.bedrock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.leviclient.bedrock.manager.AccountManager;
import com.leviclient.bedrock.manager.BackupManager;
import com.leviclient.bedrock.manager.GameAppManager;
import com.leviclient.bedrock.manager.ModuleManager;
import com.leviclient.bedrock.manager.PrefsManager;
import com.leviclient.bedrock.manager.ScriptManager;
import com.leviclient.bedrock.manager.ServerManager;
import com.leviclient.bedrock.model.AccountProfile;
import com.leviclient.bedrock.model.ClientModule;
import com.leviclient.bedrock.model.NetworkMode;
import com.leviclient.bedrock.model.ServerEntry;
import com.leviclient.bedrock.network.ServerPinger;
import com.leviclient.bedrock.network.UnifiedNetworkManager;
import com.leviclient.bedrock.overlay.FloatingMenuService;
import com.leviclient.bedrock.ui.AppPickerDialog;
import com.leviclient.bedrock.ui.WindowInsetsHelper;
import com.leviclient.bedrock.ui.LoginActivity;
import com.leviclient.bedrock.ui.ScriptsActivity;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_OVERLAY = 1001;
    private static final int REQ_EXPORT_BACKUP = 2001;
    private static final int REQ_IMPORT_BACKUP = 2002;

    private PrefsManager prefs;
    private AccountManager accountManager;
    private ServerManager serverManager;
    private ScriptManager scriptManager;
    private ModuleManager moduleManager;

    private TextView txtAccountStatus;
    private TextView txtSelectedApp;
    private TextView txtHeroStats;
    private TextView txtNetworkSummary;
    private TextView txtGameVersion;
    private TextView txtMainNetStatus;
    private TextView txtBackupStatus;
    private RadioGroup rgNetworkMode;
    private Switch switchFloatingPopup;

    private String currentModCat = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        WindowInsetsHelper.apply(this);
        if (BackupManager.tryAutoRestoreIfEmpty(this)) {
            Toast.makeText(this, "Đã tự động khôi phục dữ liệu từ Documents!", Toast.LENGTH_LONG).show();
        }

        prefs = new PrefsManager(this);
        accountManager = new AccountManager(this);
        serverManager = new ServerManager(this);
        scriptManager = new ScriptManager(this);
        moduleManager = new ModuleManager(this);

        initViews();
        switchMainTab(0);
        if (getIntent() != null && getIntent().getBooleanExtra("AUTO_REQUEST_VPN", false)) {
            UnifiedNetworkManager.requestVpnConsent(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDashboard();
    }

    private void initViews() {
        txtAccountStatus = findViewById(R.id.txt_account_status);
        txtSelectedApp = findViewById(R.id.txt_selected_app);
        txtHeroStats = findViewById(R.id.txt_hero_stats);
        txtNetworkSummary = findViewById(R.id.txt_network_summary);
        txtGameVersion = findViewById(R.id.txt_game_version);
        txtMainNetStatus = findViewById(R.id.txt_main_net_status);
        txtBackupStatus = findViewById(R.id.txt_backup_status);
        rgNetworkMode = findViewById(R.id.rg_network_mode);
        switchFloatingPopup = findViewById(R.id.switch_floating_popup);

        findViewById(R.id.nav_home).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMainTab(0); }
        });
        findViewById(R.id.nav_modules).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMainTab(1); }
        });
        findViewById(R.id.nav_scripts).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ScriptsActivity.class));
            }
        });
        findViewById(R.id.nav_servers).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMainTab(2); }
        });
        findViewById(R.id.nav_settings).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMainTab(3); }
        });

        rgNetworkMode.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                NetworkMode mode = NetworkMode.MITM_CLOUDBURST;
                if (checkedId == R.id.rb_vpn) mode = NetworkMode.VPN;
                else if (checkedId == R.id.rb_capture) mode = NetworkMode.CAPTURE;
                prefs.setNetworkMode(mode);
                txtNetworkSummary.setText(mode.getTitle() + " - " + mode.getDescription());
            }
        });

        findViewById(R.id.btn_net_start).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                NetworkMode mode = prefs.getNetworkMode();
                if (UnifiedNetworkManager.needsVpnConsent(MainActivity.this, mode)) {
                    UnifiedNetworkManager.requestVpnConsent(MainActivity.this);
                    return;
                }
                UnifiedNetworkManager.startNetwork(MainActivity.this, mode);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override public void run() { refreshDashboard(); }
                }, 500);
            }
        });

        findViewById(R.id.btn_net_stop).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UnifiedNetworkManager.stopAll(MainActivity.this);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override public void run() { refreshDashboard(); }
                }, 300);
            }
        });

        SeekBar seekAlpha = findViewById(R.id.seek_popup_alpha);
        final TextView txtAlpha = findViewById(R.id.txt_popup_alpha);
        Switch swHud = findViewById(R.id.switch_hud_enabled);
        seekAlpha.setProgress(prefs.getPopupAlphaPercent());
        txtAlpha.setText("Độ rõ Pop-up: " + prefs.getPopupAlphaPercent() + "%");
        seekAlpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int val = Math.max(55, progress);
                prefs.setPopupAlphaPercent(val);
                txtAlpha.setText("Độ rõ Pop-up: " + val + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        swHud.setChecked(prefs.isHudEnabled());
        swHud.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                prefs.setHudEnabled(isChecked);
            }
        });

        findViewById(R.id.btn_login_account).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, LoginActivity.class)); }
        });

        findViewById(R.id.btn_pick_game_app).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppPickerDialog.show(MainActivity.this, new AppPickerDialog.OnAppSelectedListener() {
                    @Override
                    public void onAppSelected(GameAppManager.AppInfoItem app) {
                        prefs.setTargetApp(app.packageName, app.appName);
                        refreshDashboard();
                    }
                });
            }
        });

        findViewById(R.id.btn_add_server_main).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddServerDialog(); }
        });
        findViewById(R.id.btn_ping_all_main).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadMainServers(true); }
        });

        findViewById(R.id.btn_launch_game).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launchClientFlow(); }
        });

        findViewById(R.id.btn_export_backup).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_TITLE, "LeviBedrock_Backup.json");
                startActivityForResult(i, REQ_EXPORT_BACKUP);
            }
        });

        findViewById(R.id.btn_import_backup).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                startActivityForResult(i, REQ_IMPORT_BACKUP);
            }
        });

        int[] catBtnIds = {R.id.mcat_all, R.id.mcat_combat, R.id.mcat_move, R.id.mcat_visual, R.id.mcat_player, R.id.mcat_world};
        final String[] catNames = {"All", "Combat", "Movement", "Visual", "Player", "World"};
        for (int i = 0; i < catBtnIds.length; i++) {
            final String cat = catNames[i];
            findViewById(catBtnIds[i]).setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    currentModCat = cat;
                    loadMainModules();
                }
            });
        }
    }

    private void switchMainTab(int tab) {
        findViewById(R.id.page_home).setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_modules).setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_servers).setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_settings).setVisibility(tab == 3 ? View.VISIBLE : View.GONE);

        int active = getResources().getColor(R.color.accent_purple_bright);
        int idle = getResources().getColor(R.color.text_secondary);
        ((Button) findViewById(R.id.nav_home)).setTextColor(tab == 0 ? active : idle);
        ((Button) findViewById(R.id.nav_modules)).setTextColor(tab == 1 ? active : idle);
        ((Button) findViewById(R.id.nav_servers)).setTextColor(tab == 2 ? active : idle);
        ((Button) findViewById(R.id.nav_settings)).setTextColor(tab == 3 ? active : idle);

        if (tab == 1) loadMainModules();
        else if (tab == 2) loadMainServers(false);
    }

    private void loadMainModules() {
        ListView lv = findViewById(R.id.lv_main_modules);
        final List<ClientModule> mods = moduleManager.getByCategory(currentModCat);
        final LayoutInflater inf = LayoutInflater.from(this);
        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return mods.size(); }
            @Override public Object getItem(int pos) { return mods.get(pos); }
            @Override public long getItemId(int pos) { return pos; }

            @Override
            public View getView(int pos, View view, ViewGroup parent) {
                if (view == null) view = inf.inflate(R.layout.item_module, parent, false);
                final ClientModule m = mods.get(pos);
                TextView name = view.findViewById(R.id.txt_mod_name);
                TextView desc = view.findViewById(R.id.txt_mod_desc);
                Switch sw = view.findViewById(R.id.switch_mod_enable);

                name.setText("[" + m.getCategory() + "] " + m.getName() + " (" + m.getModeValue() + ")");
                desc.setText(m.getDescription());
                sw.setOnCheckedChangeListener(null);
                sw.setChecked(m.isEnabled());
                sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        moduleManager.toggleModule(m.getId(), isChecked);
                        refreshDashboard();
                    }
                });
                return view;
            }
        });
    }

    private void loadMainServers(boolean pingNow) {
        ListView lv = findViewById(R.id.lv_main_servers);
        final List<ServerEntry> servers = serverManager.getServers();
        final LayoutInflater inf = LayoutInflater.from(this);
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return servers.size(); }
            @Override public Object getItem(int pos) { return servers.get(pos); }
            @Override public long getItemId(int pos) { return pos; }

            @Override
            public View getView(int pos, View view, ViewGroup parent) {
                if (view == null) view = inf.inflate(R.layout.item_server, parent, false);
                final ServerEntry entry = servers.get(pos);
                TextView name = view.findViewById(R.id.txt_srv_name);
                TextView detail = view.findViewById(R.id.txt_srv_detail);
                Button btn = view.findViewById(R.id.btn_srv_connect);
                boolean sel = entry.getId().equals(prefs.getActiveServerId());
                name.setText((sel ? "[Chọn] " : "") + entry.getName());
                detail.setText(entry.getHost() + ":" + entry.getPort() + " | " + entry.getLastPingStatus());
                btn.setText(sel ? "Ping" : "Chọn");
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        prefs.setActiveServerId(entry.getId());
                        entry.setLastPingStatus("Đang ping...");
                        notifyDataSetChanged();
                        ServerPinger.pingAsync(entry.getHost(), entry.getPort(), new ServerPinger.PingCallback() {
                            @Override
                            public void onResult(boolean online, int latencyMs, String motd) {
                                entry.setLastPingStatus(online ? latencyMs + "ms - " + motd : motd);
                                notifyDataSetChanged();
                            }
                        });
                    }
                });
                return view;
            }
        };
        lv.setAdapter(adapter);
        if (pingNow) {
            for (final ServerEntry entry : servers) {
                entry.setLastPingStatus("Đang ping...");
                ServerPinger.pingAsync(entry.getHost(), entry.getPort(), new ServerPinger.PingCallback() {
                    @Override
                    public void onResult(boolean online, int latencyMs, String motd) {
                        entry.setLastPingStatus(online ? latencyMs + "ms - " + motd : motd);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
            adapter.notifyDataSetChanged();
        }
    }

    private void refreshDashboard() {
        AccountProfile p = accountManager.getProfile();
        txtAccountStatus.setText(p.isLoggedIn()
                ? p.getGamertag() + " (" + p.getAccountType() + " | XUID: " + p.getXuid() + ")"
                : "Chưa đăng nhập tài khoản");
        String detectedVer = GameAppManager.getAppVersion(this, prefs.getTargetPackage());
        prefs.setMcVersion(detectedVer);
        txtSelectedApp.setText(prefs.getTargetAppName() + " (" + prefs.getTargetPackage() + ")");
        txtGameVersion.setText("v" + detectedVer);
        txtMainNetStatus.setText(UnifiedNetworkManager.getStatusText());
        txtMainNetStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UnifiedNetworkManager.copyProxyIpToClipboard(MainActivity.this);
            }
        });
        txtHeroStats.setText("Modules: " + moduleManager.getEnabledCount()
                + " | Scripts: " + scriptManager.getActiveCount()
                + " | " + prefs.getNetworkMode().getTitle());

        NetworkMode mode = prefs.getNetworkMode();
        RadioButton rbMitm = findViewById(R.id.rb_mitm);
        RadioButton rbCap = findViewById(R.id.rb_capture);
        RadioButton rbVpn = findViewById(R.id.rb_vpn);
        if (mode == NetworkMode.VPN) rbVpn.setChecked(true);
        else if (mode == NetworkMode.CAPTURE) rbCap.setChecked(true);
        else rbMitm.setChecked(true);
        txtNetworkSummary.setText(mode.getTitle() + " - " + mode.getDescription());

        // Bind Pop-up Switch cleanly
        switchFloatingPopup.setOnCheckedChangeListener(null);
        switchFloatingPopup.setChecked(FloatingMenuService.isRunning);
        switchFloatingPopup.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    ensureOverlayAndStart();
                } else {
                    stopService(new Intent(MainActivity.this, FloatingMenuService.class));
                    Toast.makeText(MainActivity.this, "Đã tắt Menu Pop-up nổi", Toast.LENGTH_SHORT).show();
                }
            }
        });

        BackupManager.saveAutoSnapshot(this);
    }

    private void showAddServerDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_server, null);
        final EditText edtName = view.findViewById(R.id.edt_srv_name);
        final EditText edtHost = view.findViewById(R.id.edt_srv_host);
        final EditText edtPort = view.findViewById(R.id.edt_srv_port);

        new AlertDialog.Builder(this)
                .setTitle("Thêm Server Bedrock")
                .setView(view)
                .setPositiveButton("Lưu", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = edtName.getText().toString().trim();
                        String host = edtHost.getText().toString().trim();
                        int port = 19132;
                        try { port = Integer.parseInt(edtPort.getText().toString().trim()); } catch (Exception ignored) {}
                        if (host.isEmpty()) return;
                        if (name.isEmpty()) name = host;
                        ServerEntry entry = new ServerEntry("srv_" + System.currentTimeMillis(), name, host, port, prefs.getMcVersion());
                        serverManager.addServer(entry);
                        prefs.setActiveServerId(entry.getId());
                        loadMainServers(true);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void ensureOverlayAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            switchFloatingPopup.setChecked(false);
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())), REQ_OVERLAY);
            Toast.makeText(this, "Vui lòng cấp quyền hiển thị trên ứng dụng khác", Toast.LENGTH_LONG).show();
            return;
        }
        startService(new Intent(this, FloatingMenuService.class));
        Toast.makeText(this, "Đã bật Menu Pop-up nổi!", Toast.LENGTH_SHORT).show();
    }

    private void launchClientFlow() {
        NetworkMode mode = prefs.getNetworkMode();
        if (UnifiedNetworkManager.needsVpnConsent(this, mode)) {
            UnifiedNetworkManager.requestVpnConsent(this);
            return;
        }
        UnifiedNetworkManager.startNetwork(this, mode);
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshDashboard();
            }
        }, 500);
        ensureOverlayAndStart();
        if (!GameAppManager.launchApp(this, prefs.getTargetPackage())) {
            Toast.makeText(this, "Chưa cài đặt game: " + prefs.getTargetPackage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == UnifiedNetworkManager.REQ_VPN_PERMISSION && resultCode == RESULT_OK) {
            launchClientFlow();
        } else if (requestCode == REQ_OVERLAY) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) {
                startService(new Intent(this, FloatingMenuService.class));
                refreshDashboard();
            }
        } else if (requestCode == REQ_EXPORT_BACKUP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                BackupManager.exportToUri(this, data.getData());
                txtBackupStatus.setText("Đã xuất sao lưu thành công!");
                Toast.makeText(this, "Đã xuất file sao lưu!", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                txtBackupStatus.setText("Lỗi xuất sao lưu: " + e.getMessage());
            }
        } else if (requestCode == REQ_IMPORT_BACKUP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                String msg = BackupManager.importFromUri(this, data.getData());
                txtBackupStatus.setText(msg);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                refreshDashboard();
            } catch (Exception e) {
                txtBackupStatus.setText("Lỗi khôi phục: " + e.getMessage());
            }
        }
    }
}
