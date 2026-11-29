package com.example.androidcomponents;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SimpleAdapter;
import android.widget.Toast;

public class AnimalListActivity extends BaseActivity {
    private static final String CHANNEL = "animal_selection";
    private String pendingName;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) pendingName = state.getString("pendingName");
        LinearLayout layout = column();
        explain(layout, "点击动物：显示 Toast 并发送通知。Android 13 及以上首次发送时需允许通知权限。");
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.setAdapter(new SimpleAdapter(this, Animals.rows(), R.layout.animal_row,
                new String[]{"name", "image"}, new int[]{R.id.animal_name, R.id.animal_image}));
        layout.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        list.setOnItemClickListener((parent, view, position, id) -> {
            pendingName = Animals.NAMES[position];
            Toast.makeText(this, pendingName, Toast.LENGTH_SHORT).show();
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            } else sendNotification(pendingName);
        });
    }

    private void sendNotification(String name) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(new NotificationChannel(CHANNEL, "动物选择", NotificationManager.IMPORTANCE_DEFAULT));
        if (!manager.areNotificationsEnabled()) {
            Toast.makeText(this, "通知未开启，可在系统设置中允许；列表功能仍可使用。", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(this, AnimalListActivity.class);
        PendingIntent open = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        manager.notify(1, builder.setSmallIcon(R.drawable.ic_animal).setContentTitle(name)
                .setContentText("你选择了 " + name + "，点击返回动物列表。")
                .setContentIntent(open).setAutoCancel(true).build());
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 1 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED && pendingName != null) sendNotification(pendingName);
        else if (request == 1) Toast.makeText(this, "未获得通知权限，Toast 和列表仍可使用。", Toast.LENGTH_LONG).show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("pendingName", pendingName);
        super.onSaveInstanceState(out);
    }
}
