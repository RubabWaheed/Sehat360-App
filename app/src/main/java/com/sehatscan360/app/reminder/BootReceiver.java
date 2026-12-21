package com.sehatscan360.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Sets every medicine alarm again after a reboot, an app update or a clock / time-zone change. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        MedAlarm.rescheduleAll(c);
    }
}
