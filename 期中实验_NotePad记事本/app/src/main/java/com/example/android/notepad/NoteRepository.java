package com.example.android.notepad;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import org.json.*;
import java.util.*;

/** Repository over the original NotePad ContentProvider, shared by UI and tests. */
public final class NoteRepository {
    public static final String[] CATEGORIES = {"生活", "学习", "工作", "灵感"};
    public static final String[] SORTS = {"最近修改", "最早创建", "标题顺序"};
    private final Context context;
    private final ContentResolver resolver;
    public NoteRepository(Context context) {
        this.context = context.getApplicationContext();
        resolver = context.getContentResolver();
    }

    public static final class ChecklistItem {
        public final String text;
        public boolean checked;

        ChecklistItem(String text, boolean checked) {
            this.text = text;
            this.checked = checked;
        }
    }

    public static class Note {
        public long id = -1, created, modified, deletedAt, reminderAt;
        public String title = "", body = "", category = "生活";
        public boolean todo, done, pinned;
        public final List<ChecklistItem> checklist = new ArrayList<>();

        long activeReminder() {
            return todo && !done && deletedAt == 0 ? reminderAt : 0;
        }

        ContentValues values() {
            ContentValues v = new ContentValues();
            v.put("title", title); v.put("note", body); v.put("category", category);
            v.put("created", created); v.put("modified", modified);
            v.put("todo", todo ? 1 : 0); v.put("done", done ? 1 : 0); v.put("pinned", pinned ? 1 : 0);
            v.put("deleted_at", deletedAt);
            v.put("reminder_at", reminderAt);
            v.put("checklist", encodeChecklist(checklist).toString());
            return v;
        }
    }
    public List<Note> list(String query, String category, boolean tasks, int sort) {
        String where = "deleted_at=0";
        ArrayList<String> args = new ArrayList<>();
        if (!query.isEmpty()) {
            where += " AND (instr(lower(title), lower(?)) > 0 OR instr(lower(note), lower(?)) > 0)";
            args.add(query); args.add(query);
        }
        if (!category.equals("全部")) { where += " AND category=?"; args.add(category); }
        if (tasks) where += " AND todo=1";
        String order = sort == 1 ? "created ASC" : sort == 2 ? "title COLLATE LOCALIZED ASC" : "modified DESC";
        return query(where, args.toArray(new String[0]), "pinned DESC, " + order + ", _id DESC");
    }

    public List<Note> trash() {
        return query("deleted_at>0", null, "deleted_at DESC, _id DESC");
    }

    List<Note> pendingReminders() {
        return query("deleted_at=0 AND todo=1 AND done=0 AND reminder_at>?",
                new String[]{Long.toString(System.currentTimeMillis())}, "reminder_at ASC");
    }

    public Note get(long id) {
        try (Cursor cursor = resolver.query(noteUri(id), null, null, null, null)) {
            return cursor != null && cursor.moveToFirst() ? readNote(cursor) : null;
        }
    }

    private List<Note> query(String selection, String[] args, String order) {
        List<Note> notes = new ArrayList<>();
        try (Cursor cursor = resolver.query(NotePad.Notes.CONTENT_URI, null, selection, args, order)) {
            if (cursor != null) while (cursor.moveToNext()) notes.add(readNote(cursor));
        }
        return notes;
    }

    private static Note readNote(Cursor c) {
        Note note = new Note();
        note.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        note.title = c.getString(c.getColumnIndexOrThrow("title"));
        note.body = c.getString(c.getColumnIndexOrThrow("note"));
        note.category = c.getString(c.getColumnIndexOrThrow("category"));
        note.created = c.getLong(c.getColumnIndexOrThrow("created"));
        note.modified = c.getLong(c.getColumnIndexOrThrow("modified"));
        note.todo = c.getInt(c.getColumnIndexOrThrow("todo")) != 0;
        note.done = c.getInt(c.getColumnIndexOrThrow("done")) != 0;
        note.pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0;
        note.deletedAt = c.getLong(c.getColumnIndexOrThrow("deleted_at"));
        note.reminderAt = c.getLong(c.getColumnIndexOrThrow("reminder_at"));
        try {
            decodeChecklist(new JSONArray(c.getString(c.getColumnIndexOrThrow("checklist"))), note.checklist);
        } catch (JSONException invalid) {
            throw new IllegalStateException("Invalid stored checklist for note " + note.id, invalid);
        }
        return note;
    }

    static JSONArray encodeChecklist(List<ChecklistItem> items) {
        JSONArray array = new JSONArray();
        try {
            for (ChecklistItem item : items) {
                array.put(new JSONObject().put("text", item.text).put("checked", item.checked));
            }
        } catch (JSONException invalid) {
            throw new IllegalArgumentException("Invalid checklist", invalid);
        }
        return array;
    }

    static void decodeChecklist(JSONArray array, List<ChecklistItem> items) throws JSONException {
        List<ChecklistItem> decoded = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            String text = item.getString("text");
            if (text.trim().isEmpty()) throw new JSONException("清单项目不能为空");
            decoded.add(new ChecklistItem(text, item.getBoolean("checked")));
        }
        items.clear();
        items.addAll(decoded);
    }

    private static Uri noteUri(long id) {
        return ContentUris.withAppendedId(NotePad.Notes.CONTENT_URI, id);
    }
    public void save(Note n) {
        Note previous = n.id < 0 ? null : get(n.id);
        if (n.id >= 0 && (previous == null || previous.deletedAt != 0)) return;
        long now=System.currentTimeMillis();
        if(n.created==0) n.created=now;
        n.modified=now;
        if(n.id<0) n.id=ContentUris.parseId(resolver.insert(NotePad.Notes.CONTENT_URI,n.values()));
        else if (resolver.update(noteUri(n.id), n.values(), "deleted_at=0", null) == 0) return;
        if ((previous == null ? 0 : previous.activeReminder()) != n.activeReminder()) {
            NoteReminders.update(context, n);
        }
    }

    public void moveToTrash(Note note) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("deleted_at", now);
        if (resolver.update(noteUri(note.id), values, "deleted_at=0", null) > 0) {
            note.deletedAt = now;
            NoteReminders.update(context, note);
        }
    }

    public void restoreFromTrash(Note note) {
        ContentValues values = new ContentValues();
        values.put("deleted_at", 0);
        if (resolver.update(noteUri(note.id), values, "deleted_at>0", null) > 0) {
            note.deletedAt = 0;
            NoteReminders.update(context, note);
        }
    }

    public void deletePermanently(Note note) {
        if (resolver.delete(noteUri(note.id), "deleted_at>0", null) > 0) {
            NoteReminders.cancel(context, note.id);
        }
    }

    public String backup() throws JSONException {
        JSONArray array=new JSONArray();
        for(Note n:query(null, null, "_id ASC")) {
            JSONObject o=new JSONObject();
            o.put("title",n.title);o.put("body",n.body);o.put("category",n.category);
            o.put("created",n.created);o.put("modified",n.modified);
            o.put("todo",n.todo);o.put("done",n.done);o.put("pinned",n.pinned);
            o.put("deletedAt", n.deletedAt); o.put("reminderAt", n.reminderAt);
            o.put("checklist", encodeChecklist(n.checklist)); array.put(o);
        }
        return new JSONObject().put("format","notepad-backup").put("version",2).put("notes",array).toString(2);
    }
    public int restore(String json) throws JSONException {
        JSONObject root=new JSONObject(json);
        int version = root.getInt("version");
        if (!"notepad-backup".equals(root.getString("format")) || (version != 1 && version != 2)) {
            throw new JSONException("不支持的备份格式");
        }
        JSONArray array=root.getJSONArray("notes");
        if(array.length()>10000) throw new JSONException("备份条目过多");
        // Validate every row before writing; provider applies the entire batch in one transaction.
        ArrayList<ContentProviderOperation> ops=new ArrayList<>();
        List<Note> imported = new ArrayList<>();
        for(int i=0;i<array.length();i++) {
            JSONObject o=array.getJSONObject(i); Note n=new Note();
            n.title=o.getString("title");n.body=o.getString("body");n.category=o.getString("category");
            n.created=o.getLong("created");n.modified=o.getLong("modified");
            n.todo=o.getBoolean("todo");n.done=o.getBoolean("done");n.pinned=o.getBoolean("pinned");
            if (version == 2) {
                n.deletedAt = o.getLong("deletedAt");
                n.reminderAt = o.getLong("reminderAt");
                decodeChecklist(o.getJSONArray("checklist"), n.checklist);
            }
            if (!Arrays.asList(CATEGORIES).contains(n.category) || n.created < 0 || n.modified < 0
                    || n.deletedAt < 0 || n.reminderAt < 0) throw new JSONException("备份数据无效");
            ops.add(ContentProviderOperation.newInsert(NotePad.Notes.CONTENT_URI).withValues(n.values()).build());
            imported.add(n);
        }
        ContentProviderResult[] results;
        try { results = resolver.applyBatch(NotePad.AUTHORITY,ops); }
        catch(Exception e) { throw new JSONException("恢复失败："+e.getMessage()); }
        for (int i = 0; i < results.length; i++) {
            Note note = imported.get(i);
            if (note.activeReminder() > System.currentTimeMillis()) {
                note.id = ContentUris.parseId(results[i].uri);
                NoteReminders.schedule(context, note);
            }
        }
        return array.length();
    }
}
