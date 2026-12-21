package com.sehatscan360.app.ui.scan;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.ResultUi;
import com.sehatscan360.app.ui.common.ZoneBarView;

/** Result dialog shared by the cough, eyelid and voice scans. */
public final class ScanResultDialog {
    public interface Callback {
        void onSave(String note);
        void onRetake();
    }

    private ScanResultDialog() {}

    /** Optional richer content: a zone bar with a marker, tips and detail rows. */
    public static final class Extras {
        public float[] edges;            // zone boundaries, one more than colorRes
        public int[] colorRes;           // colour resource per zone
        public float value = Float.NaN;  // where to put the marker
        public float labelMult = 1f;
        public String labelSuffix = "";
        public String bigCaption = "";
        public String[] tips;
        public String[][] details;
    }

    public static void show(Activity a, String big, String label, String level, String message, int quality,
                            String shareText, Callback cb) {
        show(a, big, label, level, message, quality, shareText, null, cb);
    }

    public static void show(Activity a, String big, String label, String level, String message, int quality,
                            String shareText, Extras ex, Callback cb) {
        View v = a.getLayoutInflater().inflate(R.layout.dialog_scan_result, null);
        ((TextView) v.findViewById(R.id.sBig)).setText(big);
        String lv = level == null ? "none" : level;
        ResultUi.banner(v.findViewById(R.id.sBanner), (ImageView) v.findViewById(R.id.sBannerIcon),
                (TextView) v.findViewById(R.id.sLabel), lv, label);
        ((TextView) v.findViewById(R.id.sQuality)).setText(a.getString(R.string.signal_quality, quality));
        ((TextView) v.findViewById(R.id.sMessage)).setText(message);

        ZoneBarView zone = v.findViewById(R.id.sZone);
        TextView caption = v.findViewById(R.id.sBigCaption);
        if (ex != null && ex.edges != null && ex.colorRes != null) {
            zone.setZones(ex.edges, ResultUi.colors(a, ex.colorRes));
            zone.setLabelFormat(ex.labelMult, ex.labelSuffix);
            zone.setValue(ex.value);
            zone.setVisibility(View.VISIBLE);
        }
        caption.setText(ex == null ? "" : ex.bigCaption);
        caption.setVisibility(ex == null || ex.bigCaption.isEmpty() ? View.GONE : View.VISIBLE);
        ResultUi.tips(v.findViewById(R.id.sTips), v.findViewById(R.id.sTipsTitle), ex == null ? null : ex.tips);
        LinearLayout det = v.findViewById(R.id.sDetails);
        ResultUi.details(det, ex == null ? null : ex.details);
        v.findViewById(R.id.sDetailsTitle).setVisibility(det.getVisibility());

        EditText note = v.findViewById(R.id.etNote);
        v.findViewById(R.id.btnShare).setOnClickListener(x -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, shareText + "\n" + a.getString(R.string.disclaimer));
            a.startActivity(Intent.createChooser(i, a.getString(R.string.share)));
        });
        new MaterialAlertDialogBuilder(a)
                .setView(v)
                .setCancelable(false)
                .setPositiveButton(R.string.save, (d, w) -> cb.onSave(note.getText().toString().trim()))
                .setNegativeButton(R.string.retake, (d, w) -> cb.onRetake())
                .setNeutralButton(R.string.close, (d, w) -> a.finish())
                .show();
    }

    /** Simple "could not read, try again" dialog. */
    public static void retry(Activity a, int titleRes, int msgRes, Runnable onRetake) {
        new MaterialAlertDialogBuilder(a)
                .setTitle(titleRes)
                .setMessage(msgRes)
                .setCancelable(false)
                .setPositiveButton(R.string.retake, (d, w) -> onRetake.run())
                .setNegativeButton(R.string.close, (d, w) -> a.finish())
                .show();
    }
}
