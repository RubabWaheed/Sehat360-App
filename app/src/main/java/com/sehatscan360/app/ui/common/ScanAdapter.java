package com.sehatscan360.app.ui.common;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.ml.SnapshotEngine;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ScanAdapter extends RecyclerView.Adapter<ScanAdapter.VH> {
    public interface OnClick { void on(ScanEntity s); }

    private final List<ScanEntity> items = new ArrayList<>();
    private final OnClick onClick;

    public ScanAdapter(OnClick onClick) { this.onClick = onClick; }

    public void submit(List<ScanEntity> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public ScanEntity get(int pos) { return items.get(pos); }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_scan, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ScanEntity s = items.get(position);
        Context c = h.itemView.getContext();
        h.title.setText(titleFor(c, s));
        String when = DateUtils.formatDateTime(c, s.createdAt,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH);
        h.sub.setText(c.getString(R.string.scan_sub, when, c.getString(SnapshotEngine.statusWordRes(s.level))));
        h.status.setImageResource(iconFor(s.level));
        h.status.setColorFilter(ContextCompat.getColor(c, colorFor(s.level)));
        h.itemView.setOnClickListener(v -> onClick.on(s));
        h.pending.setVisibility("SYNCED".equals(s.syncState) ? View.GONE : View.VISIBLE);
    }

    @Override
    public int getItemCount() { return items.size(); }

    /** One-line name of a scan, for lists and sharing. */
    public static String titleFor(Context c, ScanEntity s) {
        try {
            JSONObject m = new JSONObject(s.metricsJson);
            if ("cough".equals(s.type)) return c.getString(R.string.scan_title_cough, m.optInt("count", 0));
            if ("eyelid".equals(s.type)) return c.getString(R.string.scan_title_eyelid);
            if ("voice".equals(s.type)) return c.getString(R.string.scan_title_voice);
            if ("reaction".equals(s.type)) return c.getString(R.string.scan_title_reaction, m.optInt("avgMs", 0));
            if ("breathhold".equals(s.type)) return c.getString(R.string.scan_title_breath, m.optInt("seconds", 0));
            if ("vision".equals(s.type)) return c.getString(R.string.scan_title_vision, m.optInt("level", 0));
            if ("bp".equals(s.type)) return c.getString(R.string.scan_title_bp, m.optInt("sys", 0), m.optInt("dia", 0));
            if ("sugar".equals(s.type)) return c.getString(R.string.scan_title_sugar, m.optInt("mgdl", 0));
            if ("weight".equals(s.type)) return c.getString(R.string.scan_title_weight, String.valueOf(m.optDouble("kg", 0)));
            if ("mood".equals(s.type)) return c.getString(R.string.scan_title_mood, m.optInt("mood", 0));
            if ("sleep".equals(s.type)) return c.getString(R.string.scan_title_sleep, String.valueOf(m.optDouble("hours", 0)));
            if ("hearing".equals(s.type)) return c.getString(R.string.scan_title_hearing, m.optInt("heard", 0));
        } catch (Exception ignored) {
        }
        return c.getString(R.string.scan_title_heart, bpmOf(s));
    }

    public static int bpmOf(ScanEntity s) {
        try {
            return (int) Math.round(new JSONObject(s.metricsJson).optDouble("bpm", 0));
        } catch (Exception e) {
            return 0;
        }
    }

    public static int iconFor(String level) {
        if ("red".equals(level)) return R.drawable.ic_alert;
        if ("amber".equals(level)) return R.drawable.ic_warning;
        if ("green".equals(level)) return R.drawable.ic_check;
        return R.drawable.ic_heart;
    }

    public static int colorFor(String level) {
        if ("red".equals(level)) return R.color.status_red;
        if ("amber".equals(level)) return R.color.status_amber;
        if ("green".equals(level)) return R.color.status_green;
        return R.color.outline;
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView title, sub;
        final ImageView status, pending;

        VH(View v) {
            super(v);
            title = v.findViewById(R.id.tvTitle);
            sub = v.findViewById(R.id.tvSub);
            status = v.findViewById(R.id.ivStatus);
            pending = v.findViewById(R.id.ivPending);
        }
    }
}
