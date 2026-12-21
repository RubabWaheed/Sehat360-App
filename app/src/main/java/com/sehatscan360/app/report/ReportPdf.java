package com.sehatscan360.app.report;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.format.DateFormat;

import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.ScanEntity;
import com.sehatscan360.app.data.repo.VerdictBuilder;
import com.sehatscan360.app.ml.SnapshotEngine;
import com.sehatscan360.app.ml.VerdictEngine;
import com.sehatscan360.app.ui.common.ScanAdapter;
import com.sehatscan360.app.ui.common.VerdictText;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Builds the health report as a PDF (Android's built-in PdfDocument, no library, works offline). */
public final class ReportPdf {
    private static final int W = 595, H = 842, M = 40;

    private final Context ctx;
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas canvas;
    private float y;
    private int pageNo;

    private ReportPdf(Context c) { ctx = c; }

    public static File create(Context c, String userName, VerdictBuilder.Built built,
                              List<ScanEntity> recent) throws IOException {
        ReportPdf r = new ReportPdf(c);
        r.newPage();
        r.write(userName, built, recent);
        r.doc.finishPage(r.page);
        File dir = new File(c.getCacheDir(), "reports");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        String stamp = DateFormat.format("yyyyMMdd_HHmm", new Date()).toString();
        File f = new File(dir, "Sehat_Report_" + stamp + ".pdf");
        try (FileOutputStream out = new FileOutputStream(f)) {
            r.doc.writeTo(out);
        } finally {
            r.doc.close();
        }
        return f;
    }

    private void newPage() {
        if (page != null) doc.finishPage(page);
        pageNo++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
        canvas = page.getCanvas();
        y = M;
    }

    private void ensure(float h) {
        if (y + h > H - M) newPage();
    }

    private TextPaint paint(float size, boolean bold, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setFakeBoldText(bold);
        return p;
    }

    private void para(String text, TextPaint p, float gap) {
        StaticLayout sl = StaticLayout.Builder.obtain(text, 0, text.length(), p, W - 2 * M)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
        ensure(sl.getHeight() + gap);
        canvas.save();
        canvas.translate(M, y);
        sl.draw(canvas);
        canvas.restore();
        y += sl.getHeight() + gap;
    }

    private static int levelColor(String level) {
        if ("red".equals(level)) return Color.parseColor("#C94B4B");
        if ("amber".equals(level)) return Color.parseColor("#C98A00");
        if ("green".equals(level)) return Color.parseColor("#2E9E5B");
        return Color.GRAY;
    }

    private void write(String userName, VerdictBuilder.Built built, List<ScanEntity> recent) {
        int dark = Color.parseColor("#0A6F73"), text = Color.parseColor("#1A1C1A");
        VerdictEngine.Verdict v = built.verdict;

        para(ctx.getString(R.string.app_name) + " - " + ctx.getString(R.string.report_title),
                paint(22, true, dark), 4);
        String who = (userName == null || userName.isEmpty()) ? ctx.getString(R.string.guest_name) : userName;
        para(who + "   " + DateFormat.format("dd MMM yyyy, HH:mm", new Date()),
                paint(11, false, Color.DKGRAY), 12);

        // verdict banner
        Paint bar = new Paint();
        bar.setColor(levelColor(v.level));
        ensure(60);
        canvas.drawRect(M, y, W - M, y + 6, bar);
        y += 14;
        para(ctx.getString(VerdictText.headlineRes(v.level)), paint(24, true, levelColor(v.level)), 2);
        if (v.used > 0) {
            para(ctx.getString(R.string.verdict_sub, v.used, v.confidence), paint(11, false, Color.DKGRAY), 12);
        }

        para(ctx.getString(R.string.why_we_say), paint(14, true, dark), 4);
        if (v.reasons.isEmpty()) para(ctx.getString(R.string.s_take_first_scan), paint(11, false, text), 3);
        for (VerdictEngine.Reason r : v.reasons) {
            para("- " + VerdictText.reason(ctx, r), paint(11, false, text), 3);
        }
        y += 8;
        para(ctx.getString(R.string.what_next), paint(14, true, dark), 4);
        int i = 1;
        for (String s : v.steps) para((i++) + ". " + VerdictText.step(ctx, s), paint(11, false, text), 3);

        y += 10;
        para(ctx.getString(R.string.recent_scans), paint(14, true, dark), 4);
        TextPaint row = paint(10.5f, false, text);
        int n = 0;
        for (ScanEntity s : recent) {
            if (n++ >= 15) break;
            String when = DateFormat.format("dd MMM HH:mm", new Date(s.createdAt)).toString();
            String line = String.format(Locale.US, "%s   %s   %s   (%s)", when,
                    ScanAdapter.titleFor(ctx, s), ctx.getString(SnapshotEngine.statusWordRes(s.level)),
                    ctx.getString(R.string.quality_short, s.quality));
            para(line, row, 2);
        }
        y += 14;
        para(ctx.getString(R.string.disclaimer), paint(10, true, Color.parseColor("#8A6A00")), 0);
    }
}
