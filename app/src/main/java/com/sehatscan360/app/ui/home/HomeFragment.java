package com.sehatscan360.app.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.text.format.DateUtils;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.sync.SyncWorker;
import com.sehatscan360.app.ui.common.ScanAdapter;
import com.sehatscan360.app.ui.scan.ScanHubActivity;
import com.sehatscan360.app.ui.scan.ScanTiles;
import com.sehatscan360.app.util.Net;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Session;
import com.sehatscan360.app.util.Thresholds;

import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Home: greeting, latest Health Snapshot, scan tile, streak, recent scans, sync status. */
public class HomeFragment extends Fragment {
    private TextView tvGreeting, tvSync, tvSnapStatus, tvSnapText, tvStreak;
    private TextView tvStatTotal, tvStatWeek, tvStatHr, tvAwardsHome;
    private ImageView ivSnap;
    private ScanAdapter adapter;
    private Thresholds th;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        th = Thresholds.load(requireContext());
        tvGreeting = v.findViewById(R.id.tvGreeting);
        tvSync = v.findViewById(R.id.tvSync);
        tvSnapStatus = v.findViewById(R.id.tvSnapStatus);
        tvSnapText = v.findViewById(R.id.tvSnapText);
        tvStreak = v.findViewById(R.id.tvStreak);
        ivSnap = v.findViewById(R.id.ivSnap);
        tvStatTotal = v.findViewById(R.id.tvStatTotal);
        tvStatWeek = v.findViewById(R.id.tvStatWeek);
        tvStatHr = v.findViewById(R.id.tvStatHr);

        String[] tips = getResources().getStringArray(R.array.daily_tips);
        int dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        ((TextView) v.findViewById(R.id.tvTip)).setText(tips[dayOfYear % tips.length]);
        v.findViewById(R.id.toolBreath).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.tools.BreathingActivity.class)));
        v.findViewById(R.id.toolBmi).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.tools.BmiActivity.class)));
        v.findViewById(R.id.toolWater).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.tools.WaterActivity.class)));
        v.findViewById(R.id.toolSymptom).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.tools.SymptomActivity.class)));
        v.findViewById(R.id.toolMedId).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.tools.MedicalIdActivity.class)));
        v.findViewById(R.id.toolHospital).setOnClickListener(x ->
                com.sehatscan360.app.ui.common.Actions.hospitals(requireContext()));
        v.findViewById(R.id.cardAwards).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.achievements.AchievementsActivity.class)));
        tvAwardsHome = v.findViewById(R.id.tvAwardsHome);
        fadeIn(v.findViewById(R.id.heroBox), 0);
        fadeIn(v.findViewById(R.id.statRow), 80);
        fadeIn(v.findViewById(R.id.cardSnapshot), 160);
        fadeIn(v.findViewById(R.id.cardTip), 240);

        ScanTiles.fill(v.findViewById(R.id.tileGrid), requireContext());
        v.findViewById(R.id.cardHistory).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.history.HistoryActivity.class)));
        v.findViewById(R.id.cardSnapshot).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.snapshot.HealthSnapshotActivity.class)));
        tvSync.setOnClickListener(x -> {
            if (Session.isSignedIn()) SyncWorker.enqueue(requireContext());
            updateSync();
        });

        adapter = new ScanAdapter(s -> { /* details are in History */ });
        RecyclerView rv = v.findViewById(R.id.rvRecent);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        rv.setNestedScrollingEnabled(false);

        String uid = Session.uid();
        AppDatabase db = AppDatabase.get(requireContext());
        db.scanDao().observeRecent(uid).observe(getViewLifecycleOwner(), list -> {
            adapter.submit(list);
            v.findViewById(R.id.tvNoRecent).setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        db.scanDao().observe(uid).observe(getViewLifecycleOwner(), this::bindAll);
        updateGreeting();
        updateSync();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateSync();
    }

    private void updateGreeting() {
        String name = Prefs.str(requireContext(), "name");
        String first = name.isEmpty() ? getString(R.string.guest_name) : name.split(" ")[0];
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int greetRes = hour < 12 ? R.string.good_morning : hour < 18 ? R.string.good_afternoon : R.string.good_evening;
        tvGreeting.setText(getString(R.string.hello_name, first) + "\n" + getString(greetRes));
    }

    private void updateSync() {
        if (!isAdded()) return;
        if (!Session.isSignedIn()) {
            tvSync.setText(R.string.sync_local_only);
        } else if (!Net.isOnline(requireContext())) {
            tvSync.setText(R.string.sync_offline);
        } else {
            long t = Prefs.lastSync(requireContext());
            tvSync.setText(t == 0 ? getString(R.string.sync_waiting)
                    : getString(R.string.sync_done, android.text.format.DateUtils.getRelativeTimeSpanString(t)));
        }
    }

    private void bindAll(List<ScanEntity> list) {
        com.sehatscan360.app.ml.VerdictEngine.Verdict v =
                com.sehatscan360.app.data.repo.VerdictBuilder.build(list, th).verdict;
        if (v.used == 0) {
            ivSnap.setImageResource(R.drawable.ic_heart);
            ivSnap.setColorFilter(ContextCompat.getColor(requireContext(), R.color.outline));
            tvSnapStatus.setText(R.string.snapshot_empty_title);
            tvSnapText.setText(R.string.snapshot_empty_text);
        } else {
            ivSnap.setImageResource(ScanAdapter.iconFor(v.level));
            ivSnap.setColorFilter(ContextCompat.getColor(requireContext(), ScanAdapter.colorFor(v.level)));
            tvSnapStatus.setText(com.sehatscan360.app.ui.common.VerdictText.headlineRes(v.level));
            tvSnapText.setText(getString(R.string.snapshot_tap, v.used, v.confidence));
        }
        tvStreak.setText(getString(R.string.streak_days, streak(list)));
        bindScore(list);
        bindStats(list);
        bindTiles(list);
        List<com.sehatscan360.app.ui.achievements.Achievements.Badge> badges =
                com.sehatscan360.app.ui.achievements.Achievements.compute(list);
        tvAwardsHome.setText(getString(R.string.awards_card,
                com.sehatscan360.app.ui.achievements.Achievements.unlockedCount(badges), badges.size()));
    }

    private void bindScore(List<ScanEntity> list) {
        List<com.sehatscan360.app.ml.HealthScore.Entry> es = new java.util.ArrayList<>();
        long now = System.currentTimeMillis();
        for (ScanEntity e : list) es.add(new com.sehatscan360.app.ml.HealthScore.Entry(
                e.type, e.level, (int) ((now - e.createdAt) / 86400000L)));
        int goal = Math.max(1, com.sehatscan360.app.util.Prefs.waterGoal(requireContext()));
        double water = com.sehatscan360.app.util.Prefs.waterToday(requireContext()) / (double) goal;
        int score = com.sehatscan360.app.ml.HealthScore.compute(es, water, streak(list));
        View root = getView();
        if (root == null) return;
        ((com.sehatscan360.app.ui.common.ScoreRingView) root.findViewById(R.id.scoreRing)).setScore(score);
        String band = com.sehatscan360.app.ml.HealthScore.band(score);
        ((TextView) root.findViewById(R.id.tvScoreHint)).setText("great".equals(band) ? R.string.score_great
                : "ok".equals(band) ? R.string.score_ok : "low".equals(band) ? R.string.score_low : R.string.score_none);
    }

    /** Under each scan tile: when it was last taken, in the colour of its last result. */
    private void bindTiles(List<ScanEntity> list) {
        android.widget.GridLayout grid = getView() == null ? null : getView().findViewById(R.id.tileGrid);
        if (grid == null) return;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View tile = grid.getChildAt(i);
            Object type = tile.getTag();
            TextView sub = tile.findViewById(R.id.tileSub);
            if (type == null || sub == null) continue;
            if (sub.getTag() == null) sub.setTag(sub.getText().toString());
            ScanEntity last = null;
            if (list != null) {
                for (ScanEntity s : list) {
                    if (type.equals(s.type)) { last = s; break; }   // list is newest first
                }
            }
            if (last == null || "none".equals(last.level)) {
                if (last != null) {
                    sub.setText(getString(R.string.tile_last, DateUtils.getRelativeTimeSpanString(last.createdAt,
                            System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)));
                } else {
                    sub.setText((String) sub.getTag());
                }
                sub.setTextColor(com.google.android.material.color.MaterialColors.getColor(sub,
                        com.google.android.material.R.attr.colorOnSurfaceVariant));
            } else {
                sub.setText(getString(R.string.tile_last, DateUtils.getRelativeTimeSpanString(last.createdAt,
                        System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)));
                sub.setTextColor(ContextCompat.getColor(requireContext(), ScanAdapter.colorFor(last.level)));
            }
        }
    }

    private void bindStats(List<ScanEntity> list) {
        int total = list == null ? 0 : list.size();
        int week = 0;
        long lastHrTime = 0;
        int lastBpm = 0;
        long weekAgo = System.currentTimeMillis() - 7L * 86400000L;
        if (list != null) {
            for (ScanEntity s : list) {
                if (s.createdAt >= weekAgo) week++;
                if ("heart".equals(s.type) && s.createdAt >= lastHrTime && s.metricsJson != null) {
                    try {
                        int bpm = new org.json.JSONObject(s.metricsJson).optInt("bpm", 0);
                        if (bpm > 0) { lastBpm = bpm; lastHrTime = s.createdAt; }
                    } catch (org.json.JSONException ignored) { }
                }
            }
        }
        tvStatTotal.setText(String.valueOf(total));
        tvStatWeek.setText(String.valueOf(week));
        tvStatHr.setText(lastBpm > 0 ? getString(R.string.stat_bpm, lastBpm) : getString(R.string.stat_none));
    }

    private static void fadeIn(View view, long delayMs) {
        view.setAlpha(0f);
        view.setTranslationY(24f);
        view.animate().alpha(1f).translationY(0f).setStartDelay(delayMs).setDuration(350).start();
    }

    /** Consecutive days (ending today or yesterday) with at least one saved scan. */
    public static int streak(List<ScanEntity> list) {
        if (list == null || list.isEmpty()) return 0;
        Set<Long> days = new HashSet<>();
        for (ScanEntity s : list) days.add(dayNumber(s.createdAt));
        long today = dayNumber(System.currentTimeMillis());
        long d = days.contains(today) ? today : today - 1;
        int n = 0;
        while (days.contains(d)) { n++; d--; }
        return n;
    }

    private static long dayNumber(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return (c.getTimeInMillis() + c.getTimeZone().getOffset(millis)) / 86400000L;
    }
}
