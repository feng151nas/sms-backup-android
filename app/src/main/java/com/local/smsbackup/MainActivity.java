package com.local.smsbackup;

import android.Manifest;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_SMS = 100;
    private static final int REQ_STORAGE = 101;

    private static final int C_BG = 0xFFF4F6FB;
    private static final int C_PRIMARY = 0xFF2563EB;
    private static final int C_TEXT = 0xFF0F172A;
    private static final int C_SUB = 0xFF64748B;
    private static final int C_LINE = 0xFFE2E8F0;
    private static final int C_OK = 0xFF15803D;
    private static final int C_ERR = 0xFFB91C1C;

    private TextView tvCount, tvDetail, tvStatus, tvResult;
    private RadioGroup rgScope;
    private RadioButton rbAll, rbInbox, rbSent;
    private Button btnExport, btnShare, btnSettings;
    private ProgressBar progress;
    private LinearLayout resultCard;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ArrayList<Uri> shareUris = new ArrayList<>();
    private boolean exporting = false;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable round(int fill, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        if (hasSmsPermission()) {
            loadStats();
        } else {
            requestSms();
        }
    }

    // ---------------- UI ----------------

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(C_BG);
        scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return WindowInsets.CONSUMED;
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(26));
        scroll.addView(root, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 标题
        TextView title = text("短信备份", 26, C_TEXT, true);
        root.addView(title);
        TextView sub = text("导出手机里的全部短信 · 支持 CSV（Excel 可开）和 HTML（可搜索）", 13, C_SUB, false);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);

        // 统计卡片
        LinearLayout statCard = new LinearLayout(this);
        statCard.setOrientation(LinearLayout.VERTICAL);
        statCard.setBackground(round(Color.WHITE, 16, 0));
        statCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        statCard.setElevation(dp(2));
        TextView l1 = text("短信总数", 13, C_SUB, false);
        statCard.addView(l1);
        tvCount = text("—", 40, C_PRIMARY, true);
        statCard.addView(tvCount);
        tvDetail = text("正在统计…", 13, C_SUB, false);
        tvDetail.setPadding(0, dp(2), 0, 0);
        statCard.addView(tvDetail);
        root.addView(statCard, lpTop(dp(0)));

        // 范围选择卡片
        LinearLayout optCard = new LinearLayout(this);
        optCard.setOrientation(LinearLayout.VERTICAL);
        optCard.setBackground(round(Color.WHITE, 16, 0));
        optCard.setPadding(dp(18), dp(14), dp(12), dp(8));
        optCard.setElevation(dp(2));
        optCard.addView(text("导出范围", 15, C_TEXT, true));
        rgScope = new RadioGroup(this);
        rgScope.setOrientation(RadioGroup.VERTICAL);
        rbAll = new RadioButton(this);
        rbAll.setId(View.generateViewId());
        rbAll.setText("全部短信（收件 + 已发送 + 草稿等）");
        rbAll.setTextSize(15);
        rbAll.setTextColor(C_TEXT);
        rbAll.setChecked(true);
        rbInbox = new RadioButton(this);
        rbInbox.setId(View.generateViewId());
        rbInbox.setText("仅收件（别人发给我的）");
        rbInbox.setTextSize(15);
        rbInbox.setTextColor(C_TEXT);
        rbSent = new RadioButton(this);
        rbSent.setId(View.generateViewId());
        rbSent.setText("仅已发送（我发出去的）");
        rbSent.setTextSize(15);
        rbSent.setTextColor(C_TEXT);
        rgScope.addView(rbAll);
        rgScope.addView(rbInbox);
        rgScope.addView(rbSent);
        optCard.addView(rgScope);
        root.addView(optCard, lpTop(dp(14)));

        // 导出按钮
        btnExport = new Button(this);
        btnExport.setText("导出 CSV + HTML");
        btnExport.setTextSize(16);
        btnExport.setTextColor(Color.WHITE);
        btnExport.setTypeface(Typeface.DEFAULT_BOLD);
        btnExport.setAllCaps(false);
        btnExport.setBackground(round(C_PRIMARY, 14, 0));
        btnExport.setStateListAnimator(null);
        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onExportClick();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        blp.topMargin = dp(18);
        root.addView(btnExport, blp);

        // 授权按钮（默认隐藏）
        btnSettings = new Button(this);
        btnSettings.setText("去系统设置里开启「读取短信」权限");
        btnSettings.setTextSize(14);
        btnSettings.setTextColor(C_PRIMARY);
        btnSettings.setAllCaps(false);
        btnSettings.setBackground(round(Color.WHITE, 12, C_PRIMARY));
        btnSettings.setStateListAnimator(null);
        btnSettings.setVisibility(View.GONE);
        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null)));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "打开设置失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        slp.topMargin = dp(10);
        root.addView(btnSettings, slp);

        // 进度条与状态
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        plp.topMargin = dp(14);
        root.addView(progress, plp);

        tvStatus = text("", 13, C_SUB, false);
        tvStatus.setPadding(0, dp(8), 0, 0);
        tvStatus.setVisibility(View.GONE);
        root.addView(tvStatus);

        // 结果卡片
        resultCard = new LinearLayout(this);
        resultCard.setOrientation(LinearLayout.VERTICAL);
        resultCard.setBackground(round(Color.WHITE, 16, C_LINE));
        resultCard.setPadding(dp(18), dp(14), dp(18), dp(14));
        resultCard.setVisibility(View.GONE);
        resultCard.addView(text("导出完成", 15, C_OK, true));
        tvResult = text("", 14, C_TEXT, false);
        tvResult.setPadding(0, dp(8), 0, 0);
        tvResult.setTextIsSelectable(true);
        tvResult.setLineSpacing(dp(3), 1f);
        resultCard.addView(tvResult);

        btnShare = new Button(this);
        btnShare.setText("分享 / 发送到电脑或微信");
        btnShare.setTextSize(14);
        btnShare.setTextColor(C_PRIMARY);
        btnShare.setAllCaps(false);
        btnShare.setBackground(round(Color.WHITE, 12, C_PRIMARY));
        btnShare.setStateListAnimator(null);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareResult();
            }
        });
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        shlp.topMargin = dp(12);
        resultCard.addView(btnShare, shlp);
        root.addView(resultCard, lpTop(dp(14)));

        // 说明
        TextView tip = text("说明\n• 全程在本机读取和生成文件，应用不申请联网权限，短信不会离开手机。\n• 文件保存在手机「Download / 短信备份」文件夹。\n• 部分手机（如小米、华为）首次授权时需在弹窗里选「允许」，如果找不到开关，到 系统设置 → 应用 → 短信备份 → 权限 里打开「短信」。", 12, C_SUB, false);
        tip.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(18);
        root.addView(tip, tlp);

        return scroll;
    }

    private LinearLayout.LayoutParams lpTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        return lp;
    }

    private void setStatus(String s, boolean error) {
        if (TextUtils.isEmpty(s)) {
            tvStatus.setVisibility(View.GONE);
        } else {
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setText(s);
            tvStatus.setTextColor(error ? C_ERR : C_SUB);
        }
    }

    // ---------------- 权限 ----------------

    private boolean hasSmsPermission() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestSms() {
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.READ_SMS}, REQ_SMS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_SMS) {
            boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (ok) {
                btnSettings.setVisibility(View.GONE);
                setStatus("", false);
                loadStats();
            } else {
                tvDetail.setText("尚未授权读取短信");
                btnSettings.setVisibility(View.VISIBLE);
                setStatus("需要「读取短信」权限才能统计和导出。", true);
            }
        } else if (requestCode == REQ_STORAGE) {
            boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (ok) {
                doExport();
            } else {
                setStatus("未授予存储权限，无法保存到 Download 文件夹。", true);
            }
        }
    }

    // ---------------- 统计 ----------------

    private void loadStats() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<SmsItem> all = SmsReader.readAll(getContentResolver());
                    int inbox = 0, sent = 0, other = 0;
                    long min = Long.MAX_VALUE, max = Long.MIN_VALUE;
                    for (SmsItem it : all) {
                        if (it.type == 1) inbox++;
                        else if (it.type == 2) sent++;
                        else other++;
                        if (it.date > 0) {
                            if (it.date < min) min = it.date;
                            if (it.date > max) max = it.date;
                        }
                    }
                    final int fInbox = inbox, fSent = sent, fOther = other;
                    final long fMin = min, fMax = max;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            tvCount.setText(String.valueOf(all.size()));
                            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
                            String range;
                            if (all.isEmpty() || fMin == Long.MAX_VALUE) range = "暂无短信记录";
                            else range = f.format(new Date(fMin)) + " 至 " + f.format(new Date(fMax));
                            tvDetail.setText("收件 " + fInbox + " · 已发送 " + fSent + " · 草稿等其他 " + fOther + "\n时间跨度：" + range);
                        }
                    });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            tvDetail.setText("读取短信失败");
                            setStatus("读取短信失败：" + e.getMessage(), true);
                        }
                    });
                }
            }
        }).start();
    }

    // ---------------- 导出 ----------------

    private void onExportClick() {
        if (exporting) return;
        if (!hasSmsPermission()) {
            requestSms();
            return;
        }
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            return;
        }
        doExport();
    }

    private int currentScope() {
        int id = rgScope.getCheckedRadioButtonId();
        if (id == rbInbox.getId()) return 1;
        if (id == rbSent.getId()) return 2;
        return 0;
    }

    private static class SavedFile {
        String name;
        Uri uri;
        long size;
        SavedFile(String name, Uri uri, long size) { this.name = name; this.uri = uri; this.size = size; }
    }

    private void doExport() {
        exporting = true;
        btnExport.setEnabled(false);
        btnExport.setAlpha(0.6f);
        progress.setVisibility(View.VISIBLE);
        resultCard.setVisibility(View.GONE);
        shareUris.clear();
        setStatus("正在读取短信并生成文件…", false);
        final int scope = currentScope();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<SmsItem> all = SmsReader.readAll(getContentResolver());
                    List<SmsItem> list = new ArrayList<>();
                    for (SmsItem it : all) {
                        if (scope == 1 && it.type != 1) continue;
                        if (scope == 2 && it.type != 2) continue;
                        list.add(it);
                    }
                    String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(new Date());
                    byte[] csv = Exporter.toCsv(list);
                    byte[] html = Exporter.toHtml(list, new Date());
                    SavedFile fCsv = saveFile("短信备份_" + ts + ".csv", "text/csv", csv);
                    SavedFile fHtml = saveFile("短信备份_" + ts + ".html", "text/html", html);

                    final SavedFile fc = fCsv, fh = fHtml;
                    final int n = list.size();
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            finishExport(n, fc, fh);
                        }
                    });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            exporting = false;
                            btnExport.setEnabled(true);
                            btnExport.setAlpha(1f);
                            progress.setVisibility(View.GONE);
                            setStatus("导出失败：" + e.getMessage(), true);
                        }
                    });
                }
            }
        }).start();
    }

    private void finishExport(int count, SavedFile csv, SavedFile html) {
        exporting = false;
        btnExport.setEnabled(true);
        btnExport.setAlpha(1f);
        progress.setVisibility(View.GONE);
        setStatus("", false);

        StringBuilder sb = new StringBuilder();
        sb.append("共导出 ").append(count).append(" 条短信\n");
        sb.append("CSV：").append(csv.name).append("（").append(sizeText(csv.size)).append("）\n");
        sb.append("HTML：").append(html.name).append("（").append(sizeText(html.size)).append("）\n");
        sb.append("保存位置：").append(saveLocationText());
        tvResult.setText(sb.toString());
        resultCard.setVisibility(View.VISIBLE);

        if (csv.uri != null) shareUris.add(csv.uri);
        if (html.uri != null) shareUris.add(html.uri);
        btnShare.setVisibility(shareUris.isEmpty() ? View.GONE : View.VISIBLE);
        Toast.makeText(this, "已导出 " + count + " 条短信", Toast.LENGTH_SHORT).show();
    }

    private String sizeText(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.CHINA, "%.1f KB", b / 1024.0);
        return String.format(Locale.CHINA, "%.2f MB", b / 1048576.0);
    }

    private String saveLocationText() {
        if (Build.VERSION.SDK_INT >= 29) return "手机存储/Download/短信备份/";
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).getAbsolutePath() + "/短信备份/";
    }

    private SavedFile saveFile(String name, String mime, byte[] data) throws IOException {
        ContentResolver cr = getContentResolver();
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/短信备份");
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IOException("无法在 Download 目录创建文件");
            try (OutputStream os = cr.openOutputStream(uri)) {
                if (os == null) throw new IOException("无法写入文件");
                os.write(data);
                os.flush();
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, done, null, null);
            return new SavedFile(name, uri, data.length);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "短信备份");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("无法创建保存目录：" + dir.getAbsolutePath());
            File f = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(data);
                fos.flush();
            }
            return new SavedFile(name, null, data.length);
        }
    }

    private void shareResult() {
        if (shareUris.isEmpty()) return;
        try {
            Intent send = new Intent(Intent.ACTION_SEND_MULTIPLE);
            send.setType("*/*");
            send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "分享导出文件"));
        } catch (Exception e) {
            Toast.makeText(this, "分享失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}