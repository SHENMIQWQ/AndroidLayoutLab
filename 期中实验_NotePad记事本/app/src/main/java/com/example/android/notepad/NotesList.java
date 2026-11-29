package com.example.android.notepad;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Modern list/editor UI; persistence remains in the upstream SQLite ContentProvider. */
public class NotesList extends Activity {
    private NoteRepository repo;
    private LinearLayout root, cards, chips;
    private TextView count;
    private EditText search, title, body;
    private Spinner categorySpinner;
    private CheckBox todo, done, pinned;
    private NoteRepository.Note editing;
    private String query="", category="全部";
    private boolean tasks=false, dark=false, editor=false, dirty=false, binding=false;
    private int sort=0, bg, fg, muted, surface, accent, highlight, onHighlight;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable autoSave=()->persist(false);
    private String pendingExport;
    private final SimpleDateFormat date=new SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA);
    private android.content.SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state); repo=new NoteRepository(this); prefs=getSharedPreferences("settings",MODE_PRIVATE);
        dark=prefs.getBoolean("dark",false);sort=prefs.getInt("sort",0);
        if(state!=null) {query=state.getString("query","");category=state.getString("category","全部");tasks=state.getBoolean("tasks");}
        showList();
        if(state!=null)pendingExport=state.getString("pendingExport");
        if(state!=null && state.getBoolean("editor")) {
            NoteRepository.Note n=new NoteRepository.Note();n.id=state.getLong("id",-1);n.created=state.getLong("created");
            n.title=state.getString("title","");n.body=state.getString("body","");n.category=state.getString("noteCategory","生活");
            n.todo=state.getBoolean("todo");n.done=state.getBoolean("done");n.pinned=state.getBoolean("pinned");showEditor(n);
        }
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private void colors(){bg=Color.parseColor(dark?"#10150D":"#F5F9EF");fg=Color.parseColor(dark?"#F1F8E9":"#18220E");muted=Color.parseColor(dark?"#B4C2A6":"#58664A");surface=Color.parseColor(dark?"#1E2817":"#FFFFFF");accent=Color.parseColor(dark?"#B6FF00":"#426500");highlight=Color.parseColor("#B6FF00");onHighlight=Color.parseColor("#18220E");}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private TextView button(String s,Runnable action){TextView t=text(s,15,accent);t.setGravity(Gravity.CENTER);t.setPadding(dp(14),dp(12),dp(14),dp(12));t.setMinHeight(dp(48));t.setBackground(shape(surface,16));t.setOnClickListener(v->action.run());return t;}
    private void base(){colors();root=column();root.setBackgroundColor(bg);root.setPadding(dp(22),0,dp(22),0);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{root.setPadding(dp(22),insets.getSystemWindowInsetTop()+dp(12),dp(22),insets.getSystemWindowInsetBottom()+dp(12));return insets;});
        root.requestApplyInsets();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
    }
    private void space(LinearLayout l,int h){Space s=new Space(this);l.addView(s,new LinearLayout.LayoutParams(1,dp(h)));}
    private void showList(){editor=false;editing=null;base();
        LinearLayout heading=row();TextView brand=text("拾光笔记",30,fg);brand.setTypeface(null,Typeface.BOLD);heading.addView(brand,new LinearLayout.LayoutParams(0,dp(54),1));heading.addView(button("设置",this::settings));root.addView(heading);
        TextView subtitle=text("留住灵感，让每一天有迹可循。",13,muted);root.addView(subtitle);space(root,20);
        search=new EditText(this);search.setSingleLine(true);search.setTextSize(15);search.setTextColor(fg);search.setHintTextColor(muted);search.setHint("搜索标题或正文…");search.setContentDescription("搜索标题或正文");search.setPadding(dp(16),0,dp(16),0);search.setBackground(shape(surface,16));search.setText(query);root.addView(search,new LinearLayout.LayoutParams(-1,dp(52)));
        search.addTextChangedListener(watcher(()->{query=search.getText().toString();refresh();}));space(root,16);
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);chips=row();scroll.addView(chips);root.addView(scroll);renderChips();space(root,20);
        LinearLayout toolbar=row();count=text("",13,muted);toolbar.addView(count,new LinearLayout.LayoutParams(0,-2,1));toolbar.addView(button("排序 ↕",this::sortDialog));root.addView(toolbar);space(root,10);
        ScrollView list=new ScrollView(this);list.setFillViewport(true);cards=column();list.addView(cards);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        space(root,10);LinearLayout bottom=row();bottom.addView(button(tasks?"查看全部笔记":"查看待办",()->{tasks=!tasks;showList();}),new LinearLayout.LayoutParams(0,dp(52),1));TextView add=button("＋ 新建笔记",()->showEditor(new NoteRepository.Note()));add.setTextColor(onHighlight);add.setBackground(shape(highlight,18));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(52),1);ap.leftMargin=dp(10);bottom.addView(add,ap);root.addView(bottom);refresh();
    }
    private void renderChips(){chips.removeAllViews();ArrayList<String> all=new ArrayList<>();all.add("全部");Collections.addAll(all,NoteRepository.CATEGORIES);
        for(String c:all){TextView chip=button(c,()->{category=c;renderChips();refresh();});if(category.equals(c)){chip.setTextColor(onHighlight);chip.setBackground(shape(highlight,20));}LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(44));p.rightMargin=dp(8);chips.addView(chip,p);}}
    private void refresh(){if(cards==null||editor)return;cards.removeAllViews();List<NoteRepository.Note> notes=repo.list(query,category,tasks,sort);count.setText(getString(tasks?R.string.tasks_count:R.string.notes_count,notes.size()));
        if(notes.isEmpty()){LinearLayout empty=column();empty.setGravity(Gravity.CENTER);space(empty,55);empty.addView(text("✎",48,accent));space(empty,16);empty.addView(text(query.isEmpty()?"给今天留下一点记录":"没有找到匹配的笔记",19,fg));space(empty,10);empty.addView(text(query.isEmpty()?"点击「新建笔记」，开始你的第一篇。":"试试其他关键词，或切换分类。",13,muted));cards.addView(empty);return;}
        for(NoteRepository.Note n:notes){LinearLayout card=column();card.setPadding(dp(18),dp(16),dp(18),dp(14));card.setBackground(shape(surface,18));LinearLayout meta=row();TextView tag=text(n.category+(n.pinned?" · 置顶":""),12,accent);meta.addView(tag,new LinearLayout.LayoutParams(0,-2,1));if(n.todo){CheckBox check=new CheckBox(this);check.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));check.setText(n.done?"已完成":"待完成");check.setTextColor(muted);check.setTextSize(12);check.setChecked(n.done);check.setOnCheckedChangeListener((b,v)->{n.done=v;repo.save(n);refresh();});meta.addView(check);}card.addView(meta);space(card,8);TextView nt=text(n.title,20,fg);nt.setTypeface(null,Typeface.BOLD);nt.setMaxLines(2);nt.setEllipsize(TextUtils.TruncateAt.END);if(n.todo&&n.done)nt.setPaintFlags(nt.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);card.addView(nt);if(!n.body.isEmpty()){space(card,8);TextView preview=text(n.body.replace('\n',' '),14,muted);preview.setMaxLines(2);preview.setEllipsize(TextUtils.TruncateAt.END);card.addView(preview);}space(card,16);card.addView(text("修改于 "+date.format(new Date(n.modified)),12,muted));card.setContentDescription(n.title+"，修改于 "+date.format(new Date(n.modified)));card.setOnClickListener(v->showEditor(n));card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setItems(new String[]{n.pinned?"取消置顶":"置顶笔记","删除笔记"},(d,w)->{if(w==0){n.pinned=!n.pinned;repo.save(n);refresh();}else confirmDelete(n);}).show();return true;});cards.addView(card,new LinearLayout.LayoutParams(-1,-2));space(cards,12);}
    }
    private TextWatcher watcher(Runnable r){return new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){r.run();}public void afterTextChanged(Editable e){}};}
    private void showEditor(NoteRepository.Note note){editing=note;editor=true;dirty=false;binding=true;base();
        LinearLayout top=row();top.addView(button("‹ 返回",()->{if(persist(true))showList();}));TextView label=text(note.id<0?"新的记录":"编辑笔记",14,muted);label.setGravity(Gravity.CENTER);top.addView(label,new LinearLayout.LayoutParams(0,-2,1));top.addView(button("保存",()->{if(persist(true)){toast("笔记已保存");showList();}}));root.addView(top);space(root,20);
        ScrollView scroll=new ScrollView(this);LinearLayout content=column();scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content.addView(text("分类",12,muted));categorySpinner=new Spinner(this);categorySpinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,NoteRepository.CATEGORIES){
            @Override public View getView(int p,View v,android.view.ViewGroup parent){TextView t=text(getItem(p),16,fg);t.setPadding(dp(8),dp(10),dp(8),dp(10));return t;}
            @Override public View getDropDownView(int p,View v,android.view.ViewGroup parent){TextView t=text(getItem(p),16,fg);t.setPadding(dp(16),dp(14),dp(16),dp(14));t.setBackgroundColor(surface);return t;}
        };categorySpinner.setAdapter(adapter);categorySpinner.setSelection(Math.max(0,Arrays.asList(NoteRepository.CATEGORIES).indexOf(note.category)));content.addView(categorySpinner,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout flags=row();todo=new CheckBox(this);todo.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));todo.setText("待办");todo.setTextColor(fg);todo.setChecked(note.todo);done=new CheckBox(this);done.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));done.setText("已完成");done.setTextColor(fg);done.setChecked(note.done);done.setEnabled(note.todo);pinned=new CheckBox(this);pinned.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));pinned.setText("置顶");pinned.setTextColor(fg);pinned.setChecked(note.pinned);flags.addView(todo);flags.addView(done);flags.addView(pinned);content.addView(flags);space(content,14);
        title=new EditText(this);title.setTextSize(27);title.setTypeface(null,Typeface.BOLD);title.setTextColor(fg);title.setHintTextColor(muted);title.setHint("笔记标题");title.setText(note.title);title.setBackgroundColor(Color.TRANSPARENT);title.setMaxLines(4);content.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView time=text(note.created==0?"灵感从这里开始 · 自动保存":"创建于 "+date.format(new Date(note.created))+"\n修改于 "+date.format(new Date(note.modified)),12,muted);content.addView(time);space(content,18);
        body=new EditText(this);body.setGravity(Gravity.TOP);body.setTextSize(prefs.getInt("font",17));body.setTextColor(fg);body.setHintTextColor(muted);body.setHint("写下此刻的想法…");body.setText(note.body);body.setBackgroundColor(Color.TRANSPARENT);body.setMinLines(12);body.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);content.addView(body,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout actions=row();actions.addView(button("导出文本",()->{if(persist(true)){pendingExport=editing.title+"\n\n"+editing.body;createDocument("text/plain","笔记.txt",21);}}),new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(button("删除",()->confirmDelete(editing)),new LinearLayout.LayoutParams(0,dp(48),1));root.addView(actions);
        title.addTextChangedListener(watcher(this::changed));body.addTextChangedListener(watcher(this::changed));todo.setOnCheckedChangeListener((v,c)->{done.setEnabled(c);if(!c)done.setChecked(false);changed();});done.setOnCheckedChangeListener((v,c)->changed());pinned.setOnCheckedChangeListener((v,c)->changed());categorySpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int p,long id){if(!binding&&!editing.category.equals(NoteRepository.CATEGORIES[p]))changed();}public void onNothingSelected(AdapterView<?> a){}});binding=false;
    }
    private void changed(){if(binding)return;dirty=true;handler.removeCallbacks(autoSave);handler.postDelayed(autoSave,800);}
    private boolean persist(boolean explicit){handler.removeCallbacks(autoSave);if(!editor||editing==null)return true;
        String t=title.getText().toString().trim(), b=body.getText().toString();if(t.isEmpty()&&b.trim().isEmpty()){if(explicit)toast("写下标题或正文后再保存");return false;}
        if(!dirty&&editing.id>=0)return true;
        editing.title=t.isEmpty()?"未命名笔记":t;editing.body=b;editing.category=categorySpinner.getSelectedItem().toString();editing.todo=todo.isChecked();editing.done=editing.todo&&done.isChecked();editing.pinned=pinned.isChecked();repo.save(editing);dirty=false;return true;
    }
    private void confirmDelete(NoteRepository.Note n){new AlertDialog.Builder(this).setTitle("删除这篇笔记？").setMessage("删除后无法撤销，建议先导出重要内容。").setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{handler.removeCallbacks(autoSave);if(n.id>=0)repo.delete(n);showList();toast("笔记已删除");}).show();}
    private void sortDialog(){new AlertDialog.Builder(this).setTitle("笔记排序 · 置顶优先").setSingleChoiceItems(NoteRepository.SORTS,sort,(d,w)->{sort=w;prefs.edit().putInt("sort",sort).apply();refresh();d.dismiss();}).setNegativeButton("取消",null).show();}
    private void settings(){new AlertDialog.Builder(this).setTitle("偏好与数据").setItems(new String[]{dark?"切换浅色主题":"切换深色主题","编辑器字号","导出全部笔记备份","从备份恢复（追加）","关于拾光笔记"},(d,w)->{if(w==0){dark=!dark;prefs.edit().putBoolean("dark",dark).apply();showList();}if(w==1){new AlertDialog.Builder(this).setTitle("编辑器字号").setSingleChoiceItems(new String[]{"小 · 15","标准 · 17","大 · 21"},prefs.getInt("font",17)==15?0:prefs.getInt("font",17)==21?2:1,(a,b)->{prefs.edit().putInt("font",new int[]{15,17,21}[b]).apply();a.dismiss();}).show();}if(w==2){try{pendingExport=repo.backup();createDocument("application/json","NotePad备份.json",20);}catch(Exception e){toast("备份失败");}}if(w==3){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,22);}if(w==4)new AlertDialog.Builder(this).setTitle("拾光笔记 2.0").setMessage("基于 AOSP / fjnu-cse NotePad 扩展。\n\n时间戳 · 全文搜索 · 分类 · 待办\n置顶排序 · 主题偏好 · 本地备份\n\n所有笔记保存在本机 SQLite 数据库。长按笔记可置顶或删除。").setPositiveButton("知道了",null).show();}).show();}
    private void createDocument(String mime,String name,int request){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,request);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        try{if(request==20||request==21){if(pendingExport==null)throw new IOException("导出内容已失效，请重试");try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IOException();out.write(pendingExport.getBytes(StandardCharsets.UTF_8));}toast("导出成功");pendingExport=null;}
            if(request==22){String json;try(InputStream in=getContentResolver().openInputStream(data.getData());ByteArrayOutputStream bytes=new ByteArrayOutputStream()){if(in==null)throw new IOException();byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>10*1024*1024)throw new IOException("备份文件超过 10MB");bytes.write(buffer,0,n);}json=bytes.toString("UTF-8");}final String backup=json;new AlertDialog.Builder(this).setTitle("恢复备份？").setMessage("备份中的笔记将追加到当前笔记中，现有笔记会保留。重复恢复会产生副本。").setNegativeButton("取消",null).setPositiveButton("恢复",(d,w)->{try{int n=repo.restore(backup);refresh();toast("已恢复 "+n+" 条笔记");}catch(Exception e){toast("恢复失败：备份格式无效");}}).show();}}
        catch(Exception e){toast("操作失败："+(e.getMessage()==null?"无法读写文件":e.getMessage()));}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){if(editor){if(title.getText().toString().trim().isEmpty()&&body.getText().toString().trim().isEmpty()){if(editing.id<0){handler.removeCallbacks(autoSave);showList();}else new AlertDialog.Builder(this).setTitle("放弃清空内容？").setMessage("已有笔记不能保存为空，返回将保留上次保存的内容。").setNegativeButton("继续编辑",null).setPositiveButton("返回",(d,w)->showList()).show();}else if(persist(true))showList();}else super.onBackPressed();}
    @Override protected void onPause(){super.onPause();if(editor&&dirty)persist(false);}
    @Override protected void onDestroy(){handler.removeCallbacks(autoSave);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle s){super.onSaveInstanceState(s);s.putString("pendingExport",pendingExport);s.putString("query",query);s.putString("category",category);s.putBoolean("tasks",tasks);s.putBoolean("editor",editor);if(editor){persist(false);s.putLong("id",editing.id);s.putLong("created",editing.created);s.putString("title",title.getText().toString());s.putString("body",body.getText().toString());s.putString("noteCategory",categorySpinner.getSelectedItem().toString());s.putBoolean("todo",todo.isChecked());s.putBoolean("done",done.isChecked());s.putBoolean("pinned",pinned.isChecked());}}
}
