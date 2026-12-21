package com.sehatscan360.app.reminder;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.MedSchedule;
import com.sehatscan360.app.ui.auth.SplashActivity;

import java.time.ZoneId;

/**
 * Real alarms for medicine reminders. Uses AlarmManager (exact, allowed while the phone is idle) and an
 * alarm-sound notification channel, so the reminder rings on time even if the app is closed.
 */
public final class MedAlarm {
    private MedAlarm() {}

    static final String CHANNEL = "med_alarm_v2";
    static final String EXTRA_ID = "medId";
    static final String ACTION = "com.sehatscan360.app.MED_ALARM";

    private static PendingIntent pending(Context c, int id, int flag) {
        Intent i = new Intent(c, MedReceiver.class).setAction(ACTION).putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(c, 4000 + id, i, flag | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Sets the alarm for the next dose of this medicine. Cancels it when the course is over. */
    public static void schedule(Context c, MedStore.Med m) {
        Context app = c.getApplicationContext();
        long now = System.currentTimeMillis();
        long delay = MedSchedule.delayMillis(m.hour, m.minute, m.interval, m.start, m.course, now, ZoneId.systemDefault());
        if (delay < 0) { cancel(app, m.id); return; }
        long at = now + delay;
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(app, m.id, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    public static void cancel(Context c, int id) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pending(c.getApplicationContext(), id, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    /** After reboot, app update or a time change all alarms must be set again. */
    public static void rescheduleAll(Context c) {
        for (MedStore.Med m : MedStore.all(c)) schedule(c, m);
    }

    private static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, c.getString(R.string.med_channel), NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(alarmSound(), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    private static Uri alarmSound() {
        Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        return u;
    }

    /** Shows the ringing notification. Used by the alarm and by the Test button. */
    public static boolean ring(Context c, int id, String title, String text) {
        Context app = c.getApplicationContext();
        if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(app,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        ensureChannel(app);
        PendingIntent open = PendingIntent.getActivity(app, 0, new Intent(app, SplashActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder b = new NotificationCompat.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setSound(alarmSound(), android.media.AudioManager.STREAM_ALARM)
                .setVibrate(new long[]{0, 600, 300, 600, 300, 600})
                .setTimeoutAfter(90_000L)
                .setContentIntent(open)
                .setAutoCancel(true);
        Notification n = b.build();
        n.flags |= Notification.FLAG_INSISTENT; // keeps ringing until you open or dismiss it (stops by itself after 90 s)
        try {
            NotificationManagerCompat.from(app).notify(2000 + id, n);
        } catch (SecurityException e) {
            return false;
        }
        return true;
    }
}
