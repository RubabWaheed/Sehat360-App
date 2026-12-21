package com.sehatscan360.app.ui.tools;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sehatscan360.app.R;
import com.sehatscan360.app.reminder.MedStore;

import java.util.List;

/** Medicine reminders: add a name and a time, get a notification every day. No medical advice is given. */
public class MedicineActivity extends AppCompatActivity {
    private LinearLayout list;
    private TextView empty;

    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) Toast.makeText(this, R.string.err_notif_permission, Toast.LENGTH_LONG).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medicine);
        list = findViewById(R.id.medList);
        empty = findViewById(R.id.tvMedEmpty);
        findViewById(R.id.btnBackM).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddMed).setOnClickListener(v -> askName());
        findViewById(R.id.btnTestAlarm).setOnClickListener(v -> {
            boolean ok = com.sehatscan360.app.reminder.MedAlarm.ring(this, 0,
                    getString(R.string.med_notif_title), getString(R.string.med_test_text));
            Toast.makeText(this, ok ? R.string.med_test_sent : R.string.err_notif_permission, Toast.LENGTH_LONG).show();
            if (!ok && android.os.Build.VERSION.SDK_INT >= 33) {
                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
            }
        });
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
        }
        render();
    }

    private int pickH = 8, pickM = 0;

    /** One dialog: name, time, how often (daily / every N days / one-time after N days) and course length. */
    private void askName() {
        float d = getResources().getDisplayMetrics().density;
        pickH = 8; pickM = 0;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (22 * d), (int) (8 * d), (int) (22 * d), 0);

        EditText name = new EditText(this);
        name.setHint(R.string.med_name_hint);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        box.addView(name);

        android.widget.Button time = new android.widget.Button(this, null, 0,
                com.google.android.material.R.style.Widget_Material3_Button_TonalButton);
        time.setText(getString(R.string.med_time_btn, fmt(pickH, pickM)));
        time.setOnClickListener(v -> new TimePickerDialog(this, (view, h, m) -> {
            pickH = h; pickM = m;
            time.setText(getString(R.string.med_time_btn, fmt(h, m)));
        }, pickH, pickM, android.text.format.DateFormat.is24HourFormat(this)).show());
        box.addView(time);

        android.widget.RadioGroup rg = new android.widget.RadioGroup(this);
        int[] ids = {R.string.med_mode_daily, R.string.med_mode_every, R.string.med_mode_once};
        for (int i = 0; i < ids.length; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(ids[i]);
            rg.addView(rb);
        }
        rg.check(1000);
        box.addView(rg);

        EditText n = new EditText(this);
        n.setInputType(InputType.TYPE_CLASS_NUMBER);
        n.setHint(R.string.med_n_hint);
        n.setText("2");
        n.setVisibility(View.GONE);
        box.addView(n);

        EditText course = new EditText(this);
        course.setInputType(InputType.TYPE_CLASS_NUMBER);
        course.setHint(R.string.med_course_hint);
        box.addView(course);

        TextView help = new TextView(this);
        help.setText(R.string.med_mode_help);
        help.setTextSize(12);
        help.setPadding(0, (int) (6 * d), 0, 0);
        box.addView(help);

        rg.setOnCheckedChangeListener((g, id) -> {
            n.setVisibility(id == 1000 ? View.GONE : View.VISIBLE);
            course.setVisibility(id == 1002 ? View.GONE : View.VISIBLE);
            n.setHint(id == 1002 ? R.string.med_after_hint : R.string.med_n_hint);
            n.setText(id == 1002 ? "1" : "2");
        });

        androidx.appcompat.app.AlertDialog dlg = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.med_add)
                .setView(new android.widget.ScrollView(this) {{ addView(box); }})
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nm = name.getText().toString().trim();
            if (nm.isEmpty() || nm.length() > 40) {
                Toast.makeText(this, R.string.med_name_err, Toast.LENGTH_SHORT).show();
                return;
            }
            int mode = rg.getCheckedRadioButtonId() - 1000;
            int nv = parse(n.getText().toString(), mode == 0 ? 1 : -1);
            int cv = parse(course.getText().toString(), 0);
            if (mode != 0 && (nv < 1 || nv > 60)) {
                Toast.makeText(this, R.string.med_n_err, Toast.LENGTH_SHORT).show();
                return;
            }
            if (cv < 0 || cv > 365) {
                Toast.makeText(this, R.string.med_n_err, Toast.LENGTH_SHORT).show();
                return;
            }
            if (mode == 0) MedStore.add(this, nm, pickH, pickM, 1, 0, cv, false);
            else if (mode == 1) MedStore.add(this, nm, pickH, pickM, nv, 0, cv, false);
            else MedStore.add(this, nm, pickH, pickM, 1, nv, 0, true);
            dlg.dismiss();
            render();
        }));
        dlg.show();
    }

    private static int parse(String t, int def) {
        try { return t.trim().isEmpty() ? def : Integer.parseInt(t.trim()); } catch (NumberFormatException e) { return -1; }
    }

    private static String fmt(int h, int m) { return String.format(java.util.Locale.US, "%02d:%02d", h, m); }

    private String describe(MedStore.Med m) {
        java.time.LocalDate first = java.time.LocalDate.ofEpochDay(m.start);
        if (m.once) return getString(R.string.med_desc_once, m.time(), first.toString());
        String every = m.interval == 1 ? getString(R.string.med_desc_daily, m.time())
                : getString(R.string.med_desc_every, m.interval, m.time());
        if (m.course > 0) every += "\n" + getString(R.string.med_desc_course, m.course);
        return every;
    }

    private void render() {
        list.removeAllViews();
        List<MedStore.Med> meds = MedStore.all(this);
        empty.setVisibility(meds.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(meds.isEmpty() ? View.GONE : View.VISIBLE);
        float d = getResources().getDisplayMetrics().density;
        for (MedStore.Med m : meds) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding((int) (16 * d), (int) (6 * d), (int) (8 * d), (int) (6 * d));
            TextView t = new TextView(this);
            t.setText(m.name + "\n" + describe(m));
            t.setTextSize(16);
            t.setTextColor(getColor(R.color.onSurfaceText));
            row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            android.widget.Button del = new android.widget.Button(this, null, 0,
                    com.google.android.material.R.style.Widget_Material3_Button_TextButton);
            del.setText(R.string.med_delete);
            del.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setMessage(getString(R.string.med_delete_q, m.name))
                    .setPositiveButton(R.string.med_delete, (dlg, w) -> { MedStore.remove(this, m.id); render(); })
                    .setNegativeButton(R.string.cancel, null)
                    .show());
            row.addView(del);
            list.addView(row);
        }
    }
}
