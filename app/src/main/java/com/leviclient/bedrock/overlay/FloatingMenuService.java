package com.leviclient.bedrock.overlay;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.leviclient.bedrock.MainActivity;
import com.leviclient.bedrock.R;
import com.leviclient.bedrock.manager.AccountManager;
import com.leviclient.bedrock.manager.GameAppManager;
import com.leviclient.bedrock.manager.ModuleManager;
import com.leviclient.bedrock.manager.PrefsManager;
import com.leviclient.bedrock.manager.ScriptManager;
import com.leviclient.bedrock.manager.ServerManager;
import com.leviclient.bedrock.model.AccountProfile;
import com.leviclient.bedrock.model.ClientModule;
import com.leviclient.bedrock.model.NetworkMode;
import com.leviclient.bedrock.model.ScriptItem;
import com.leviclient.bedrock.model.ServerEntry;
import com.leviclient.bedrock.network.ServerPinger;
import com.leviclient.bedrock.network.UnifiedNetworkManager;
import com.leviclient.bedrock.ui.ScriptsActivity;
import java.util.List;

public class FloatingMenuService extends Service {

    public static final String ACTION_STOP = "com.leviclient.bedrock.STOP_OVERLAY";
    public static volatile boolean isRunning = false;

    private WindowManager windowManager;
    private View floatingBtnView;
    private View popupMenuView;
    private View hudView;
    private EspOverlayView espOverlayView;
    private final Handler espHandler = new Handler(Looper.getMainLooper());
    private WindowManager.LayoutParams btnParams;
    private WindowManager.LayoutParams menuParams;
    private WindowManager.LayoutParams hudParams;

    private PrefsManager prefs;
    private ServerManager serverManager;
    private ScriptManager scriptManager;
    private ModuleManager moduleManager;
    private AccountManager accountManager;

    private String currentSidebar = "Combat";

    @Override
    public void onCreate() {
        super.onCreate();
        isRunning = true;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = new PrefsManager(this);
        serverManager = new ServerManager(this);
        scriptManager = new ScriptManager(this);
        moduleManager = new ModuleManager(this);
        accountManager = new AccountManager(this);

        setupFloatingButton();
        setupEspOverlay();
        setupHudOverlay();
        setupPopupMenu();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private int getOverlayType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void setupFloatingButton() {
        floatingBtnView = LayoutInflater.from(this).inflate(R.layout.overlay_floating_button, null);
        btnParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        btnParams.gravity = Gravity.TOP | Gravity.START;
        btnParams.x = 24;
        btnParams.y = 220;

        View orb = floatingBtnView.findViewById(R.id.btn_floating_orb);
        orb.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            private long downTime;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = btnParams.x;
                        initialY = btnParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        downTime = System.currentTimeMillis();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        btnParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        btnParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(floatingBtnView, btnParams);
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (System.currentTimeMillis() - downTime < 200) {
                            togglePopupMenu();
                        }
                        return true;
                }
                return false;
            }
        });
        windowManager.addView(floatingBtnView, btnParams);
    }

    private void setupHudOverlay() {
        if (!prefs.isHudEnabled()) return;
        hudView = LayoutInflater.from(this).inflate(R.layout.overlay_hud, null);
        hudParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
        );
        hudParams.gravity = Gravity.TOP | Gravity.END;
        hudParams.x = 20;
        hudParams.y = 40;
        refreshHudText();
        windowManager.addView(hudView, hudParams);
    }

    private void setupEspOverlay() {
        espOverlayView = new EspOverlayView(this);
        WindowManager.LayoutParams espParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        windowManager.addView(espOverlayView, espParams);
        espHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isRunning || espOverlayView == null) return;
                boolean esp = false, tag = false, map = false;
                for (ClientModule m : moduleManager.getEnabledModules()) {
                    if ("mod_esp_player".equals(m.getId())) esp = true;
                    else if ("mod_nametags".equals(m.getId())) tag = true;
                    else if ("mod_minimap".equals(m.getId())) map = true;
                }
                espOverlayView.showEsp = esp;
                espOverlayView.showNameTag = tag;
                espOverlayView.showMinimap = map;
                espOverlayView.invalidate();
                espHandler.postDelayed(this, 60);
            }
        }, 100);
    }

    private void refreshHudText() {
        if (hudView == null) return;
        TextView txtHud = hudView.findViewById(R.id.txt_hud_overlay);
        AccountProfile p = accountManager.getProfile();
        String gameVer = GameAppManager.getAppVersion(this, prefs.getTargetPackage());
        StringBuilder sb = new StringBuilder();
        sb.append("LeviClient v").append(gameVer)
                .append(" | ").append(p.getGamertag())
                .append(" | Scripts: ").append(scriptManager.getActiveCount());
        List<ClientModule> enabled = moduleManager.getEnabledModules();
        for (ClientModule m : enabled) {
            if ("ArrayList".equals(m.getName()) || "Watermark".equals(m.getName())) continue;
            sb.append("\n> ").append(m.getName()).append(" [").append(m.getModeValue()).append("]");
        }
        txtHud.setText(sb.toString());
    }

    private void setupPopupMenu() {
        popupMenuView = LayoutInflater.from(this).inflate(R.layout.overlay_popup_menu, null);
        popupMenuView.setAlpha(prefs.getPopupAlphaPercent() / 100f);

        menuParams = new WindowManager.LayoutParams(
                (int) (getResources().getDisplayMetrics().widthPixels * 0.90f),
                WindowManager.LayoutParams.WRAP_CONTENT,
                getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        menuParams.gravity = Gravity.CENTER;

        popupMenuView.findViewById(R.id.btn_popup_close).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hidePopupMenu(); }
        });

        popupMenuView.findViewById(R.id.btn_popup_kill_overlay).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(FloatingMenuService.this, "Đã tắt Menu Pop-up nổi", Toast.LENGTH_SHORT).show();
                stopSelf();
            }
        });

        int[] sideIds = {
                R.id.side_combat, R.id.side_movement, R.id.side_visual, R.id.side_player,
                R.id.side_world, R.id.side_scripts, R.id.side_server, R.id.side_network
        };
        final String[] sideNames = {
                "Combat", "Movement", "Visual", "Player",
                "World", "Scripts", "Server", "Network"
        };

        for (int i = 0; i < sideIds.length; i++) {
            final String target = sideNames[i];
            popupMenuView.findViewById(sideIds[i]).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectSidebar(target);
                }
            });
        }

        popupMenuView.findViewById(R.id.btn_popup_open_launcher).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePopupMenu();
                Intent i = new Intent(FloatingMenuService.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        });

        popupMenuView.findViewById(R.id.btn_popup_launch_mc).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePopupMenu();
                if (!GameAppManager.launchApp(FloatingMenuService.this, prefs.getTargetPackage())) {
                    Toast.makeText(FloatingMenuService.this, "Không tìm thấy app game!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        refreshHeaderInfo();
        selectSidebar("Combat");
    }

    private void refreshHeaderInfo() {
        TextView txtHeader = popupMenuView.findViewById(R.id.txt_popup_header_info);
        AccountProfile profile = accountManager.getProfile();
        String gameVer = GameAppManager.getAppVersion(this, prefs.getTargetPackage());
        txtHeader.setText(profile.getGamertag()
                + " | v" + gameVer
                + " | Mods: " + moduleManager.getEnabledCount()
                + " | Scripts: " + scriptManager.getActiveCount());
        refreshHudText();
    }

    private void selectSidebar(String section) {
        currentSidebar = section;
        boolean isModuleCat = "Combat".equals(section) || "Movement".equals(section)
                || "Visual".equals(section) || "Player".equals(section) || "World".equals(section);

        popupMenuView.findViewById(R.id.section_popup_modules).setVisibility(isModuleCat ? View.VISIBLE : View.GONE);
        popupMenuView.findViewById(R.id.section_popup_script).setVisibility("Scripts".equals(section) ? View.VISIBLE : View.GONE);
        popupMenuView.findViewById(R.id.section_popup_server).setVisibility("Server".equals(section) ? View.VISIBLE : View.GONE);
        popupMenuView.findViewById(R.id.section_popup_network).setVisibility("Network".equals(section) ? View.VISIBLE : View.GONE);

        if (isModuleCat) renderModulesList(section);
        else if ("Scripts".equals(section)) bindScriptList();
        else if ("Server".equals(section)) bindServerList();
        else bindNetworkTab();
    }

    private void renderModulesList(String category) {
        ListView lv = popupMenuView.findViewById(R.id.lv_popup_modules);
        final List<ClientModule> modules = moduleManager.getByCategory(category);
        final LayoutInflater inf = LayoutInflater.from(this);

        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return modules.size(); }
            @Override public Object getItem(int pos) { return modules.get(pos); }
            @Override public long getItemId(int pos) { return pos; }

            @Override
            public View getView(int pos, View view, ViewGroup parent) {
                if (view == null) view = inf.inflate(R.layout.item_module, parent, false);
                final ClientModule mod = modules.get(pos);
                TextView txtName = view.findViewById(R.id.txt_mod_name);
                TextView txtDesc = view.findViewById(R.id.txt_mod_desc);
                Switch sw = view.findViewById(R.id.switch_mod_enable);

                txtName.setText(mod.getName() + " [" + mod.getModeValue() + "]");
                txtDesc.setText(mod.getDescription());
                sw.setOnCheckedChangeListener(null);
                sw.setChecked(mod.isEnabled());
                sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        mod.setEnabled(isChecked);
                        moduleManager.toggleModule(mod.getId(), isChecked);
                        refreshHeaderInfo();
                    }
                });
                return view;
            }
        });
    }

    private void bindServerList() {
        ListView lv = popupMenuView.findViewById(R.id.lv_popup_servers);
        Button btnPingAll = popupMenuView.findViewById(R.id.btn_popup_ping_all);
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
                TextView txtName = view.findViewById(R.id.txt_srv_name);
                TextView txtDetail = view.findViewById(R.id.txt_srv_detail);
                Button btnConnect = view.findViewById(R.id.btn_srv_connect);

                boolean isSelected = entry.getId().equals(prefs.getActiveServerId());
                txtName.setText((isSelected ? "[Chọn] " : "") + entry.getName());
                txtDetail.setText(entry.getHost() + ":" + entry.getPort() + " | " + entry.getLastPingStatus());

                btnConnect.setText(isSelected ? "Ping" : "Chọn");
                btnConnect.setOnClickListener(new View.OnClickListener() {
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

        btnPingAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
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
        });
    }

    private void bindScriptList() {
        ListView lv = popupMenuView.findViewById(R.id.lv_popup_scripts);
        popupMenuView.findViewById(R.id.btn_popup_upload_script).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePopupMenu();
                Intent i = new Intent(FloatingMenuService.this, ScriptsActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        });

        final List<ScriptItem> scripts = scriptManager.getScripts();
        final LayoutInflater inf = LayoutInflater.from(this);
        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return scripts.size(); }
            @Override public Object getItem(int pos) { return scripts.get(pos); }
            @Override public long getItemId(int pos) { return pos; }

            @Override
            public View getView(int pos, View view, ViewGroup parent) {
                if (view == null) view = inf.inflate(R.layout.item_script, parent, false);
                final ScriptItem item = scripts.get(pos);
                TextView txtName = view.findViewById(R.id.txt_script_name);
                TextView txtMeta = view.findViewById(R.id.txt_script_meta);
                Switch sw = view.findViewById(R.id.switch_script_enable);

                txtName.setText(item.getName());
                txtMeta.setText(item.getCategory() + " | " + item.getLineCount() + " lines");
                sw.setOnCheckedChangeListener(null);
                sw.setChecked(item.isEnabled());
                sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        item.setEnabled(isChecked);
                        scriptManager.toggleScript(item.getId(), isChecked);
                        refreshHeaderInfo();
                    }
                });
                return view;
            }
        });
    }

    private void bindNetworkTab() {
        final RadioGroup rg = popupMenuView.findViewById(R.id.rg_popup_network);
        RadioButton rbMitm = popupMenuView.findViewById(R.id.rb_popup_mitm);
        RadioButton rbCap = popupMenuView.findViewById(R.id.rb_popup_capture);
        RadioButton rbVpn = popupMenuView.findViewById(R.id.rb_popup_vpn);
        final TextView txtNetStatus = popupMenuView.findViewById(R.id.txt_popup_net_status);

        NetworkMode mode = prefs.getNetworkMode();
        if (mode == NetworkMode.VPN) rbVpn.setChecked(true);
        else if (mode == NetworkMode.CAPTURE) rbCap.setChecked(true);
        else rbMitm.setChecked(true);

        txtNetStatus.setText("Trạng thái: " + UnifiedNetworkManager.getStatusText());
        txtNetStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UnifiedNetworkManager.copyProxyIpToClipboard(FloatingMenuService.this);
            }
        });

        popupMenuView.findViewById(R.id.btn_popup_net_apply).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int id = rg.getCheckedRadioButtonId();
                NetworkMode chosen = NetworkMode.MITM_CLOUDBURST;
                if (id == R.id.rb_popup_vpn) chosen = NetworkMode.VPN;
                else if (id == R.id.rb_popup_capture) chosen = NetworkMode.CAPTURE;

                prefs.setNetworkMode(chosen);
                if (UnifiedNetworkManager.needsVpnConsent(FloatingMenuService.this, chosen)) {
                    hidePopupMenu();
                    Intent i = new Intent(FloatingMenuService.this, MainActivity.class);
                    i.putExtra("AUTO_REQUEST_VPN", true);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    Toast.makeText(FloatingMenuService.this, "Vui lòng bấm OK để cấp quyền VPN", Toast.LENGTH_LONG).show();
                } else {
                    txtNetStatus.setText("Trạng thái: Đang khởi động...");
                    UnifiedNetworkManager.startNetwork(FloatingMenuService.this, chosen);
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            refreshHeaderInfo();
                            txtNetStatus.setText("Trạng thái: " + UnifiedNetworkManager.getStatusText());
                        }
                    }, 500);
                }
            }
        });

        popupMenuView.findViewById(R.id.btn_popup_net_stop).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UnifiedNetworkManager.stopAll(FloatingMenuService.this);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        txtNetStatus.setText("Trạng thái: " + UnifiedNetworkManager.getStatusText());
                    }
                }, 300);
            }
        });
    }

    private void togglePopupMenu() {
        if (popupMenuView.getParent() == null) {
            refreshHeaderInfo();
            selectSidebar(currentSidebar);
            windowManager.addView(popupMenuView, menuParams);
        } else {
            hidePopupMenu();
        }
    }

    private void hidePopupMenu() {
        if (popupMenuView != null && popupMenuView.getParent() != null) {
            windowManager.removeView(popupMenuView);
        }
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        super.onDestroy();
        hidePopupMenu();
        if (floatingBtnView != null && floatingBtnView.getParent() != null) windowManager.removeView(floatingBtnView);
        if (hudView != null && hudView.getParent() != null) windowManager.removeView(hudView);
        if (espOverlayView != null && espOverlayView.getParent() != null) windowManager.removeView(espOverlayView);
        espHandler.removeCallbacksAndMessages(null);
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
