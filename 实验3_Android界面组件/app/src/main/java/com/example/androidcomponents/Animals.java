package com.example.androidcomponents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Animals {
    static final String[] NAMES = {"Lion", "Tiger", "Monkey", "Dog", "Cat", "Elephant"};
    static final int[] IMAGES = {R.drawable.lion, R.drawable.tiger, R.drawable.monkey,
            R.drawable.dog, R.drawable.cat, R.drawable.elephant};

    static List<Map<String, Object>> rows() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) {
            Map<String, Object> row = new HashMap<>();
            row.put("name", NAMES[i]);
            row.put("image", IMAGES[i]);
            rows.add(row);
        }
        return rows;
    }
    private Animals() { }
}
