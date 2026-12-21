package com.sehatscan360.app.ui.common;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.sehatscan360.app.R;

/** Phone actions used by several screens: open the dialer (no permission needed) and find hospitals. */
public final class Actions {
    private Actions() {}

    /** Opens the dialer with the number filled in. The user still has to press call. */
    public static void dial(Context c, String number) {
        if (number == null || number.trim().isEmpty()) return;
        try {
            c.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number.trim()))));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(c, R.string.no_maps, Toast.LENGTH_SHORT).show();
        }
    }

    /** Opens a maps app (or the browser) searching for hospitals near the user. */
    public static void hospitals(Context c) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=hospital")));
        } catch (ActivityNotFoundException e) {
            try {
                c.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/hospital+near+me")));
            } catch (ActivityNotFoundException e2) {
                Toast.makeText(c, R.string.no_maps, Toast.LENGTH_LONG).show();
            }
        }
    }
}
