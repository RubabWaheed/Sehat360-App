package com.sehatscan360.app.ui.history;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.data.repo.ScanRepo;
import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.ui.common.ScanAdapter;
import com.sehatscan360.app.ui.common.TrendView;
import com.sehatscan360.app.util.Session;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** History: trend chart, filter chips, swipe to delete with Undo, tap to edit the note. */
public class HistoryFragment extends Fragment {
    private ScanAdapter adapter;
    private TrendView trend;
    private TextView tvEmpty;
    private ChipGroup chips, typeChips;
    private TextView tvSummary, tvTrendTitle;
    private List<ScanEntity> all = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        trend = v.findViewById(R.id.trend);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        chips = v.findViewById(R.id.chips);
        typeChips = v.findViewById(R.id.typeChips);
        tvSummary = v.findViewById(R.id.tvHistSummary);
        tvTrendTitle = v.findViewById(R.id.tvTrendTitle);
        RecyclerView rv = v.findViewById(R.id.rvHistory);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ScanAdapter(this::showDetails);
        rv.setAdapter(adapter);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder t) { return false; }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                ScanEntity s = adapter.get(pos);
                ScanRepo.softDelete(requireContext(), s.id);
                Snackbar.make(v, R.string.scan_deleted, 5000)
                        .setAction(R.string.undo, x -> ScanRepo.restore(requireContext(), s))
                        .show();
            }
        }).attachToRecyclerView(rv);

        View deleted = v.findViewById(R.id.btnDeleted);
        deleted.setVisibility(Session.isSignedIn() ? View.VISIBLE : View.GONE);
        deleted.setOnClickListener(x -> startActivity(new Intent(requireContext(), DeletedScansActivity.class)));

        chips.setOnCheckedStateChangeListener((g, ids) -> applyFilter());
        typeChips.setOnCheckedStateChangeListener((g, ids) -> applyFilter());
        v.findViewById(R.id.btnExport).setOnClickListener(x -> exportCsv());
        AppDatabase.get(requireContext()).scanDao().observe(Session.uid())
                .observe(getViewLifecycleOwner(), list -> {
                    all = list == null ? new ArrayList<>() : list;
                    applyFilter();
                });
    }

    private void applyFilter() {
        int id = chips.getCheckedChipId();
        String want = id == R.id.chipGreen ? "green" : id == R.id.chipAmber ? "amber"
                : id == R.id.chipRed ? "red" : null;
        int tid = typeChips.getCheckedChipId();
        String wantType = tid == R.id.typeHeart ? "heart" : tid == R.id.typeCough ? "cough"
                : tid == R.id.typeEyelid ? "eyelid" : tid == R.id.typeVoice ? "voice" : null;
        List<ScanEntity> shown = new ArrayList<>();
        int g = 0, a = 0, r = 0;
        for (ScanEntity s : all) {
            if (want != null && !want.equals(s.level)) continue;
            if (wantType != null && !wantType.equals(s.type)) continue;
            shown.add(s);
            if ("green".equals(s.level)) g++;
            else if ("amber".equals(s.level)) a++;
            else if ("red".equals(s.level)) r++;
        }
        tvSummary.setText(shown.isEmpty() ? "" : getString(R.string.hist_summary, shown.size(), g, a, r));
        adapter.submit(shown);
        tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);

        // trend: last 7 scans of the chosen type (heart by default), oldest first
        String trendType = wantType == null ? "heart" : wantType;
        List<Float> pts = new ArrayList<>();
        for (ScanEntity s : all) {
            if (!trendType.equals(s.type) || "none".equals(s.level) && "heart".equals(trendType)) continue;
            float v = trendValue(s);
            if (v >= 0) pts.add(v);
            if (pts.size() == 7) break;
        }
        Collections.reverse(pts);
        float[] arr = new float[pts.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = pts.get(i);
        switch (trendType) {
            case "cough": trend.setRange(0, 10, 2); tvTrendTitle.setText(R.string.trend_cough); break;
            case "eyelid": trend.setRange(0, 100, 20); tvTrendTitle.setText(R.string.trend_eyelid); break;
            case "voice": trend.setRange(0, 100, 20); tvTrendTitle.setText(R.string.trend_voice); break;
            default: trend.setRange(40, 140, 20); tvTrendTitle.setText(R.string.hr_trend); break;
        }
        trend.setValues(arr);
    }

    private void showDetails(ScanEntity s) {
        EditText note = new EditText(requireContext());
        note.setHint(R.string.note_hint);
        note.setText(s.note == null ? "" : s.note);
        note.setPadding(48, 32, 48, 32);
        String when = DateUtils.formatDateTime(requireContext(), s.createdAt,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_YEAR);
        String msg = getString(R.string.details_body, ScanAdapter.titleFor(requireContext(), s), s.quality,
                getString(SnapshotEngine.statusWordRes(s.level)), when);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.details_title)
                .setMessage(msg + "\n\n" + getString(R.string.disclaimer))
                .setView(note)
                .setPositiveButton(R.string.save_note, (d, w) ->
                        ScanRepo.updateNote(requireContext(), s.id, note.getText().toString().trim()))
                .setNeutralButton(R.string.share, (d, w) -> share(s, when))
                .setNegativeButton(R.string.delete, (d, w) -> confirmDelete(s))
                .show();
    }

    private void confirmDelete(ScanEntity s) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.confirm_delete_scan)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    ScanRepo.softDelete(requireContext(), s.id);
                    Snackbar.make(requireView(), R.string.scan_deleted, 5000)
                            .setAction(R.string.undo, x -> ScanRepo.restore(requireContext(), s)).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void share(ScanEntity s, String when) {
        String text = getString(R.string.share_text, ScanAdapter.titleFor(requireContext(), s), when) + "\n" + getString(R.string.disclaimer);
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, getString(R.string.share)));
    }

    /** Writes every saved scan to a CSV file in the app cache and opens the share sheet. */
    private void exportCsv() {
        if (all.isEmpty()) {
            Snackbar.make(requireView(), R.string.export_empty, Snackbar.LENGTH_SHORT).show();
            return;
        }
        try {
            File dir = new File(requireContext().getCacheDir(), "reports");
            if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException("mkdir");
            File f = new File(dir, "sehat_scan_history.csv");
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
            StringBuilder sb = new StringBuilder("date,type,level,quality,note,metrics\n");
            for (ScanEntity s : all) {
                sb.append(fmt.format(new java.util.Date(s.createdAt))).append(',')
                        .append(csv(s.type)).append(',').append(csv(s.level)).append(',')
                        .append(s.quality).append(',').append(csv(s.note)).append(',')
                        .append(csv(s.metricsJson)).append('\n');
            }
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_subject));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, getString(R.string.export_csv)));
        } catch (java.io.IOException | RuntimeException e) {
            Snackbar.make(requireView(), R.string.export_failed, Snackbar.LENGTH_SHORT).show();
        }
    }

    /** Quote a CSV field and neutralise spreadsheet formulas (a leading = + - @ would run in Excel). */
    static String csv(String v) {
        String t = v == null ? "" : v;
        if (!t.isEmpty() && "=+-@".indexOf(t.charAt(0)) >= 0) t = "'" + t;
        return '"' + t.replace("\"", "\"\"") + '"';
    }

    /** One number per scan for the trend chart, or -1 when the scan has none. */
    private static float trendValue(ScanEntity s) {
        try {
            org.json.JSONObject m = new org.json.JSONObject(s.metricsJson);
            switch (s.type) {
                case "heart": return s.quality >= 60 ? (float) m.optDouble("bpm", -1) : -1;
                case "cough": return (float) m.optDouble("count", -1);
                case "eyelid": return m.has("pAnemic") ? (float) (m.optDouble("pAnemic", 0) * 100) : -1;
                case "voice": return m.has("clarity") ? (float) (m.optDouble("clarity", 0) * 100) : -1;
                default: return -1;
            }
        } catch (Exception e) {
            return -1;
        }
    }
}
