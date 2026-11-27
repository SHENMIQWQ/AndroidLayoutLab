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
            repo.delete(b);check(repo.list(prefix,"全部",false,0).size()==3,"delete");
            // Exercise the v2 -> v3 migration against an actual SQLite database.
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER)");
                db.execSQL("INSERT INTO notes VALUES (1,'旧笔记','保留正文',123,456)");
                new NotePadProvider.DatabaseHelper(getTargetContext()).onUpgrade(db,2,3);
                try(Cursor c=db.rawQuery("SELECT title,note,created,category,todo FROM notes",null)){
                    check(c.moveToFirst()&&c.getString(0).equals("旧笔记")&&c.getString(1).equals("保留正文")&&c.getLong(2)==123&&c.getString(3).equals("生活")&&c.getInt(4)==0,"non-destructive migration");
                }
            }
            for(NoteRepository.Note n:repo.list(prefix,"全部",false,0))repo.delete(n);
            check(repo.list(prefix,"全部",false,0).isEmpty(),"cleanup");
            result.putString("stream","PASS: "+checks+" checks (CRUD, timestamps, literal search, filters, sort, backup/restore, migration)\n");finish(Activity.RESULT_OK,result);
        }catch(Throwable e){result.putString("stream","FAIL: "+e+"\n"+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}
    }
    private void seed(NoteRepository repo){
        if(!repo.list("","全部",false,0).isEmpty())return;
        String[] titles={"把日子过成喜欢的样子","Android 学习手记","本周的小小计划","一闪而过的灵感"};
        String[] bodies={"周末去公园走走，带一本书，找个有阳光的角落。\n生活的美好，藏在这些小事里。","ContentProvider 负责统一数据访问，SQLite 保存笔记。\n今天终于理清了查询和数据迁移的过程。","整理书桌，读完一本书，再给自己做一顿晚餐。","做一个简单、安静的记事本，让每一个想法都有落脚的地方。"};
        for(int i=0;i<4;i++){NoteRepository.Note n=new NoteRepository.Note();n.title=titles[i];n.body=bodies[i];n.category=NoteRepository.CATEGORIES[i];n.todo=i==2;n.pinned=i==0;repo.save(n);}
    }
}
