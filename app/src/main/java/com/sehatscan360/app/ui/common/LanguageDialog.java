package com.sehatscan360.app.ui.common;

import android.app.Activity;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sehatscan360.app.R;

/** App language picker: English, Urdu (script) and Roman Urdu. Screens without a translation stay in English. */
public final class LanguageDialog {
    private LanguageDialog() {}

    private static final String[] TAGS = {"en", "ur", "ur-Latn"};

    public static void show(Activity a) {
        String cur = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        int sel = cur.contains("Latn") ? 2 : cur.startsWith("ur") ? 1 : 0;
        String[] labels = {"English", "\u0627\u0631\u062f\u0648 (Urdu)", "Roman Urdu"};
        new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.lang_title)
                .setSingleChoiceItems(labels, sel, (d, which) -> {
                    d.dismiss();
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(TAGS[which]));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
