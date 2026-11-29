package com.example.androidbasics;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private int clicks;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        clicks = state == null ? 0 : state.getInt("clicks");
        if (clicks > 0) updateResult();
        findViewById(R.id.greet).setOnClickListener(view -> {
            clicks++;
            updateResult();
            Toast.makeText(this, "Hello, Android!", Toast.LENGTH_SHORT).show();
        });
    }

    private void updateResult() {
        ((TextView) findViewById(R.id.result)).setText(getString(R.string.click_result, clicks));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("clicks", clicks);
        super.onSaveInstanceState(out);
    }
}
