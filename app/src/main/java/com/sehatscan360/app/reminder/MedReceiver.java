package com.sehatscan360.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.sehatscan360.app.R;

/** Fires when a medicine alarm goes off: rings, then sets the next alarm (or removes a one-time reminder). */
public class MedReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        int id = intent.getIntExtra(MedAlarm.EXTRA_ID, -1);
        MedStore.Med m = MedStore.find(c, id);
        if (m == null) return; // deleted meanwhile
        if (m.once) MedStore.remove(c, m.id);
        else MedAlarm.schedule(c, m); // next dose first, so nothing can stop the chain
        MedAlarm.ring(c, m.id,
                c.getString(m.once ? R.string.med_notif_title_once : R.string.med_notif_title),
                c.getString(m.once ? R.string.med_notif_text_once : R.string.med_notif_text, m.name));
    }
}
