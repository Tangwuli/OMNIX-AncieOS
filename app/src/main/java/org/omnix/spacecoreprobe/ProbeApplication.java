package org.omnix.spacecoreprobe;

import android.app.Application;
import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

public final class ProbeApplication extends Application {
    public static final String PREFS = "probe_diagnostics";
    public static final String STAGE = "last_stage";
    @Override public void onCreate() {
        super.onCreate();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter(); error.printStackTrace(new PrintWriter(sw));
                String body = "Thread: " + thread.getName() + "\nStage: " + getSharedPreferences(PREFS, 0).getString(STAGE, "unknown") + "\n\n" + sw;
                File f = new File(getFilesDir(), "last-crash.txt");
                try (FileOutputStream out = new FileOutputStream(f)) { out.write(body.getBytes("UTF-8")); }
                Log.e("SpaceCoreProbe", body);
            } catch (Throwable ignored) { }
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        });
    }
    public static void setStage(Context c, String stage) {
        c.getSharedPreferences(PREFS, 0).edit().putString(STAGE, stage).commit();
    }
}
