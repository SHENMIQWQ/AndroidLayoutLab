package com.example.androidcomponents;

import android.app.Activity;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class BaseActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(!(this instanceof MainActivity));
    }

    protected int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    protected LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        setContentView(layout);
        return layout;
    }

    protected void explain(LinearLayout layout, String content) {
        TextView text = new TextView(this);
        text.setText(content);
        text.setTextSize(16);
        text.setPadding(0, dp(8), 0, dp(16));
        layout.addView(text);
    }

    protected Button button(LinearLayout layout, String label) {
        Button button = new Button(this);
        button.setText(label);
        layout.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
