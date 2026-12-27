package org.omnix.spacecoreprobe;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.fvbox.lib.FCore;
import com.fvbox.lib.common.pm.InstallResult;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_APK = 7001;
    private static final int USER_ID = 0;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView status;
    private volatile boolean sdkReady = false;
    private volatile String lastPackage;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(20, 24, 20, 20);
            root.setBackgroundColor(0xff101827);
            TextView title = new TextView(this);
            title.setText("AncieOS · SpaceCore SDK Probe");
            title.setTextColor(0xffffffff); title.setTextSize(21); title.setGravity(Gravity.CENTER);
            root.addView(title, new LinearLayout.LayoutParams(-1, -2));
            TextView sub = new TextView(this);
            sub.setText("安全启动模式：启动时不加载 SpaceCore。先确认界面正常，再手动初始化 SDK。");
            sub.setTextColor(0xffb8c5d8); sub.setTextSize(14); sub.setPadding(0, 14, 0, 14);
            root.addView(sub);
            addButton(root, "1 · 初始化 SpaceCore SDK", v -> initializeSdk());
            addButton(root, "查看上次异常记录", v -> showLastCrash());
            addButton(root, "2 · 选择 APK 文件", v -> pickApk());
            addButton(root, "3 · 安装到 SpaceCore 沙盒", v -> installSelected());
            addButton(root, "4 · 启动最近导入的应用", v -> launchSelected());
            addButton(root, "5 · 查询沙盒已安装应用", v -> refreshInstalled());
            addButton(root, "6 · 停止最近启动的应用", v -> stopSelected());
            status = new TextView(this);
            status.setTextColor(0xffe4ebf5); status.setTextSize(13); status.setPadding(0, 18, 0, 0);
            String previous = getSharedPreferences(ProbeApplication.PREFS, 0).getString(ProbeApplication.STAGE, "首次启动");
            status.setText("应用界面已启动。\nSpaceCore 尚未初始化。\n上次阶段：" + previous);
            ProbeApplication.setStage(this, "界面启动正常；等待手动初始化");
            ScrollView scroll = new ScrollView(this); scroll.addView(status);
            root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            setContentView(root);
            Log.i("SpaceCoreProbe", "Activity UI created; SDK intentionally not touched");
        } catch (Throwable t) {
            Log.e("SpaceCoreProbe", "UI startup failed", t);
            throw t;
        }
    }

    private void addButton(LinearLayout root, String label, View.OnClickListener click) {
        Button b = new Button(this); b.setText(label); b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = 5;
        root.addView(b, lp);
    }
    private void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }
    private String errorText(String stage, Throwable t) {
        StringWriter sw = new StringWriter(); t.printStackTrace(new PrintWriter(sw));
        Log.e("SpaceCoreProbe", stage, t);
        return stage + "\n" + t.getClass().getName() + ": " + t.getMessage() + "\n\n" + sw;
    }
    private void initializeSdk() {
        if (sdkReady) { setStatus("SpaceCore 已初始化。"); return; }
        ProbeApplication.setStage(this, "FCore 初始化中");
        setStatus("正在初始化 SpaceCore…（若进程异常退出，下次启动可查看上次阶段）");
        worker.execute(() -> {
            try {
                FCore core = FCore.get();
                core.init(getApplicationContext());
                core.setAllowSystemInteraction(true);
                sdkReady = true;
                ProbeApplication.setStage(this, "FCore 初始化完成");
                setStatus("SpaceCore 初始化调用成功。\nCore version: " + FCore.CORE_VERSION);
            } catch (Throwable t) { ProbeApplication.setStage(this, "FCore 初始化抛出异常"); setStatus(errorText("SpaceCore 初始化失败", t)); }
        });
    }
    private boolean requireSdk() {
        if (sdkReady) return true;
        setStatus("请先点击‘初始化 SpaceCore SDK’。"); return false;
    }

    private void showLastCrash() {
        try {
            File f = new File(getFilesDir(), "last-crash.txt");
            if (!f.isFile()) { setStatus("没有捕获到 Java 崩溃记录。上次阶段：" + getSharedPreferences(ProbeApplication.PREFS, 0).getString(ProbeApplication.STAGE, "unknown")); return; }
            byte[] b = new byte[(int)Math.min(f.length(), 24000)];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { in.read(b); }
            setStatus(new String(b, "UTF-8"));
        } catch (Throwable t) { setStatus(errorText("读取崩溃记录失败", t)); }
    }

    private void pickApk() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("application/vnd.android.package-archive");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, PICK_APK);
    }
    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != PICK_APK || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        worker.execute(() -> {
            try {
                File f = selectedFile();
                try (InputStream in = getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[65536]; int n; while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                setStatus("APK 已选择：" + f.getName() + "\n大小：" + f.length() + " bytes");
            } catch (Throwable t) { setStatus(errorText("读取 APK 失败", t)); }
        });
    }
    private File selectedFile() { return new File(getCacheDir(), "selected-test.apk"); }
    private void installSelected() {
        if (!requireSdk()) return;
        worker.execute(() -> {
            try {
                File f = selectedFile();
                if (!f.isFile()) { setStatus("请先选择 APK 文件。"); return; }
                setStatus("正在安装到沙盒…");
                InstallResult r = FCore.get().installPackageAsUser(f, USER_ID);
                if (r != null && r.getSuccess()) {
                    lastPackage = r.getPackageName();
                    setStatus("安装成功\n包名：" + lastPackage + "\n" + r.getMsg());
                } else setStatus("安装失败\n" + (r == null ? "InstallResult=null" : r.toString()));
            } catch (Throwable t) { setStatus(errorText("安装异常", t)); }
        });
    }
    private void launchSelected() {
        if (!requireSdk()) return;
        worker.execute(() -> {
            try {
                if (lastPackage == null) { setStatus("尚无最近安装的包名。先安装 APK。"); return; }
                FCore.get().launchApk(lastPackage, USER_ID);
                setStatus("已调用 launchApk：" + lastPackage);
            } catch (Throwable t) { setStatus(errorText("启动异常", t)); }
        });
    }
    private void refreshInstalled() {
        if (!requireSdk()) return;
        worker.execute(() -> {
            try {
                java.util.List<?> list = FCore.get().getInstalledApplications(USER_ID);
                setStatus("Core version: " + FCore.CORE_VERSION + "\n沙盒已安装应用数：" + (list == null ? "null" : list.size()));
            } catch (Throwable t) { setStatus(errorText("查询异常", t)); }
        });
    }
    private void stopSelected() {
        if (!requireSdk()) return;
        worker.execute(() -> {
            try {
                if (lastPackage == null) { setStatus("没有最近启动的包名。"); return; }
                FCore.get().stopPackage(lastPackage, USER_ID);
                setStatus("已停止：" + lastPackage);
            } catch (Throwable t) { setStatus(errorText("停止异常", t)); }
        });
    }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
}
