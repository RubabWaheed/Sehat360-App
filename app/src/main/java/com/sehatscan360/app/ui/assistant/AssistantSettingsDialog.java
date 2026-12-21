package com.sehatscan360.app.ui.assistant;

import android.content.Context;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ml.GeminiClient;
import com.sehatscan360.app.util.Prefs;

/** Smart-mode settings: the person's own free Gemini key, model name and whether to share scan results. */
public final class AssistantSettingsDialog {
    private AssistantSettingsDialog() {}

    public static void show(Context c, Runnable onChanged, Runnable onClear) {
        float d = c.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (22 * d);
        box.setPadding(pad, (int) (8 * d), pad, 0);

        TextView info = new TextView(c);
        info.setText(R.string.ai_settings_info);
        info.setTextSize(13);
        box.addView(info);

        EditText key = new EditText(c);
        key.setHint(R.string.ai_key_hint);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(Prefs.aiKey(c));
        box.addView(key);

        EditText model = new EditText(c);
        model.setHint(c.getString(R.string.ai_model_hint, GeminiClient.DEFAULT_MODEL));
        model.setInputType(InputType.TYPE_CLASS_TEXT);
        model.setText(Prefs.aiModel(c));
        box.addView(model);

        CheckBox share = new CheckBox(c);
        share.setText(R.string.ai_share_label);
        share.setChecked(Prefs.aiShare(c));
        box.addView(share);

        new MaterialAlertDialogBuilder(c)
                .setTitle(R.string.ai_settings_title)
                .setView(box)
                .setPositiveButton(R.string.save, (dlg, w) -> {
                    Prefs.setAiKey(c, key.getText().toString());
                    Prefs.setAiModel(c, model.getText().toString());
                    Prefs.setAiShare(c, share.isChecked());
                    if (onChanged != null) onChanged.run();
                })
                .setNeutralButton(R.string.ai_clear_chat, (dlg, w) -> {
                    if (onClear != null) onClear.run();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
