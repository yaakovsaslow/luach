package com.luach.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Sets phone alarms for the reminders, and shows the notification with sound when one is due. */
public class Ringer extends BroadcastReceiver {
    private static final String CHANNEL = "reminders", RING = "com.luach.app.RING";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("alarms", Context.MODE_PRIVATE); }

    /** The default channel sound is the phone's own notification ringtone. */
    static void channel(Context c) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH);
        ch.enableVibration(true);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    static PendingIntent pending(Context c, int i, String title, String text) {
        Intent in = new Intent(c, Ringer.class).setAction(RING).putExtra("id", i).putExtra("title", title).putExtra("text", text);
        return PendingIntent.getBroadcast(c, i, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static synchronized void replaceAll(Context c, String json) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int old = prefs(c).getInt("count", 0);
        for (int i = 0; i < old; i++) am.cancel(pending(c, i, "", ""));
        prefs(c).edit().putString("json", json).putInt("count", 0).apply();
        fill(c);
    }

    /**
     * Android allows 500 alarms per app and a year with daily zmanim has more, so only the next 200 are set.
     * Each time one rings, the next ones in the list are added. "count" is how far down the list we are.
     */
    static synchronized void fill(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try {
            JSONArray list = new JSONArray(prefs(c).getString("json", "[]")); // earliest first
            boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            long now = System.currentTimeMillis();
            int next = Math.min(prefs(c).getInt("count", 0), list.length()), waiting = 0;
            for (int i = 0; i < next; i++) if (list.getJSONObject(i).getLong("t") > now) waiting++;
            for (; next < list.length() && waiting < 200; next++) {
                JSONObject o = list.getJSONObject(next);
                long t = o.getLong("t");
                if (t < now) continue;
                PendingIntent p = pending(c, next, o.getString("title"), o.getString("text"));
                if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p);
                waiting++;
            }
            prefs(c).edit().putInt("count", next).apply();
        } catch (JSONException e) {
            android.util.Log.e("Luach", "Bad reminder list", e);
        }
    }

    @Override public void onReceive(Context c, Intent in) {
        if (!RING.equals(in.getAction())) { // the phone restarted or the app was updated
            replaceAll(c, prefs(c).getString("json", "[]"));
            return;
        }
        channel(c);
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        String text = in.getStringExtra("text");
        Notification n = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.bell).setContentTitle(in.getStringExtra("title"))
            .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build();
        c.getSystemService(NotificationManager.class).notify(in.getIntExtra("id", 0), n);
        fill(c);
    }
}
