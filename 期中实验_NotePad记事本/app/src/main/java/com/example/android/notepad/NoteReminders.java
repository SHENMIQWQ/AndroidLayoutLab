package com.example.android.notepad;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Schedules one alarm per active note and verifies its state again at delivery. */
public final class NoteReminders extends BroadcastReceiver {
    static final String OPEN_NOTE = "com.example.android.notepad.OPEN_NOTE";
    private static final String FIRE = "com.example.android.notepad.FIRE_REMINDER";
    private static final String WHEN = "when";
    private static final String CHANNEL = "note_reminders";

    static boolean canScheduleExactly(Context context) {
        return Build.VERSION.SDK_INT < 31
                || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static boolean notificationsEnabled(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!manager.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
            return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    static void update(Context context, NoteRepository.Note note) {
        cancel(context, note.id);
        schedule(context, note);
    }

    static void schedule(Context context, NoteRepository.Note note) {
        long when = note.activeReminder();
        if (when <= System.currentTimeMillis()) return;
        Intent intent = alarmIntent(context, note.id).putExtra(WHEN, when);
        PendingIntent alarm = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (canScheduleExactly(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, alarm);
                return;
            } catch (SecurityException ignored) {
                // Access can be revoked between checking and scheduling.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, alarm);
    }

    static void cancel(Context context, long id) {
        PendingIntent alarm = PendingIntent.getBroadcast(context, 0, alarmIntent(context, id),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (alarm != null) {
            context.getSystemService(AlarmManager.class).cancel(alarm);
            alarm.cancel();
        }
        context.getSystemService(NotificationManager.class).cancel(Long.toString(id), 1);
    }

    static void reschedule(Context context) {
        for (NoteRepository.Note note : new NoteRepository(context).pendingReminders()) {
            schedule(context, note);
        }
    }

    private static Intent alarmIntent(Context context, long id) {
        return new Intent(context, NoteReminders.class).setAction(FIRE)
                .setData(ContentUris.withAppendedId(NotePad.Notes.CONTENT_URI, id));
    }

    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {
            reschedule(context);
            return;
        }
        if (!FIRE.equals(action) || intent.getData() == null) return;

        long when = intent.getLongExtra(WHEN, 0);
        long id = ContentUris.parseId(intent.getData());
        NoteRepository.Note note = new NoteRepository(context).get(id);
        if (when <= 0 || note == null || note.activeReminder() != when) return;
        if (when > System.currentTimeMillis()) {
            schedule(context, note);
            return;
        }
        showNotification(context, note);
    }

    private static void showNotification(Context context, NoteRepository.Note note) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!notificationsEnabled(context)) return;
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "待办提醒",
                    NotificationManager.IMPORTANCE_DEFAULT));
            builder = new Notification.Builder(context, CHANNEL);
        } else {
            builder = new Notification.Builder(context).setDefaults(Notification.DEFAULT_SOUND);
        }
        Intent open = new Intent(context, NotesList.class).setAction(OPEN_NOTE)
                .setData(ContentUris.withAppendedId(NotePad.Notes.CONTENT_URI, note.id))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Notification notification = builder.setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle(note.title).setContentText("待办时间到了，点击打开笔记")
                .setContentIntent(tap).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE)
                .build();
        try {
            manager.notify(Long.toString(note.id), 1, notification);
        } catch (SecurityException ignored) {
            // Notification access may change immediately before delivery.
        }
    }
}
