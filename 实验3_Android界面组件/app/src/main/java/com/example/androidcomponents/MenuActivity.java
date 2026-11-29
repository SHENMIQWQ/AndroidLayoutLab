package com.example.androidcomponents;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MenuActivity extends BaseActivity {
    private TextView sample;
    private int size = 16;
    private int color = Color.BLACK;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) { size = state.getInt("size", 16); color = state.getInt("color", Color.BLACK); }
        LinearLayout layout = column();
        explain(layout, "打开右上角菜单，修改下方文字的大小和颜色，或点击普通菜单项显示 Toast。");
        sample = new TextView(this);
        sample.setText("用于测试的内容\nHello, Android Menu!");
        sample.setTextSize(size);
        sample.setTextColor(color);
        layout.addView(sample);
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.text_options, menu);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.font_small) size = 10;
        else if (id == R.id.font_medium) size = 16;
        else if (id == R.id.font_large) size = 20;
        else if (id == R.id.color_red) color = Color.RED;
        else if (id == R.id.color_black) color = Color.BLACK;
        else if (id == R.id.ordinary) Toast.makeText(this, "你点击了普通菜单项", Toast.LENGTH_SHORT).show();
        else return super.onOptionsItemSelected(item);
        sample.setTextSize(size);
        sample.setTextColor(color);
        return true;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("size", size);
        out.putInt("color", color);
        super.onSaveInstanceState(out);
    }
}
