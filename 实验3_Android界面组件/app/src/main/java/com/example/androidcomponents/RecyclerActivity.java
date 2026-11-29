package com.example.androidcomponents;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class RecyclerActivity extends BaseActivity {
    private int count = Animals.NAMES.length;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) count = state.getInt("count", count);
        LinearLayout layout = column();
        explain(layout, "点击条目显示名称；添加后立即插入新记录。动物按六种循环，可连续添加并滚动核对。");
        RecyclerView recycler = new RecyclerView(this);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        AnimalAdapter adapter = new AnimalAdapter();
        recycler.setAdapter(adapter);
        button(layout, "添加一条动物记录").setOnClickListener(v -> {
            int inserted = count++;
            adapter.notifyItemInserted(inserted);
            recycler.smoothScrollToPosition(inserted);
        });
        layout.addView(recycler, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private class AnimalAdapter extends RecyclerView.Adapter<AnimalHolder> {
        @Override public AnimalHolder onCreateViewHolder(ViewGroup parent, int type) {
            return new AnimalHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.animal_row, parent, false));
        }
        @Override public void onBindViewHolder(AnimalHolder holder, int position) {
            int animal = position % Animals.NAMES.length;
            holder.name.setText(Animals.NAMES[animal] + " · " + (position + 1));
            holder.image.setImageResource(Animals.IMAGES[animal]);
            holder.itemView.setOnClickListener(v -> {
                int current = holder.getBindingAdapterPosition();
                if (current != RecyclerView.NO_POSITION) Toast.makeText(RecyclerActivity.this,
                        Animals.NAMES[current % Animals.NAMES.length] + " · " + (current + 1), Toast.LENGTH_SHORT).show();
            });
        }
        @Override public int getItemCount() { return count; }
    }

    private static class AnimalHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final ImageView image;
        AnimalHolder(View view) {
            super(view);
            name = view.findViewById(R.id.animal_name);
            image = view.findViewById(R.id.animal_image);
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("count", count);
        super.onSaveInstanceState(out);
    }
}
