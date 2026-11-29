package com.example.android.notepad;

import android.app.Instrumentation;
import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import org.json.*;
import java.util.*;

/** No third-party test dependencies: run with adb shell am instrument -w ... */
public class NotePadInstrumentation extends Instrumentation {
    private Bundle args;
    private int checks;
    @Override public void onCreate(Bundle arguments){args=arguments;start();}
    private void check(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
    @Override public void onStart(){Bundle result=new Bundle();NoteRepository repo=new NoteRepository(getTargetContext());
        try{
            if(args!=null&&"true".equals(args.getString("seed"))){seed(repo);result.putString("stream","Demo notes ready\n");finish(Activity.RESULT_OK,result);return;}
            String prefix="__TEST_"+System.nanoTime();
            NoteRepository.Note a=new NoteRepository.Note();a.title=prefix+" Kotlin";a.body="正文独有词：SQLite 100% _ '";a.category="学习";a.todo=true;repo.save(a);
            check(a.id>0&&a.created>0&&a.modified>=a.created,"create timestamps");
            check(repo.list("SQLite","全部",false,0).stream().anyMatch(n->n.id==a.id),"body search");
            check(repo.list(prefix.toLowerCase(),"全部",false,0).size()==1,"case insensitive title search");
            check(repo.list("100% _ '","全部",false,0).stream().anyMatch(n->n.id==a.id),"literal wildcard and quote search");
            check(repo.list(prefix,"工作",false,0).isEmpty(),"category filter");
            check(repo.list(prefix,"学习",true,0).size()==1,"combined filters");
            long created=a.created, modified=a.modified;Thread.sleep(5);a.body="更新后的正文";a.done=true;repo.save(a);
            NoteRepository.Note loaded=repo.list(prefix,"全部",false,0).get(0);
            check(loaded.created==created&&loaded.modified>modified&&loaded.done,"edit preserves creation time and saves completion");
            NoteRepository.Note b=new NoteRepository.Note();b.title=prefix+" B";b.pinned=true;repo.save(b);
            check(repo.list(prefix,"全部",false,0).get(0).id==b.id,"pinned sort priority");
            b.pinned=false;repo.save(b);
            check(repo.list(prefix,"全部",false,1).get(0).id==a.id,"oldest first sort");
            check(repo.list(prefix,"全部",false,2).get(0).id==b.id,"title sort");
            JSONObject full=new JSONObject(repo.backup());JSONArray only=new JSONArray();
            for(int i=0;i<full.getJSONArray("notes").length();i++){JSONObject o=full.getJSONArray("notes").getJSONObject(i);if(o.getString("title").startsWith(prefix))only.put(o);}
            full.put("notes",only);check(repo.restore(full.toString())==2,"backup restore count");
            check(repo.list(prefix,"全部",false,0).size()==4,"append restore");
            JSONArray bad=new JSONArray(only.toString());bad.put(new JSONObject().put("title","bad"));full.put("notes",bad);
            try{repo.restore(full.toString());throw new AssertionError("invalid backup accepted");}catch(JSONException expected){}
            check(repo.list(prefix,"全部",false,0).size()==4,"invalid backup no partial insert");
            repo.moveToTrash(b);
            check(repo.list(prefix,"全部",false,0).size()==3
                    && repo.trash().stream().anyMatch(n -> n.id == b.id), "trash excludes note from search");
            repo.deletePermanently(b);
            check(repo.get(b.id) == null, "permanent deletion");
            // Exercise the v2 -> v3 migration against an actual SQLite database.
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER)");
                db.execSQL("INSERT INTO notes VALUES (1,'旧笔记','保留正文',123,456)");
                new NotePadProvider.DatabaseHelper(getTargetContext()).onUpgrade(db,2,4);
                try(Cursor c=db.rawQuery("SELECT title,note,created,category,todo,deleted_at,reminder_at,checklist FROM notes",null)){
                    check(c.moveToFirst()&&c.getString(0).equals("旧笔记")&&c.getString(1).equals("保留正文")&&c.getLong(2)==123&&c.getString(3).equals("生活")&&c.getInt(4)==0&&c.getLong(5)==0&&c.getLong(6)==0&&c.getString(7).equals("[]"),"non-destructive migration");
                }
            }
            a.pinned = true;
            a.done = false;
            a.reminderAt = System.currentTimeMillis() + 600_000;
            a.checklist.add(new NoteRepository.ChecklistItem("买牛奶", true));
            a.checklist.add(new NoteRepository.ChecklistItem("买面包", false));
            repo.save(a);
            check(repo.pendingReminders().stream().anyMatch(n -> n.id == a.id), "active reminder");
            repo.moveToTrash(a);
            repo.save(a);
            check(repo.get(a.id).deletedAt > 0 && repo.pendingReminders().stream().noneMatch(n -> n.id == a.id),
                    "trash cancels reminder and stale saves cannot revive the note");
            JSONObject v2 = new JSONObject(repo.backup());
            JSONArray fields = new JSONArray();
            for (int i = 0; i < v2.getJSONArray("notes").length(); i++) {
                JSONObject row = v2.getJSONArray("notes").getJSONObject(i);
                if (row.getString("title").equals(a.title) && row.getLong("deletedAt") > 0) fields.put(row);
            }
            v2.put("notes", fields);
            check(repo.restore(v2.toString()) == 1, "restore v2 backup");
            NoteRepository.Note restoredCopy = repo.trash().stream()
                    .filter(n -> n.id != a.id && n.title.equals(a.title)).findFirst().orElseThrow(AssertionError::new);
            check(restoredCopy.checklist.size() == 2 && restoredCopy.checklist.get(0).checked
                    && !restoredCopy.checklist.get(1).checked && restoredCopy.reminderAt == a.reminderAt,
                    "backup round-trips trash, reminders and checklist");
            repo.deletePermanently(restoredCopy);
            repo.restoreFromTrash(a);
            NoteRepository.Note restored = repo.get(a.id);
            check(restored.deletedAt == 0 && restored.pinned && restored.category.equals("学习")
                    && restored.checklist.get(0).text.equals("买牛奶")
                    && repo.pendingReminders().stream().anyMatch(n -> n.id == a.id),
                    "restore preserves note and reinstates still-future reminder");
            restored.done = true;
            repo.save(restored);
            check(repo.pendingReminders().stream().noneMatch(n -> n.id == a.id), "completed task cancels reminder");

            JSONObject legacy = new JSONObject().put("format", "notepad-backup").put("version", 1)
                    .put("notes", new JSONArray().put(new JSONObject().put("title", prefix + " Legacy")
                            .put("body", "").put("category", "生活").put("created", 100).put("modified", 100)
                            .put("todo", false).put("done", false).put("pinned", false)));
            check(repo.restore(legacy.toString()) == 1
                    && repo.list(prefix + " Legacy", "全部", false, 0).get(0).checklist.isEmpty(),
                    "legacy v1 backups still restore");
            String longBody = "一段不相关的内容。前面还有若干句不相关的文字，关键词位于正文的后半段。SQLite 100% _ '";
            CharSequence resultPreview = SearchPreview.format(longBody, "sqlite 100% _ '", 1, 2);
            android.text.Spanned spans = (android.text.Spanned) resultPreview;
            android.text.style.BackgroundColorSpan[] highlights = spans.getSpans(0, spans.length(),
                    android.text.style.BackgroundColorSpan.class);
            check(spans.toString().startsWith("…") && highlights.length == 1
                    && spans.subSequence(spans.getSpanStart(highlights[0]), spans.getSpanEnd(highlights[0]))
                    .toString().equals("SQLite 100% _ '"), "preview shows literal late match with highlight");
            for(NoteRepository.Note n:repo.list(prefix,"全部",false,0)) {
                repo.moveToTrash(n);
                repo.deletePermanently(n);
            }
            check(repo.list(prefix,"全部",false,0).isEmpty(),"cleanup");
            result.putString("stream","PASS: "+checks+" checks (CRUD, search/highlight, filters, sort, trash, checklist, reminders, backups, migration)\n");finish(Activity.RESULT_OK,result);
        }catch(Throwable e){result.putString("stream","FAIL: "+e+"\n"+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}
    }
    private void seed(NoteRepository repo){
        if(!repo.list("","全部",false,0).isEmpty())return;
        String[] titles={"把日子过成喜欢的样子","Android 学习手记","本周的小小计划","一闪而过的灵感"};
        String[] bodies={"周末去公园走走，带一本书，找个有阳光的角落。\n生活的美好，藏在这些小事里。","ContentProvider 负责统一数据访问，SQLite 保存笔记。\n今天终于理清了查询和数据迁移的过程。","整理书桌，读完一本书，再给自己做一顿晚餐。","做一个简单、安静的记事本，让每一个想法都有落脚的地方。"};
        for(int i=0;i<4;i++){NoteRepository.Note n=new NoteRepository.Note();n.title=titles[i];n.body=bodies[i];n.category=NoteRepository.CATEGORIES[i];n.todo=i==2;n.pinned=i==0;repo.save(n);}
    }
}
