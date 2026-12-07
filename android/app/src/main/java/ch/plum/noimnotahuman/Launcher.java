package ch.plum.noimnotahuman;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Start screen: where the game data is, importing it, and starting the game. */
public class Launcher extends Activity {
    private static final int PICK_FOLDER = 1, PICK_PACK = 2, PICK_VK_DRIVER = 3, EXPORT_LOG = 4;
    static final String PREFS = "noimnotahuman";
    static final String PREF_FULL_RES = "full_res";
    private TextView status;
    private ProgressBar bar;
    private Button play, importBtn, packBtn, vkImportBtn, vkRemoveBtn, copyLogBtn, exportLogBtn;
    private Spinner vkSpinner;
    private List<VulkanDriverManager.Option> vkOptions;
    private boolean vkSpinnerBinding = false;
    private android.os.ParcelFileDescriptor packFd;
    private GameImporter importer;
    private final Handler ui = new Handler(Looper.getMainLooper());

    /** Where the game data is imported to (Launcher import, USB copy). */
    static File importDir(Activity a) { return new File(a.getExternalFilesDir(null), "game"); }
    /** Where Plum Hub's store puts the app's companion files (its OBB folder). */
    static File obbDir(Activity a) { return a.getObbDir(); }
    /** The game data the game runs from: the imported copy, else the Plum Hub download. */
    static File gameDir(Activity a) {
        File imp = importDir(a);
        if (GameImporter.installed(imp)) return imp;
        File obb = obbDir(a);
        if (obb != null && GameImporter.installed(obb)) return obb;
        return imp;
    }
    static File userDir(Activity a) { return new File(a.getExternalFilesDir(null), "user"); }

    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!isTaskRoot() && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish();
            return;
        }
        importDir(this).mkdirs();
        userDir(this).mkdirs();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(32), dp(28), dp(32), dp(28));
        col.setBackgroundColor(Color.rgb(16, 20, 18));

        TextView title = new TextView(this);
        title.setText(R.string.launcher_title);
        title.setTextColor(Color.rgb(218, 200, 140));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText(getString(BuildConfig.LAZY_JIT
                ? R.string.launcher_subtitle_lazy
                : R.string.launcher_subtitle_aot, BuildConfig.VERSION_NAME));
        sub.setTextColor(Color.rgb(165, 180, 168));
        sub.setPadding(0, 0, 0, dp(20));
        col.addView(sub);

        status = new TextView(this);
        status.setTextColor(Color.rgb(230, 232, 228));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        status.setPadding(0, 0, 0, dp(12));
        col.addView(status);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setVisibility(View.GONE);
        col.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        play = new Button(this);
        play.setText(R.string.btn_play);
        play.setOnClickListener(v -> startGame());
        importBtn = new Button(this);
        importBtn.setText(R.string.btn_pick_folder);
        importBtn.setOnClickListener(v -> pickFolder());
        packBtn = new Button(this);
        packBtn.setText(R.string.btn_pick_pack);
        packBtn.setOnClickListener(v -> pickPack());
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(play, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f));
        row.addView(importBtn, wp);
        row.addView(packBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        col.addView(row);

        CheckBox fullRes = new CheckBox(this);
        fullRes.setText(getString(R.string.opt_full_res, GameActivity.RENDER_MAX));
        fullRes.setTextColor(Color.rgb(230, 232, 228));
        fullRes.setPadding(dp(4), dp(12), 0, 0);
        fullRes.setChecked(getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(PREF_FULL_RES, false));
        fullRes.setOnCheckedChangeListener((v, on) ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(PREF_FULL_RES, on).apply());
        col.addView(fullRes);

        TextView vkLabel = new TextView(this);
        vkLabel.setText(R.string.vk_section_title);
        vkLabel.setTextColor(Color.rgb(218, 200, 140));
        vkLabel.setTypeface(Typeface.DEFAULT_BOLD);
        vkLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        vkLabel.setPadding(dp(4), dp(14), 0, dp(4));
        col.addView(vkLabel);

        vkSpinner = new Spinner(this);
        vkSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (view instanceof TextView) ((TextView) view).setTextColor(Color.rgb(230, 232, 228));
                if (vkSpinnerBinding || vkOptions == null || pos < 0 || pos >= vkOptions.size()) return;
                VulkanDriverManager.setMode(Launcher.this, PREFS, vkOptions.get(pos).mode);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        col.addView(vkSpinner);

        LinearLayout vkRow = new LinearLayout(this);
        vkRow.setOrientation(LinearLayout.HORIZONTAL);
        vkRow.setPadding(0, dp(6), 0, 0);
        vkImportBtn = new Button(this);
        vkImportBtn.setText(R.string.vk_btn_import);
        vkImportBtn.setOnClickListener(v -> pickVulkanDriver());
        vkRemoveBtn = new Button(this);
        vkRemoveBtn.setText(R.string.vk_btn_remove);
        vkRemoveBtn.setOnClickListener(v -> {
            VulkanDriverManager.removeCustomDriver(this, PREFS);
            refreshVulkanDriverUi();
            status.setText(R.string.vk_status_removed);
        });
        vkRow.addView(vkImportBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        vkRow.addView(vkRemoveBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        col.addView(vkRow);

        LinearLayout logRow = new LinearLayout(this);
        logRow.setOrientation(LinearLayout.HORIZONTAL);
        logRow.setPadding(0, dp(4), 0, 0);
        copyLogBtn = new Button(this);
        copyLogBtn.setText(R.string.btn_copy_log);
        copyLogBtn.setOnClickListener(v -> copyDiagnosticLog());
        exportLogBtn = new Button(this);
        exportLogBtn.setText(R.string.btn_export_log);
        exportLogBtn.setOnClickListener(v -> startExportLog());
        logRow.addView(copyLogBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        logRow.addView(exportLogBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        col.addView(logRow);
        refreshVulkanDriverUi();

        TextView help = new TextView(this);
        help.setTextColor(Color.rgb(150, 165, 154));
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        help.setPadding(0, dp(20), 0, 0);
        help.setText(getString(R.string.launcher_help,
                importDir(this).getAbsolutePath(),
                obbDir(this) != null ? obbDir(this).getAbsolutePath() : "Android/obb/ch.plum.noimnotahuman",
                userDir(this).getAbsolutePath()));
        col.addView(help);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Color.rgb(16, 20, 18));
        sv.addView(col);
        setContentView(sv);
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        if (play != null && importer == null) refresh();
    }

    private void refresh() {
        boolean ok = GameImporter.installed(gameDir(this));
        File pack = ok ? null : GameImporter.findPack(obbDir(this), GameImporter.HUB_FALLBACK);
        if (pack != null && importer == null) { unpack(pack, pack::delete); return; }
        play.setEnabled(ok);
        if (ok) {
            String src = getString(gameDir(this).equals(importDir(this))
                    ? R.string.source_imported : R.string.source_hub);
            if (BuildConfig.LAZY_JIT) {
                long cacheBytes = jitCacheBytes();
                status.setText(cacheBytes > 0
                        ? getString(R.string.status_found_jit_cached, src, cacheBytes / 1048576.0)
                        : getString(R.string.status_found_jit_cold, src));
            } else {
                status.setText(getString(R.string.status_found, src));
            }
        } else {
            status.setText(R.string.status_missing);
        }
    }

    private long jitCacheBytes() {
        File dir = new File(userDir(this), "jit_cache");
        File[] files = dir.listFiles();
        if (files == null) return 0;
        long sum = 0;
        for (File f : files) if (f.isFile()) sum += f.length();
        return sum;
    }

    private void unpack(File pack, Runnable afterwards) {
        play.setEnabled(false);
        importBtn.setEnabled(false);
        packBtn.setEnabled(false);
        bar.setVisibility(View.VISIBLE);
        importer = new GameImporter(this, obbDir(this), (file, done, total, bps) -> ui.post(() -> {
            bar.setProgress(total > 0 ? (int) (done * 1000 / total) : 0);
            String speed = bps > 0 ? getString(R.string.progress_speed, bps / 1e6) : "";
            status.setText(getString(R.string.status_unpacking, file, done / 1e9, total / 1e9, speed));
        }));
        final GameImporter imp = importer;
        final android.os.ParcelFileDescriptor pfd = packFd;
        new Thread(() -> {
            GameImporter.Result r;
            if (pfd != null) {
                try (java.io.FileInputStream fis = new java.io.FileInputStream(pfd.getFileDescriptor())) {
                    r = imp.extractPack(fis.getChannel(), afterwards);
                } catch (Exception e) {
                    r = new GameImporter.Result(false, getString(R.string.err_unpack_failed, e.getMessage()));
                }
            } else {
                r = imp.extractPack(pack, afterwards);
            }
            final GameImporter.Result res = r;
            ui.post(() -> {
                importer = null;
                if (packFd != null) { try { packFd.close(); } catch (Exception ignored) { } packFd = null; }
                bar.setVisibility(View.GONE);
                importBtn.setEnabled(true);
                packBtn.setEnabled(true);
                boolean ok = GameImporter.installed(gameDir(this));
                play.setEnabled(ok);
                status.setText(ok ? getString(R.string.status_ready_suffix, res.message) : res.message);
            });
        }, "unpack").start();
    }

    private void startGame() {
        startActivity(new Intent(this, GameActivity.class));
    }

    private void refreshVulkanDriverUi() {
        VulkanDriverManager.Config cfg = VulkanDriverManager.load(this, PREFS);
        vkOptions = VulkanDriverManager.buildOptions(this, cfg);
        String[] labels = new String[vkOptions.size()];
        int sel = 0;
        for (int i = 0; i < vkOptions.size(); i++) {
            labels[i] = vkOptions.get(i).label;
            if (vkOptions.get(i).mode.equals(cfg.mode)) sel = i;
        }
        vkSpinnerBinding = true;
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        vkSpinner.setAdapter(ad);
        vkSpinner.setSelection(sel, false);
        vkSpinnerBinding = false;
        vkRemoveBtn.setEnabled(VulkanDriverManager.hasCustomDriver(cfg));
    }

    private void pickVulkanDriver() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, PICK_VK_DRIVER);
    }

    private static String probeGpuLabel() {
        try {
            File f = new File("/sys/class/kgsl/kgsl-3d0/gpu_model");
            if (f.isFile() && f.canRead()) {
                try (BufferedReader br = new BufferedReader(new java.io.FileReader(f))) {
                    String line = br.readLine();
                    if (line != null && !line.trim().isEmpty()) return line.trim();
                }
            }
        } catch (Throwable ignored) {}
        String soc = Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : "";
        return (soc != null && !soc.isEmpty()) ? (Build.HARDWARE + " (" + soc + ")") : Build.HARDWARE;
    }

    private String buildDiagnosticLog(boolean fullForExport) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        VulkanDriverManager.Config cfg = VulkanDriverManager.load(this, PREFS);
        StringBuilder sb = new StringBuilder();
        sb.append("=== No, I'm not a Human Android Diagnostic Header ===\n");
        sb.append("APK: v").append(BuildConfig.VERSION_NAME).append(" (code ").append(BuildConfig.VERSION_CODE)
          .append(", ").append(BuildConfig.LAZY_JIT ? "Lazy JIT" : "AOT").append(")\n");
        sb.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
          .append(" (Android ").append(Build.VERSION.RELEASE).append(", API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("GPU: ").append(probeGpuLabel()).append("\n");
        sb.append("Vulkan Driver: ").append(VulkanDriverManager.describeActive(this, cfg)).append("\n");
        sb.append("Resolution: ").append(prefs.getBoolean(PREF_FULL_RES, false)
                ? "Native" : ("max " + GameActivity.RENDER_MAX + "px"))
          .append(" | JIT Cache: ").append(String.format(Locale.US, "%.1f MB", jitCacheBytes() / 1048576.0)).append("\n\n");
        File logFile = new File(userDir(this), "runtime.log");
        long maxBytes = fullForExport ? (4L * 1024L * 1024L) : (256L * 1024L);
        if (logFile.isFile() && logFile.length() > 0) {
            try (RandomAccessFile raf = new RandomAccessFile(logFile, "r")) {
                long len = raf.length();
                long start = Math.max(0L, len - maxBytes);
                raf.seek(start);
                byte[] buf = new byte[(int) (len - start)];
                raf.readFully(buf);
                sb.append(start > 0 ? "--- runtime.log tail ---\n" : "--- runtime.log ---\n");
                for (String line : new String(buf, StandardCharsets.UTF_8).split("\n")) {
                    if (line.contains("VirtualFree") || line.contains("DeleteCriticalSection")) continue;
                    sb.append(line).append('\n');
                }
            } catch (Throwable ignored) {}
        }
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-t", fullForExport ? "300" : "150",
                    "-s", "ninah:V", "NoImNotAHuman:V", "AndroidRuntime:E", "DEBUG:V"});
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                sb.append("--- logcat ---\n");
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            }
        } catch (Throwable ignored) {}
        return sb.toString();
    }

    private void copyDiagnosticLog() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("NoImNotAHuman Log", buildDiagnosticLog(false)));
        Toast.makeText(this, R.string.msg_log_copied, Toast.LENGTH_SHORT).show();
    }

    private void startExportLog() {
        String ts = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, "no-im-not-a-human-log-" + ts + ".txt");
        startActivityForResult(i, EXPORT_LOG);
    }

    private void pickPack() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "application/zip", "application/x-zip-compressed", "application/octet-stream" });
        startActivityForResult(i, PICK_PACK);
    }

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(i, PICK_FOLDER);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == EXPORT_LOG && res == RESULT_OK && data != null && data.getData() != null) {
            Uri outUri = data.getData();
            exportLogBtn.setEnabled(false);
            new Thread(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(outUri)) {
                    if (os == null) throw new java.io.IOException("cannot open output stream");
                    os.write(buildDiagnosticLog(true).getBytes(StandardCharsets.UTF_8));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String fErr = err;
                ui.post(() -> {
                    exportLogBtn.setEnabled(true);
                    if (fErr == null) {
                        Toast.makeText(this, R.string.msg_log_exported, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, getString(R.string.err_log_export_failed, fErr), Toast.LENGTH_LONG).show();
                    }
                });
            }, "ninah-log-export").start();
            return;
        }
        if (req == PICK_VK_DRIVER && res == RESULT_OK && data != null && data.getData() != null) {
            Uri doc = data.getData();
            vkImportBtn.setEnabled(false);
            new Thread(() -> {
                String okName = null, err = null;
                try { okName = VulkanDriverManager.importFromUri(this, PREFS, doc); }
                catch (Throwable t) { err = t.getMessage(); }
                final String fName = okName, fErr = err;
                ui.post(() -> {
                    vkImportBtn.setEnabled(true);
                    refreshVulkanDriverUi();
                    status.setText(fName != null
                            ? getString(R.string.vk_status_imported, fName)
                            : getString(R.string.vk_err_import_failed, String.valueOf(fErr)));
                });
            }, "ninah-vk-import").start();
            return;
        }
        if (req == PICK_PACK && res == RESULT_OK && data != null && data.getData() != null) {
            Uri doc = data.getData();
            try {
                packFd = getContentResolver().openFileDescriptor(doc, "r");
                if (packFd == null) { status.setText(R.string.err_pack_unreadable); return; }
                unpack(null, () -> {
                    try { android.provider.DocumentsContract.deleteDocument(getContentResolver(), doc); } catch (Exception ignored) { }
                });
            } catch (Exception e) {
                status.setText(getString(R.string.err_pack_unreadable_detail, e.getMessage()));
            }
            return;
        }
        if (req != PICK_FOLDER || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri tree = data.getData();
        play.setEnabled(false);
        importBtn.setEnabled(false);
        packBtn.setEnabled(false);
        bar.setVisibility(View.VISIBLE);
        importer = new GameImporter(this, importDir(this), (file, done, total, bps) -> ui.post(() -> {
            bar.setProgress(total > 0 ? (int) (done * 1000 / total) : 0);
            String speed = bps > 0 ? getString(R.string.progress_speed, bps / 1e6) : "";
            status.setText(getString(R.string.status_copying, file, done / 1e9, total / 1e9, speed));
        }));
        new Thread(() -> {
            GameImporter.Result r = importer.importTree(tree);
            ui.post(() -> {
                importer = null;
                bar.setVisibility(View.GONE);
                importBtn.setEnabled(true);
                packBtn.setEnabled(true);
                refresh();
                if (!r.ok || !GameImporter.installed(gameDir(this))) status.setText(r.message);
                else status.setText(getString(R.string.status_ready_suffix, r.message));
            });
        }, "import").start();
    }
}
