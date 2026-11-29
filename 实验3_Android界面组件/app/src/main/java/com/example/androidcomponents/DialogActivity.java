package com.example.androidcomponents;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

public class DialogActivity extends BaseActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = column();
        explain(layout, "用 XML 布局和 AlertDialog.Builder.setView() 创建自定义对话框。此示例仅演示表单交互。");
        button(layout, "打开登录对话框").setOnClickListener(v -> showDialog());
    }

    private void showDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_sign_in, null);
        EditText username = content.findViewById(R.id.username);
        EditText password = content.findViewById(R.id.password);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(content)
                .setNegativeButton("Cancel", null).setPositiveButton("Sign in", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = username.getText().toString().trim();
            if (name.isEmpty()) { username.setError("请输入用户名"); return; }
            if (password.length() == 0) { password.setError("请输入密码"); return; }
            Toast.makeText(this, "表单演示：你好，" + name, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }));
        dialog.show();
    }
}
