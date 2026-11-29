package com.example.android.notepad;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Uses the same ASCII case matching as SQLite's built-in lower() function. */
final class SearchPreview {
    private SearchPreview() {}

    static CharSequence format(String text, String query, int background, int foreground) {
        if (query.isEmpty()) return oneLine(text);
        Matcher matches = Pattern.compile(query, Pattern.LITERAL | Pattern.CASE_INSENSITIVE).matcher(text);
        if (!matches.find()) return oneLine(text);

        int first = matches.start();
        int start = text.offsetByCodePoints(first, -Math.min(12, text.codePointCount(0, first)));
        int end = text.offsetByCodePoints(matches.end(),
                Math.min(42, text.codePointCount(matches.end(), text.length())));
        String prefix = start == 0 ? "" : "…";
        SpannableString preview = new SpannableString(
                prefix + oneLine(text.substring(start, end)) + (end == text.length() ? "" : "…"));
        do {
            if (matches.end() > end) break;
            int from = prefix.length() + matches.start() - start;
            int to = prefix.length() + matches.end() - start;
            preview.setSpan(new BackgroundColorSpan(background), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            preview.setSpan(new ForegroundColorSpan(foreground), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } while (matches.find());
        return preview;
    }

    private static String oneLine(String text) {
        return text.replace('\n', ' ').replace('\r', ' ');
    }
}
