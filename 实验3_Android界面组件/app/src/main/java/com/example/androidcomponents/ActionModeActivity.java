package com.example.androidcomponents;

import android.os.Bundle;
import android.util.SparseBooleanArray;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.AbsListView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SimpleAdapter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ActionModeActivity extends BaseActivity {
    private final List<Map<String, Object>> rows = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ArrayList<String> saved = state == null ? null : state.getStringArrayList("remaining");
        for (Map<String, Object> row : Animals.rows()) {
            if (saved == null || saved.contains((String) row.get("name"))) rows.add(row);
        }
        LinearLayout layout = column();
        explain(layout, "长按列表进入 ActionMode，点击其他条目多选，使用顶部删除按钮移除所选项。");
        ListView list = new ListView(this);
        SimpleAdapter adapter = new SimpleAdapter(this, rows, R.layout.animal_row,
                new String[]{"name", "image"}, new int[]{R.id.animal_name, R.id.animal_image});
        list.setAdapter(adapter);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE_MODAL);
        list.setMultiChoiceModeListener(new AbsListView.MultiChoiceModeListener() {
            @Override public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                getMenuInflater().inflate(R.menu.context_actions, menu);
                return true;
            }
            @Override public void onItemCheckedStateChanged(ActionMode mode, int position, long id, boolean checked) {
                mode.setTitle("已选择 " + list.getCheckedItemCount() + " 项");
            }
            @Override public boolean onPrepareActionMode(ActionMode mode, Menu menu) { return false; }
            @Override public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                if (item.getItemId() != R.id.delete_selected) return false;
                SparseBooleanArray checked = list.getCheckedItemPositions();
                for (int i = rows.size() - 1; i >= 0; i--) if (checked.get(i)) rows.remove(i);
                mode.finish();
                adapter.notifyDataSetChanged();
                return true;
            }
            @Override public void onDestroyActionMode(ActionMode mode) { list.clearChoices(); }
        });
        layout.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        ArrayList<String> names = new ArrayList<>();
        for (Map<String, Object> row : rows) names.add((String) row.get("name"));
        out.putStringArrayList("remaining", names);
        super.onSaveInstanceState(out);
    }
}
