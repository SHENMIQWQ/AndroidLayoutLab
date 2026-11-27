package com.example.androidcomponents;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;

public class MainActivity extends BaseActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = column();
        explain(layout, "实验 03 / Android 界面组件\n选择一个示例开始操作。");
        open(layout, "1. SimpleAdapter 列表与通知", AnimalListActivity.class);
        open(layout, "2. 自定义 AlertDialog", DialogActivity.class);
        open(layout, "3. XML 字体菜单", MenuActivity.class);
        open(layout, "4. ActionMode 多选删除", ActionModeActivity.class);
        open(layout, "5. RecyclerView 动态列表", RecyclerActivity.class);
        ScrollView scroll = new ScrollView(this);
        setContentView(scroll);
        scroll.addView(layout);
    }

    private void open(LinearLayout parent, String label, Class<?> activity) {
        button(parent, label).setOnClickListener(v -> startActivity(new Intent(this, activity)));
    }
}
