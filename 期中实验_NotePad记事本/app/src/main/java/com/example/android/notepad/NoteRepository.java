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
    private final ContentResolver resolver;
    public NoteRepository(Context context) { resolver = context.getContentResolver(); }
    public static class Note {
        public long id = -1, created, modified;
        public String title = "", body = "", category = "生活";
        public boolean todo, done, pinned;
        ContentValues values() {
            ContentValues v = new ContentValues();
            v.put("title", title); v.put("note", body); v.put("category", category);
            v.put("created", created); v.put("modified", modified);
            v.put("todo", todo ? 1 : 0); v.put("done", done ? 1 : 0); v.put("pinned", pinned ? 1 : 0);
            return v;
        }
    }
    public List<Note> list(String query, String category, boolean tasks, int sort) {
        String where = "1=1";
        ArrayList<String> args = new ArrayList<>();
        if (!query.isEmpty()) {
            where += " AND (instr(lower(title), lower(?)) > 0 OR instr(lower(note), lower(?)) > 0)";
            args.add(query); args.add(query);
        }
        if (!category.equals("全部")) { where += " AND category=?"; args.add(category); }
        if (tasks) where += " AND todo=1";
        String order = sort == 1 ? "created ASC" : sort == 2 ? "title COLLATE LOCALIZED ASC" : "modified DESC";
        ArrayList<Note> notes = new ArrayList<>();
        try (Cursor c = resolver.query(NotePad.Notes.CONTENT_URI, null, where,
                args.toArray(new String[0]), "pinned DESC, " + order + ", _id DESC")) {
            if (c != null) while (c.moveToNext()) {
                Note n = new Note();
                n.id=c.getLong(c.getColumnIndexOrThrow("_id"));
                n.title=c.getString(c.getColumnIndexOrThrow("title"));
                n.body=c.getString(c.getColumnIndexOrThrow("note"));
                n.category=c.getString(c.getColumnIndexOrThrow("category"));
                n.created=c.getLong(c.getColumnIndexOrThrow("created"));
                n.modified=c.getLong(c.getColumnIndexOrThrow("modified"));
                n.todo=c.getInt(c.getColumnIndexOrThrow("todo"))!=0;
                n.done=c.getInt(c.getColumnIndexOrThrow("done"))!=0;
                n.pinned=c.getInt(c.getColumnIndexOrThrow("pinned"))!=0;
                notes.add(n);
            }
        }
        return notes;
    }
    public void save(Note n) {
        long now=System.currentTimeMillis();
        if(n.created==0) n.created=now;
        n.modified=now;
        if(n.id<0) n.id=ContentUris.parseId(resolver.insert(NotePad.Notes.CONTENT_URI,n.values()));
        else resolver.update(ContentUris.withAppendedId(NotePad.Notes.CONTENT_URI,n.id),n.values(),null,null);
    }
    public void delete(Note n) { resolver.delete(ContentUris.withAppendedId(NotePad.Notes.CONTENT_URI,n.id),null,null); }
    public String backup() throws JSONException {
        JSONArray array=new JSONArray();
        for(Note n:list("","全部",false,0)) {
            JSONObject o=new JSONObject();
            o.put("title",n.title);o.put("body",n.body);o.put("category",n.category);
            o.put("created",n.created);o.put("modified",n.modified);
            o.put("todo",n.todo);o.put("done",n.done);o.put("pinned",n.pinned);array.put(o);
        }
        return new JSONObject().put("format","notepad-backup").put("version",1).put("notes",array).toString(2);
    }
    public int restore(String json) throws JSONException {
        JSONObject root=new JSONObject(json);
        if(!"notepad-backup".equals(root.getString("format")) || root.getInt("version")!=1) throw new JSONException("不支持的备份格式");
        JSONArray array=root.getJSONArray("notes");
        if(array.length()>10000) throw new JSONException("备份条目过多");
        // Validate every row before writing; provider applies the entire batch in one transaction.
        ArrayList<ContentProviderOperation> ops=new ArrayList<>();
        for(int i=0;i<array.length();i++) {
            JSONObject o=array.getJSONObject(i); Note n=new Note();
            n.title=o.getString("title");n.body=o.getString("body");n.category=o.getString("category");
            n.created=o.getLong("created");n.modified=o.getLong("modified");
            n.todo=o.getBoolean("todo");n.done=o.getBoolean("done");n.pinned=o.getBoolean("pinned");
            if(!Arrays.asList(CATEGORIES).contains(n.category)||n.created<0||n.modified<0) throw new JSONException("备份数据无效");
            ops.add(ContentProviderOperation.newInsert(NotePad.Notes.CONTENT_URI).withValues(n.values()).build());
        }
        try { resolver.applyBatch(NotePad.AUTHORITY,ops); }
        catch(Exception e) { throw new JSONException("恢复失败："+e.getMessage()); }
        return array.length();
    }
}
