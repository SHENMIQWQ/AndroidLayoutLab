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
    private static final int REMINDER_NOTIFICATION_REQUEST = 30;
    private static final int REMINDER_SETTINGS_REQUEST = 31;
    private NoteRepository repo;
    private LinearLayout root, cards, chips;
    private TextView count;
    private EditText search, title, body;
    private Spinner categorySpinner;
    private CheckBox todo, done, pinned;
    private LinearLayout checklistRows;
    private TextView checklistCount, reminderButton;
    private NoteRepository.Note editing;
    private String query="", category="全部";
    private boolean tasks=false, dark=false, editor=false, dirty=false, binding=false, recycling=false;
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
        if (state != null && state.getBoolean("recycling")) showTrash(); else showList();
        if(state!=null)pendingExport=state.getString("pendingExport");
        if(state!=null && state.getBoolean("editor")) {
            long id = state.getLong("id", -1);
            NoteRepository.Note n = id < 0 ? new NoteRepository.Note() : repo.get(id);
            if (n == null || n.deletedAt != 0) return;
            n.title=state.getString("title","");n.body=state.getString("body","");n.category=state.getString("noteCategory","生活");
            n.todo=state.getBoolean("todo");n.done=state.getBoolean("done");n.pinned=state.getBoolean("pinned");
            n.reminderAt = state.getLong("reminderAt");
            try {
                NoteRepository.decodeChecklist(new org.json.JSONArray(state.getString("checklist", "[]")), n.checklist);
            } catch (org.json.JSONException invalid) {
                android.util.Log.w("NotesList", "Could not restore draft checklist", invalid);
            }
            showEditor(n);
            dirty = state.getBoolean("dirty");
        } else if (state == null) openNotification(getIntent());
        NoteReminders.reschedule(this);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openNotification(intent);
    }

    private void openNotification(Intent intent) {
        if (!NoteReminders.OPEN_NOTE.equals(intent.getAction()) || intent.getData() == null
                || !NotePad.AUTHORITY.equals(intent.getData().getAuthority())) return;
        long id;
        try {
            id = ContentUris.parseId(intent.getData());
        } catch (NumberFormatException invalid) {
            return;
        }
        if (id <= 0) return;
        if (editor && editing.id == id) return;
        if (editor && dirty) persist(false);
        NoteRepository.Note note = repo.get(id);
        if (note == null || note.deletedAt != 0) {
            toast("这条笔记已移除");
            return;
        }
        showEditor(note);
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private void colors(){bg=Color.parseColor(dark?"#10150D":"#F5F9EF");fg=Color.parseColor(dark?"#F1F8E9":"#18220E");muted=Color.parseColor(dark?"#B4C2A6":"#58664A");surface=Color.parseColor(dark?"#1E2817":"#FFFFFF");accent=Color.parseColor(dark?"#B6FF00":"#426500");highlight=Color.parseColor("#B6FF00");onHighlight=Color.parseColor("#18220E");}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(CharSequence s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private TextView button(String s,Runnable action){TextView t=text(s,15,accent);t.setGravity(Gravity.CENTER);t.setPadding(dp(14),dp(12),dp(14),dp(12));t.setMinHeight(dp(48));t.setBackground(shape(surface,16));t.setOnClickListener(v->action.run());return t;}
    private void base(){colors();root=column();root.setBackgroundColor(bg);root.setPadding(dp(22),0,dp(22),0);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{root.setPadding(dp(22),insets.getSystemWindowInsetTop()+dp(12),dp(22),insets.getSystemWindowInsetBottom()+dp(12));return insets;});
        root.requestApplyInsets();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
    }
    private void space(LinearLayout l,int h){Space s=new Space(this);l.addView(s,new LinearLayout.LayoutParams(1,dp(h)));}
    private void showList(){editor=false;recycling=false;editing=null;base();
        LinearLayout heading=row();TextView brand=text("拾光笔记",30,fg);brand.setTypeface(null,Typeface.BOLD);heading.addView(brand,new LinearLayout.LayoutParams(0,dp(54),1));heading.addView(button("设置",this::settings));root.addView(heading);
        TextView subtitle=text("留住灵感，让每一天有迹可循。",13,muted);root.addView(subtitle);space(root,20);
        search=new EditText(this);search.setSingleLine(true);search.setTextSize(15);search.setTextColor(fg);search.setHintTextColor(muted);search.setHint("搜索标题或正文…");search.setContentDescription("搜索标题或正文");search.setPadding(dp(16),0,dp(16),0);search.setBackground(shape(surface,16));search.setText(query);root.addView(search,new LinearLayout.LayoutParams(-1,dp(52)));
        search.addTextChangedListener(watcher(()->{query=search.getText().toString();refresh();}));space(root,16);
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);chips=row();scroll.addView(chips);root.addView(scroll);renderChips();space(root,20);
        LinearLayout toolbar=row();count=text("",13,muted);toolbar.addView(count,new LinearLayout.LayoutParams(0,-2,1));toolbar.addView(button("回收站",this::showTrash));toolbar.addView(button("排序 ↕",this::sortDialog));root.addView(toolbar);space(root,10);
        ScrollView list=new ScrollView(this);list.setFillViewport(true);cards=column();list.addView(cards);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        space(root,10);LinearLayout bottom=row();bottom.addView(button(tasks?"查看全部笔记":"查看待办",()->{tasks=!tasks;showList();}),new LinearLayout.LayoutParams(0,dp(52),1));TextView add=button("＋ 新建笔记",()->showEditor(new NoteRepository.Note()));add.setTextColor(onHighlight);add.setBackground(shape(highlight,18));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(52),1);ap.leftMargin=dp(10);bottom.addView(add,ap);root.addView(bottom);refresh();
    }
    private void renderChips(){chips.removeAllViews();ArrayList<String> all=new ArrayList<>();all.add("全部");Collections.addAll(all,NoteRepository.CATEGORIES);
        for(String c:all){TextView chip=button(c,()->{category=c;renderChips();refresh();});if(category.equals(c)){chip.setTextColor(onHighlight);chip.setBackground(shape(highlight,20));}LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(44));p.rightMargin=dp(8);chips.addView(chip,p);}}
    private void refresh(){if(cards==null||editor||recycling)return;cards.removeAllViews();List<NoteRepository.Note> notes=repo.list(query,category,tasks,sort);count.setText(getString(tasks?R.string.tasks_count:R.string.notes_count,notes.size()));
        if(notes.isEmpty()){LinearLayout empty=column();empty.setGravity(Gravity.CENTER);space(empty,55);empty.addView(text("✎",48,accent));space(empty,16);empty.addView(text(query.isEmpty()?"给今天留下一点记录":"没有找到匹配的笔记",19,fg));space(empty,10);empty.addView(text(query.isEmpty()?"点击「新建笔记」，开始你的第一篇。":"试试其他关键词，或切换分类。",13,muted));cards.addView(empty);return;}
        for (NoteRepository.Note note : notes) {
            cards.addView(noteCard(note), new LinearLayout.LayoutParams(-1, -2));
            space(cards, 12);
        }
    }

    private LinearLayout noteCard(NoteRepository.Note note) {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(16), dp(18), dp(14));
        card.setBackground(shape(surface, 18));
        LinearLayout meta = row();
        meta.addView(text(note.category + (note.pinned ? " · 置顶" : ""), 12, accent),
                new LinearLayout.LayoutParams(0, -2, 1));
        if (note.todo) {
            CheckBox task = checkBox(note.done ? "已完成" : "待完成", note.done);
            task.setTextColor(muted);
            task.setTextSize(12);
            task.setOnCheckedChangeListener((view, checked) -> {
                note.done = checked;
                repo.save(note);
                refresh();
            });
            meta.addView(task);
        }
        card.addView(meta);
        space(card, 8);

        TextView heading = text(SearchPreview.format(note.title, query, highlight, onHighlight), 20, fg);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        if (note.todo && note.done) heading.setPaintFlags(heading.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        card.addView(heading);
        if (!note.body.isEmpty()) {
            space(card, 8);
            TextView preview = text(SearchPreview.format(note.body, query, highlight, onHighlight), 14, muted);
            preview.setMaxLines(2);
            preview.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(preview);
        }
        if (!note.checklist.isEmpty()) {
            space(card, 8);
            card.addView(text(checklistProgress(note), 13, accent));
        }
        if (note.activeReminder() > System.currentTimeMillis()) {
            space(card, 8);
            card.addView(text("提醒 " + date.format(new Date(note.reminderAt)), 13, accent));
        }
        space(card, 16);
        card.addView(text("修改于 " + date.format(new Date(note.modified)), 12, muted));
        card.setOnClickListener(view -> showEditor(note));
        card.setOnLongClickListener(view -> {
            new AlertDialog.Builder(this)
                    .setItems(new String[]{note.pinned ? "取消置顶" : "置顶笔记", "移入回收站"}, (dialog, which) -> {
                        if (which == 0) {
                            note.pinned = !note.pinned;
                            repo.save(note);
                            refresh();
                        } else confirmDelete(note);
                    }).show();
            return true;
        });
        return card;
    }

    private CheckBox checkBox(String label, boolean checked) {
        CheckBox check = new CheckBox(this);
        check.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));
        check.setText(label);
        check.setTextColor(fg);
        check.setChecked(checked);
        return check;
    }

    private void showTrash() {
        editor = false;
        recycling = true;
        editing = null;
        base();
        LinearLayout top = row();
        top.addView(button("‹ 返回", this::showList));
        TextView heading = text("回收站", 24, fg);
        heading.setGravity(Gravity.CENTER);
        top.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(top);
        space(root, 18);
        ScrollView scroll = new ScrollView(this);
        LinearLayout items = column();
        scroll.addView(items);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        List<NoteRepository.Note> deleted = repo.trash();
        if (deleted.isEmpty()) items.addView(text("回收站为空", 17, muted));
        for (NoteRepository.Note note : deleted) {
            LinearLayout card = column();
            card.setPadding(dp(18), dp(12), dp(18), dp(10));
            card.setBackground(shape(surface, 18));
            card.addView(text(note.title, 20, fg));
            card.addView(text(note.category + " · 删除于 " + date.format(new Date(note.deletedAt)), 12, muted));
            space(card, 8);
            LinearLayout actions = row();
            actions.addView(button("恢复", () -> {
                repo.restoreFromTrash(note);
                showTrash();
                toast("笔记已恢复");
            }), new LinearLayout.LayoutParams(0, -2, 1));
            actions.addView(button("永久删除", () -> confirmPermanentDelete(note)),
                    new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(actions);
            items.addView(card);
            space(items, 12);
        }
    }

    private void confirmPermanentDelete(NoteRepository.Note note) {
        new AlertDialog.Builder(this).setTitle("永久删除这篇笔记？").setMessage("永久删除后无法恢复。")
                .setNegativeButton("取消", null).setPositiveButton("永久删除", (dialog, which) -> {
                    repo.deletePermanently(note);
                    showTrash();
                }).show();
    }
    private TextWatcher watcher(Runnable r){return new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){r.run();}public void afterTextChanged(Editable e){}};}
    private void showEditor(NoteRepository.Note note){editing=note;editor=true;recycling=false;dirty=false;binding=true;base();
        LinearLayout top=row();top.addView(button("‹ 返回",()->{if(persist(true))showList();}));TextView label=text(note.id<0?"新的记录":"编辑笔记",14,muted);label.setGravity(Gravity.CENTER);top.addView(label,new LinearLayout.LayoutParams(0,-2,1));top.addView(button("保存",()->{if(persist(true)){toast("笔记已保存");showList();}}));root.addView(top);space(root,20);
        ScrollView scroll=new ScrollView(this);LinearLayout content=column();scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content.addView(text("分类",12,muted));categorySpinner=new Spinner(this);categorySpinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,NoteRepository.CATEGORIES){
            @Override public View getView(int p,View v,android.view.ViewGroup parent){TextView t=text(getItem(p),16,fg);t.setPadding(dp(8),dp(10),dp(8),dp(10));return t;}
            @Override public View getDropDownView(int p,View v,android.view.ViewGroup parent){TextView t=text(getItem(p),16,fg);t.setPadding(dp(16),dp(14),dp(16),dp(14));t.setBackgroundColor(surface);return t;}
        };categorySpinner.setAdapter(adapter);categorySpinner.setSelection(Math.max(0,Arrays.asList(NoteRepository.CATEGORIES).indexOf(note.category)));content.addView(categorySpinner,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout flags=row();todo=new CheckBox(this);todo.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));todo.setText("待办");todo.setTextColor(fg);todo.setChecked(note.todo);done=new CheckBox(this);done.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));done.setText("已完成");done.setTextColor(fg);done.setChecked(note.done);done.setEnabled(note.todo);pinned=new CheckBox(this);pinned.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));pinned.setText("置顶");pinned.setTextColor(fg);pinned.setChecked(note.pinned);flags.addView(todo);flags.addView(done);flags.addView(pinned);content.addView(flags);space(content,14);
        reminderButton = button("设置提醒", this::reminderOptions);
        content.addView(reminderButton, new LinearLayout.LayoutParams(-1, -2));
        updateReminderButton();
        title=new EditText(this);title.setTextSize(27);title.setTypeface(null,Typeface.BOLD);title.setTextColor(fg);title.setHintTextColor(muted);title.setHint("笔记标题");title.setText(note.title);title.setBackgroundColor(Color.TRANSPARENT);title.setMaxLines(4);content.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView time=text(note.created==0?"灵感从这里开始 · 自动保存":"创建于 "+date.format(new Date(note.created))+"\n修改于 "+date.format(new Date(note.modified)),12,muted);content.addView(time);space(content,18);
        body=new EditText(this);body.setGravity(Gravity.TOP);body.setTextSize(prefs.getInt("font",17));body.setTextColor(fg);body.setHintTextColor(muted);body.setHint("写下此刻的想法…");body.setText(note.body);body.setBackgroundColor(Color.TRANSPARENT);body.setMinLines(4);body.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);content.addView(body,new LinearLayout.LayoutParams(-1,-2));
        addChecklistEditor(content);
        LinearLayout actions=row();actions.addView(button("导出文本",()->{if(persist(true)){pendingExport=exportText(editing);createDocument("text/plain","笔记.txt",21);}}),new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(button("删除",()->confirmDelete(editing)),new LinearLayout.LayoutParams(0,dp(48),1));root.addView(actions);
        title.addTextChangedListener(watcher(this::changed));
        body.addTextChangedListener(watcher(this::changed));
        todo.setOnCheckedChangeListener((view, checked) -> {
            done.setEnabled(checked);
            if (!checked) done.setChecked(false);
            updateReminderButton();
            changed();
        });
        done.setOnCheckedChangeListener((view, checked) -> {
            updateReminderButton();
            changed();
        });
        pinned.setOnCheckedChangeListener((v,c)->changed());
        categorySpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int p,long id){if(!binding&&editing!=null&&!editing.category.equals(NoteRepository.CATEGORIES[p]))changed();}public void onNothingSelected(AdapterView<?> a){}});
        binding=false;
    }

    private String checklistProgress(NoteRepository.Note note) {
        int completed = 0;
        for (NoteRepository.ChecklistItem item : note.checklist) if (item.checked) completed++;
        return "清单 · 已完成 " + completed + "/" + note.checklist.size();
    }

    private void addChecklistEditor(LinearLayout content) {
        space(content, 12);
        LinearLayout heading = row();
        checklistCount = text("", 14, accent);
        heading.addView(checklistCount, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(button("＋ 添加清单项", () -> editChecklistItem(-1)));
        content.addView(heading);
        checklistRows = column();
        content.addView(checklistRows);
        renderChecklist();
    }

    private void renderChecklist() {
        checklistCount.setText(checklistProgress(editing));
        checklistRows.removeAllViews();
        for (int i = 0; i < editing.checklist.size(); i++) {
            int index = i;
            NoteRepository.ChecklistItem item = editing.checklist.get(i);
            LinearLayout line = row();
            CheckBox check = checkBox(item.text, item.checked);
            check.setOnCheckedChangeListener((view, checked) -> {
                item.checked = checked;
                checklistCount.setText(checklistProgress(editing));
                changed();
            });
            line.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
            TextView edit = button("编辑", () -> editChecklistItem(index));
            edit.setContentDescription("编辑清单项 " + item.text);
            line.addView(edit);
            checklistRows.addView(line);
        }
    }

    private void editChecklistItem(int index) {
        NoteRepository.ChecklistItem item = index < 0 ? null : editing.checklist.get(index);
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint("例如：购买牛奶");
        if (item != null) {
            field.setText(item.text);
            field.setSelection(field.length());
        }
        LinearLayout container = column();
        container.setPadding(dp(22), dp(8), dp(22), 0);
        container.addView(field);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(item == null ? "添加清单项" : "编辑清单项")
                .setView(container).setNegativeButton("取消", null)
                .setPositiveButton(item == null ? "添加" : "保存", null);
        if (item != null) builder.setNeutralButton("移除", (dialog, which) -> {
            editing.checklist.remove(index);
            renderChecklist();
            changed();
        });
        AlertDialog dialog = builder.create();
        field.requestFocus();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = field.getText().toString().trim();
            if (name.isEmpty()) {
                field.setError("请输入清单内容");
                return;
            }
            NoteRepository.ChecklistItem replacement =
                    new NoteRepository.ChecklistItem(name, item != null && item.checked);
            if (item == null) editing.checklist.add(replacement);
            else editing.checklist.set(index, replacement);
            renderChecklist();
            changed();
            dialog.dismiss();
        });
    }

    private String exportText(NoteRepository.Note note) {
        StringBuilder result = new StringBuilder(note.title).append("\n\n").append(note.body);
        if (!note.checklist.isEmpty()) {
            result.append("\n\n");
            for (NoteRepository.ChecklistItem item : note.checklist) {
                result.append(item.checked ? "- [x] " : "- [ ] ").append(item.text).append('\n');
            }
        }
        return result.toString();
    }

    private void updateReminderButton() {
        if (!todo.isChecked() || done.isChecked()) {
            reminderButton.setVisibility(View.GONE);
            return;
        }
        reminderButton.setVisibility(View.VISIBLE);
        long when = editing.reminderAt;
        if (when == 0) reminderButton.setText("设置提醒");
        else reminderButton.setText(getString(when > System.currentTimeMillis()
                ? R.string.reminder_due : R.string.reminder_past, date.format(new Date(when))));
    }

    private void reminderOptions() {
        List<String> choices = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        choices.add("1 分钟后");
        actions.add(() -> setReminder(System.currentTimeMillis() + 60_000));
        choices.add("选择日期和时间");
        actions.add(this::pickReminderDate);
        if (editing.reminderAt != 0) {
            choices.add("取消提醒");
            actions.add(() -> setReminder(0));
        }
        if (!NoteReminders.notificationsEnabled(this)) {
            choices.add("启用提醒通知");
            actions.add(this::requestReminderNotifications);
        }
        if (!NoteReminders.canScheduleExactly(this)) {
            choices.add("开启准时提醒");
            actions.add(this::requestExactAlarms);
        }
        new AlertDialog.Builder(this).setTitle("待办提醒")
                .setItems(choices.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton("关闭", null).show();
    }

    private void pickReminderDate() {
        Calendar selected = Calendar.getInstance();
        if (editing.reminderAt > System.currentTimeMillis()) selected.setTimeInMillis(editing.reminderAt);
        else selected.add(Calendar.MINUTE, 5);
        DatePickerDialog datePicker = new DatePickerDialog(this, (picker, year, month, day) -> {
            selected.set(year, month, day);
            new TimePickerDialog(this, (timePicker, hour, minute) -> {
                selected.set(Calendar.HOUR_OF_DAY, hour);
                selected.set(Calendar.MINUTE, minute);
                selected.set(Calendar.SECOND, 0);
                selected.set(Calendar.MILLISECOND, 0);
                long when = selected.getTimeInMillis();
                if (when <= System.currentTimeMillis()) {
                    toast("请选择将来的时间");
                    return;
                }
                setReminder(when);
            }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE),
                    android.text.format.DateFormat.is24HourFormat(this)).show();
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH));
        datePicker.getDatePicker().setMinDate(System.currentTimeMillis());
        datePicker.show();
    }

    private void setReminder(long when) {
        editing.reminderAt = when;
        updateReminderButton();
        changed();
        boolean saved = persist(false);
        if (when == 0) {
            toast("已取消提醒");
            return;
        }
        if (!saved) toast("写下标题、正文或清单后会保存提醒");
        else if (!NoteReminders.canScheduleExactly(this)) toast("已设置提醒，系统可能延后通知");
        else toast("提醒已设置");
        if (!NoteReminders.notificationsEnabled(this) && canRequestNotificationPermission()) {
            requestReminderNotifications();
        }
    }

    private boolean canRequestNotificationPermission() {
        return Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED
                && (!prefs.getBoolean("askedForNotifications", false)
                    || shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS));
    }

    private void requestReminderNotifications() {
        if (canRequestNotificationPermission()) {
            prefs.edit().putBoolean("askedForNotifications", true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                    REMINDER_NOTIFICATION_REQUEST);
            return;
        }
        Intent settings = Build.VERSION.SDK_INT >= 26
                ? new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
                : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", getPackageName(), null));
        openReminderSettings(settings);
    }

    private void requestExactAlarms() {
        if (Build.VERSION.SDK_INT >= 31) {
            openReminderSettings(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    android.net.Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private void openReminderSettings(Intent settings) {
        try {
            startActivityForResult(settings, REMINDER_SETTINGS_REQUEST);
        } catch (ActivityNotFoundException unavailable) {
            toast("请在系统设置中调整拾光笔记的权限");
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == REMINDER_NOTIFICATION_REQUEST && !NoteReminders.notificationsEnabled(this)) {
            toast("开启系统通知后才会收到待办提醒");
        }
    }
    private void changed(){if(binding)return;dirty=true;handler.removeCallbacks(autoSave);handler.postDelayed(autoSave,800);}
    private boolean persist(boolean explicit){handler.removeCallbacks(autoSave);if(!editor||editing==null)return true;
        String t=title.getText().toString().trim(), b=body.getText().toString();if(t.isEmpty()&&b.trim().isEmpty()&&editing.checklist.isEmpty()){if(explicit)toast("写下标题、正文或清单后再保存");return false;}
        if(!dirty&&editing.id>=0)return true;
        editing.title=t.isEmpty()?"未命名笔记":t;editing.body=b;editing.category=categorySpinner.getSelectedItem().toString();editing.todo=todo.isChecked();editing.done=editing.todo&&done.isChecked();editing.pinned=pinned.isChecked();repo.save(editing);dirty=false;return true;
    }
    private void confirmDelete(NoteRepository.Note note) {
        boolean unsaved = note.id < 0;
        new AlertDialog.Builder(this)
                .setTitle(unsaved ? "放弃这篇草稿？" : "移入回收站？")
                .setMessage(unsaved ? "尚未保存的草稿会被清除。" : "可以在回收站恢复这篇笔记。")
                .setNegativeButton("取消", null)
                .setPositiveButton(unsaved ? "放弃草稿" : "移入回收站", (dialog, which) -> {
                    handler.removeCallbacks(autoSave);
                    if (!unsaved) {
                        if (editor && editing == note && dirty) persist(false);
                        repo.moveToTrash(note);
                        toast("已移入回收站");
                    }
                    showList();
                }).show();
    }
    private void sortDialog(){new AlertDialog.Builder(this).setTitle("笔记排序 · 置顶优先").setSingleChoiceItems(NoteRepository.SORTS,sort,(d,w)->{sort=w;prefs.edit().putInt("sort",sort).apply();refresh();d.dismiss();}).setNegativeButton("取消",null).show();}
    private void settings(){new AlertDialog.Builder(this).setTitle("偏好与数据").setItems(new String[]{dark?"切换浅色主题":"切换深色主题","编辑器字号","导出全部笔记备份","从备份恢复（追加）","关于拾光笔记"},(d,w)->{if(w==0){dark=!dark;prefs.edit().putBoolean("dark",dark).apply();showList();}if(w==1){new AlertDialog.Builder(this).setTitle("编辑器字号").setSingleChoiceItems(new String[]{"小 · 15","标准 · 17","大 · 21"},prefs.getInt("font",17)==15?0:prefs.getInt("font",17)==21?2:1,(a,b)->{prefs.edit().putInt("font",new int[]{15,17,21}[b]).apply();a.dismiss();}).show();}if(w==2){try{pendingExport=repo.backup();createDocument("application/json","NotePad备份.json",20);}catch(Exception e){toast("备份失败");}}if(w==3){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,22);}if(w==4)new AlertDialog.Builder(this).setTitle("拾光笔记 2.1").setMessage("基于 AOSP / fjnu-cse NotePad 扩展。\n\n时间戳 · 全文搜索 · 分类 · 待办\n回收站 · 搜索高亮 · 待办提醒 · 笔记清单\n置顶排序 · 主题偏好 · 本地备份\n\n所有笔记保存在本机 SQLite 数据库。长按笔记可置顶或移入回收站。").setPositiveButton("知道了",null).show();}).show();}
    private void createDocument(String mime,String name,int request){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,request);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if (request == REMINDER_SETTINGS_REQUEST) {
            NoteReminders.reschedule(this);
            return;
        }
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        try{if(request==20||request==21){if(pendingExport==null)throw new IOException("导出内容已失效，请重试");try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IOException();out.write(pendingExport.getBytes(StandardCharsets.UTF_8));}toast("导出成功");pendingExport=null;}
            if(request==22){String json;try(InputStream in=getContentResolver().openInputStream(data.getData());ByteArrayOutputStream bytes=new ByteArrayOutputStream()){if(in==null)throw new IOException();byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>10*1024*1024)throw new IOException("备份文件超过 10MB");bytes.write(buffer,0,n);}json=bytes.toString("UTF-8");}final String backup=json;new AlertDialog.Builder(this).setTitle("恢复备份？").setMessage("备份中的笔记将追加到当前笔记中，现有笔记会保留。重复恢复会产生副本。").setNegativeButton("取消",null).setPositiveButton("恢复",(d,w)->{try{int n=repo.restore(backup);refresh();toast("已恢复 "+n+" 条笔记");}catch(Exception e){toast("恢复失败：备份格式无效");}}).show();}}
        catch(Exception e){toast("操作失败："+(e.getMessage()==null?"无法读写文件":e.getMessage()));}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){
        if (recycling) { showList(); return; }
        if(editor){if(title.getText().toString().trim().isEmpty()&&body.getText().toString().trim().isEmpty()&&editing.checklist.isEmpty()){if(editing.id<0){handler.removeCallbacks(autoSave);showList();}else new AlertDialog.Builder(this).setTitle("放弃清空内容？").setMessage("已有笔记不能保存为空，返回将保留上次保存的内容。").setNegativeButton("继续编辑",null).setPositiveButton("返回",(d,w)->showList()).show();}else if(persist(true))showList();}else super.onBackPressed();
    }
    @Override protected void onPause(){super.onPause();if(editor&&dirty)persist(false);}
    @Override protected void onDestroy(){handler.removeCallbacks(autoSave);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle s){
        super.onSaveInstanceState(s);
        s.putString("pendingExport",pendingExport);s.putString("query",query);s.putString("category",category);
        s.putBoolean("tasks",tasks);s.putBoolean("editor",editor);s.putBoolean("recycling",recycling);
        if (editor) {
            persist(false);
            s.putLong("id", editing.id);
            s.putString("title", title.getText().toString());
            s.putString("body", body.getText().toString());
            s.putString("noteCategory", categorySpinner.getSelectedItem().toString());
            s.putBoolean("todo", todo.isChecked());
            s.putBoolean("done", done.isChecked());
            s.putBoolean("pinned", pinned.isChecked());
            s.putBoolean("dirty", dirty);
            s.putLong("reminderAt", editing.reminderAt);
            s.putString("checklist", NoteRepository.encodeChecklist(editing.checklist).toString());
        }
    }
}
