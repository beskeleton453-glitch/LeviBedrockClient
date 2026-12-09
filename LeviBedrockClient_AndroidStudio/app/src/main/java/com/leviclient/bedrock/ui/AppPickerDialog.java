package com.leviclient.bedrock.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import com.leviclient.bedrock.R;
import com.leviclient.bedrock.manager.GameAppManager;
import java.util.List;

public class AppPickerDialog {

    public interface OnAppSelectedListener {
        void onAppSelected(GameAppManager.AppInfoItem app);
    }

    public static void show(Context context, final OnAppSelectedListener listener) {
        final List<GameAppManager.AppInfoItem> apps = GameAppManager.getLaunchableApps(context);
        ListView listView = new ListView(context);
        listView.setBackgroundColor(context.getResources().getColor(R.color.bg_surface));

        final LayoutInflater inflater = LayoutInflater.from(context);
        listView.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public Object getItem(int position) { return apps.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                if (convertView == null) convertView = inflater.inflate(R.layout.item_app, parent, false);
                GameAppManager.AppInfoItem item = apps.get(position);
                ImageView icon = convertView.findViewById(R.id.img_app_icon);
                TextView name = convertView.findViewById(R.id.txt_app_name);
                TextView pkg = convertView.findViewById(R.id.txt_app_pkg);

                icon.setImageDrawable(item.icon);
                name.setText(item.isRecommendedMinecraft ? "[Bedrock] " + item.appName : item.appName);
                pkg.setText(item.packageName);
                return convertView;
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle("Chọn App Game trên điện thoại")
                .setView(listView)
                .setNegativeButton("Đóng", null)
                .create();

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                listener.onAppSelected(apps.get(position));
                dialog.dismiss();
            }
        });
        dialog.show();
    }
}
