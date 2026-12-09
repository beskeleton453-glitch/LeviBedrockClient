package com.leviclient.bedrock.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.leviclient.bedrock.R;
import com.leviclient.bedrock.manager.ScriptManager;
import com.leviclient.bedrock.model.ScriptItem;
import java.util.ArrayList;
import java.util.List;

public class ScriptsActivity extends Activity {

    private static final int REQ_IMPORT_SCRIPT = 2001;
    private ScriptManager scriptManager;
    private ListView lvScripts;
    private TextView txtStats;
    private EditText edtSearch;
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scripts);
        WindowInsetsHelper.apply(this);

        scriptManager = new ScriptManager(this);
        lvScripts = findViewById(R.id.lv_scripts_page);
        txtStats = findViewById(R.id.txt_scripts_stats);
        edtSearch = findViewById(R.id.edt_search_scripts);

        Button btnBack = findViewById(R.id.btn_scripts_back);
        Button btnGuide = findViewById(R.id.btn_scripts_guide);
        Button btnImport = findViewById(R.id.btn_scripts_import);
        Button btnNew = findViewById(R.id.btn_scripts_new);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });

        btnGuide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(ScriptsActivity.this)
                        .setTitle("Hướng dẫn Script defineModule")
                        .setMessage("Hỗ trợ định dạng JavaScript chuẩn Bedrock Client:\n\n"
                                + "defineModule(\n"
                                + "  { name: \"Tên Module\", category: \"misc\" },\n"
                                + "  { mode: { type: \"enum\", values: [...], def: \"...\" } },\n"
                                + "  function (ctx) { ctx.onTick(function () { ... }); }\n"
                                + ");")
                        .setPositiveButton("Đã hiểu", null)
                        .show();
            }
        });

        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_IMPORT_SCRIPT);
            }
        });

        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCodeEditorDialog(null); }
        });

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s.toString().trim().toLowerCase();
                refreshList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        refreshList();
    }

    private void refreshList() {
        List<ScriptItem> all = scriptManager.getScripts();
        final List<ScriptItem> filtered = new ArrayList<ScriptItem>();
        int activeCount = 0;
        for (ScriptItem item : all) {
            if (item.isEnabled()) activeCount++;
            if (currentQuery.isEmpty() || item.getName().toLowerCase().contains(currentQuery)) filtered.add(item);
        }
        txtStats.setText(all.size() + " scripts • " + all.size() + " modules • " + activeCount + " enabled");

        final LayoutInflater inf = LayoutInflater.from(this);
        lvScripts.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int position) { return filtered.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override
            public View getView(int position, View view, ViewGroup parent) {
                if (view == null) view = inf.inflate(R.layout.item_script_card, parent, false);
                final ScriptItem item = filtered.get(position);

                TextView txtName = view.findViewById(R.id.txt_card_script_name);
                TextView txtBadge = view.findViewById(R.id.txt_card_script_badge);
                TextView txtMeta = view.findViewById(R.id.txt_card_script_meta);
                TextView txtCat = view.findViewById(R.id.txt_card_script_cat);
                Switch sw = view.findViewById(R.id.switch_card_script);
                Button btnEdit = view.findViewById(R.id.btn_card_edit);
                Button btnCopy = view.findViewById(R.id.btn_card_copy);
                Button btnDelete = view.findViewById(R.id.btn_card_delete);

                txtName.setText(item.getName());
                txtBadge.setVisibility(item.isEnabled() ? View.VISIBLE : View.GONE);
                txtMeta.setText(item.getLineCount() + " lines • " + item.getCharCount() + " chars");
                txtCat.setText("ClickGUI Category: " + item.getCategory() + " | Opts: " + item.getOptionsJson());

                sw.setOnCheckedChangeListener(null);
                sw.setChecked(item.isEnabled());
                sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        scriptManager.toggleScript(item.getId(), isChecked);
                        refreshList();
                    }
                });

                btnEdit.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showCodeEditorDialog(item); }
                });
                btnCopy.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            scriptManager.duplicateScript(item.getId());
                            refreshList();
                        } catch (Exception ignored) {}
                    }
                });
                btnDelete.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        scriptManager.deleteScript(item.getId());
                        refreshList();
                    }
                });
                return view;
            }
        });
    }

    private void showCodeEditorDialog(final ScriptItem existing) {
        final EditText edtCode = new EditText(this);
        edtCode.setMinLines(10);
        edtCode.setMaxLines(18);
        edtCode.setTextSize(12f);
        edtCode.setTextColor(getResources().getColor(R.color.text_primary));
        edtCode.setBackgroundColor(getResources().getColor(R.color.bg_surface));
        edtCode.setPadding(24, 20, 24, 20);

        if (existing != null) {
            edtCode.setText(scriptManager.readScriptCode(existing.getFilePath()));
        } else {
            edtCode.setText("defineModule(\n"
                    + "  { name: \"New Module\", category: \"misc\" },\n"
                    + "  { range: { type: \"number\", name: \"Range\", def: 3, min: 1, max: 6 } },\n"
                    + "  function (ctx) {\n"
                    + "    ctx.onTick(function () {\n"
                    + "    });\n"
                    + "  }\n"
                    + ");");
        }

        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Tạo Script mới" : "Sửa Script: " + existing.getName())
                .setView(edtCode)
                .setPositiveButton("Lưu", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            String code = edtCode.getText().toString();
                            if (existing == null) scriptManager.createScriptFromText("Custom Script", code);
                            else scriptManager.updateScriptCode(existing.getId(), code);
                            refreshList();
                        } catch (Exception e) {
                            Toast.makeText(ScriptsActivity.this, "Lỗi lưu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT_SCRIPT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                ScriptItem item = scriptManager.importScriptFromUri(data.getData());
                refreshList();
                Toast.makeText(this, "Đã import: " + item.getName(), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Lỗi import: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }
}
