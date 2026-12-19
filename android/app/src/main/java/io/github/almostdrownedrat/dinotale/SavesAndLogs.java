// SavesAndLogs - the Back menu's Import / Export: Saves (export as one zip, import from such a zip with a restart)
// and Export log (this start's and the kept earlier starts' logcat). Taken from GTA 2 Recompiled for Android
// (almost-drowned-rat, Gta2Activity.java, 2026-12-05) - the same pages in all our Android ports.
// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.almostdrownedrat.dinotale;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

final class SavesAndLogs {
    private static final String TAG = "DinoTale";

    private SavesAndLogs() {}

    // ---- Saves: the game's saves are the app folder's saves/ (filesDir/saves, N64ModernRuntime's save folder).
    // Uninstalling deletes them, so they need a way out. Export = one zip of saves/ (entries "saves/..."), written
    // through the system file picker. Import = such a zip unpacked next to saves/ (STAGE), then a restart;
    // applyPendingSaves swaps it in at the next start, BEFORE the game runs. The saves an import replaces are
    // zipped to saves_backup/ first (the newest 5 kept).
    private static final String STAGE = ".saves_import";

    static File savesDir(Context c) { return new File(c.getFilesDir(), "saves"); }

    static SideMenu.Page savesPage(final TouchControls t) {
        return new SideMenu.Page() {
            public String title() { return "Saves"; }
            public List<SideMenu.Item> items() {
                List<SideMenu.Item> l = new ArrayList<>();
                l.add(new SideMenu.Item("Export saves (zip)...") {
                    @Override void run() {
                        t.menu().close();
                        t.pickCreate(TouchControls.PICK_SAVE_EXPORT, "application/zip", "DinoTale-saves-" + stamp() + ".zip");
                    }
                });
                l.add(new SideMenu.Item("Import saves (zip)...") {
                    @Override void run() { t.menu().close(); t.pickOpen(TouchControls.PICK_SAVE_IMPORT); }
                });
                l.add(new SideMenu.Item("(uninstalling the app deletes its saves - export them first)"));
                l.add(new SideMenu.Item("(an import restarts the game; the old saves go to saves_backup/)"));
                return l;
            }
        };
    }

    static void onSaveExport(TouchControls t, Uri u) {
        String err = exportSaves(t.activity(), u);
        t.message("Saves", err.isEmpty() ? "Your saves are exported. Keep the zip file somewhere safe (it is not "
                  + "deleted when the app is uninstalled)." : err);
    }

    static void onSaveImport(final TouchControls t, Uri u) {
        final Activity a = t.activity();
        String err = stageSaves(a, u);
        if (!err.isEmpty()) { t.message("Saves", err); return; }
        new android.app.AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Saves")
            .setMessage("The saves are ready. The game restarts now to use them; your current saves are kept as a "
                        + "backup in saves_backup/.")
            .setCancelable(false)
            .setPositiveButton("Restart now", (dlg, w) -> t.restartApp())
            .setNegativeButton("Cancel", (dlg, w) -> deleteTree(new File(a.getFilesDir(), STAGE)))
            .show();
    }

    private static String exportSaves(Context c, Uri u) {
        File saves = savesDir(c);
        if (countFiles(saves) == 0) return "There are no saves yet (start a game and save first).";
        try (OutputStream o = c.getContentResolver().openOutputStream(u, "wt")) {
            if (o == null) return "The file could not be written.";
            int n = zipSaves(saves, o);
            Log.i(TAG, "[SAVES] exported " + n + " files -> " + u);
            return "";
        } catch (Exception e) {
            Log.e(TAG, "[SAVES] export failed: " + e);
            return "The saves could not be exported: " + e.getMessage();
        }
    }

    private static int zipSaves(File saves, OutputStream out) throws IOException {
        int[] n = { 0 };
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(out)) {
            zipAdd(z, saves, "saves", n);
        }
        return n[0];
    }

    private static void zipAdd(java.util.zip.ZipOutputStream z, File f, String name, int[] n) throws IOException {
        if (f.isDirectory()) {
            z.putNextEntry(new java.util.zip.ZipEntry(name + "/"));
            z.closeEntry();
            File[] kids = f.listFiles();
            if (kids != null) {
                java.util.Arrays.sort(kids);
                for (File k : kids) zipAdd(z, k, name + "/" + k.getName(), n);
            }
            return;
        }
        java.util.zip.ZipEntry e = new java.util.zip.ZipEntry(name);
        e.setTime(f.lastModified());
        z.putNextEntry(e);
        java.nio.file.Files.copy(f.toPath(), z);
        z.closeEntry();
        n[0]++;
    }

    /** Import, step 1: the zip's "saves/..." entries into STAGE (only relative paths, at least one file). */
    private static String stageSaves(Context c, Uri u) {
        File stage = new File(c.getFilesDir(), STAGE);
        deleteTree(stage);
        stage.mkdirs();
        int n = 0;
        try (InputStream in = c.getContentResolver().openInputStream(u);
             java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(in)) {
            java.util.zip.ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                if (!name.startsWith("saves/")) continue;
                name = name.substring(6);
                if (name.isEmpty()) continue;
                File f = new File(stage, name);
                if (name.startsWith("/") || name.contains(":") || ("/" + name + "/").contains("/../")
                    || !f.getCanonicalPath().startsWith(stage.getCanonicalPath() + File.separator)) {
                    deleteTree(stage);
                    return "This zip file has paths outside its own folder - it is not a saves export.";
                }
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = z.read(buf)) > 0) o.write(buf, 0, r);
                }
                if (e.getTime() > 0) f.setLastModified(e.getTime());
                n++;
            }
        } catch (Exception ex) {
            deleteTree(stage);
            Log.e(TAG, "[SAVES] import failed: " + ex);
            return "The file could not be read as a zip: " + ex.getMessage();
        }
        if (n == 0) {
            deleteTree(stage);
            return "This zip file holds no saves. Please choose a file made with Export saves (DinoTale-saves-....zip).";
        }
        Log.i(TAG, "[SAVES] import staged: " + n + " files from " + u);
        return "";
    }

    /** Import, step 2 (MainActivity.onCreate, before the game): a staged import replaces saves/; the old one is
     *  zipped to saves_backup/ first. A failed backup leaves everything as it was. */
    static void applyPendingSaves(Context c) {
        File root = c.getFilesDir(), stage = new File(root, STAGE), saves = savesDir(c);
        if (!stage.exists()) return;
        if (countFiles(stage) == 0) { deleteTree(stage); return; }
        File bdir = new File(root, "saves_backup");
        if (saves.isDirectory()) {
            if (countFiles(saves) > 0) {
                bdir.mkdirs();
                File b = new File(bdir, "saves-before-import-" + stamp() + ".zip");
                try (OutputStream o = new FileOutputStream(b)) {
                    zipSaves(saves, o);
                } catch (IOException e) {
                    Log.e(TAG, "[SAVES] backup failed, import not applied: " + e);
                    b.delete();
                    return;
                }
                File[] old = bdir.listFiles((d, nm) -> nm.startsWith("saves-before-import-") && nm.endsWith(".zip"));
                if (old != null && old.length > 5) {
                    java.util.Arrays.sort(old);
                    for (int i = 0; i < old.length - 5; i++) old[i].delete();
                }
            }
            deleteTree(saves);
        }
        if (!stage.renameTo(saves)) Log.e(TAG, "[SAVES] import could not be moved into place");
        else Log.i(TAG, "[SAVES] import applied (old saves in " + bdir + ")");
    }

    // ---- Logs: every start runs `logcat --pid` of this process into <files>/data/logs/run_<stamp>.txt, written as it
    // goes (a crash keeps everything up to it); the newest LOG_KEEP starts stay. Export log writes the chosen one, or
    // all of them, with the device / driver lines on top.
    private static final int LOG_KEEP = 5;
    private static File sRunLog;
    private static File[] sLogSel;           // what Export log writes; null = everything

    private static File runLogDir(Context c) { return new File(c.getFilesDir(), "data/logs"); }

    static void startRunLog(Context c) {
        if (sRunLog != null) return;
        try {
            File d = runLogDir(c);
            d.mkdirs();
            File[] old = d.listFiles((dir, n) -> n.startsWith("run_") && n.endsWith(".txt"));
            if (old != null && old.length >= LOG_KEEP) {
                java.util.Arrays.sort(old, (a, b) -> a.getName().compareTo(b.getName()));
                for (int i = 0; i <= old.length - LOG_KEEP; i++) old[i].delete();
            }
            File f = new File(d, "run_" + stamp() + ".txt");
            sRunLog = f;
            new ProcessBuilder("logcat", "-v", "time", "--pid=" + android.os.Process.myPid())
                .redirectErrorStream(true).redirectOutput(f).start();
        } catch (Exception e) {
            Log.e(TAG, "[LOG] run log not started: " + e);
        }
    }

    private static File[] runLogs(Context c) {
        File[] r = runLogDir(c).listFiles((dir, n) -> n.startsWith("run_") && n.endsWith(".txt"));
        if (r == null) return new File[0];
        java.util.Arrays.sort(r, (a, b) -> b.getName().compareTo(a.getName()));   // newest first
        return r;
    }

    static SideMenu.Page logPage(final TouchControls t) {
        return new SideMenu.Page() {
            public String title() { return "Export log"; }
            public List<SideMenu.Item> items() {
                List<SideMenu.Item> l = new ArrayList<>();
                File[] runs = runLogs(t.activity());
                if (runs.length == 0) { l.add(new SideMenu.Item("There is no log yet.")); return l; }
                for (final File r : runs) {
                    String n = r.getName();         // run_yyyyMMdd-HHmmss.txt
                    String at = n.length() >= 23 ? n.substring(4, 8) + "-" + n.substring(8, 10) + "-" + n.substring(10, 12)
                        + " " + n.substring(13, 15) + ":" + n.substring(15, 17) + ":" + n.substring(17, 19) : n;
                    l.add(new SideMenu.Item("Run " + at + (r.equals(sRunLog) ? "  (this run)" : "") + "  - "
                                            + Math.max(1, r.length() >> 10) + " KB") {
                        @Override void run() { sLogSel = new File[] { r }; t.menu().close(); pick(t); }
                    });
                }
                if (runs.length > 1)
                    l.add(new SideMenu.Item("All " + runs.length + " logs") {
                        @Override void run() { sLogSel = null; t.menu().close(); pick(t); }
                    });
                l.add(new SideMenu.Item("(the newest " + LOG_KEEP + " starts are kept)"));
                return l;
            }
        };
    }

    private static void pick(TouchControls t) {
        t.pickCreate(TouchControls.PICK_LOG_EXPORT, "text/plain", "dinotale_log_" + stamp() + ".txt");
    }

    static void onLogExport(TouchControls t, Uri u) {
        String err = exportLog(t.activity(), u);
        t.message("Export log", err.isEmpty() ? "The log is exported. Please attach this file to your report." : err);
    }

    private static String exportLog(Context c, Uri u) {
        File[] logs = sLogSel != null ? sLogSel : runLogs(c);
        if (logs.length == 0 || !logs[0].exists()) return "There is no log yet.";
        String ver = "?";
        try { ver = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        String drv = GpuDriverInstaller.inUseName(c);
        try (OutputStream o = c.getContentResolver().openOutputStream(u, "wt")) {
            if (o == null) return "The file could not be written.";
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            ((android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
            String h = "DinoTale for Android " + ver + "\n"
                + "Device: " + Build.MANUFACTURER + " " + Build.MODEL
                + (Build.VERSION.SDK_INT >= 31 ? " (" + Build.SOC_MODEL + ")" : "") + ", Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Driver in use: " + (drv != null ? drv : "system") + "\n"
                + "RAM: " + (mi.totalMem >> 20) + " MB; free storage: " + (c.getFilesDir().getUsableSpace() >> 20) + " MB\n";
            o.write(h.getBytes());
            byte[] buf = new byte[65536];
            for (File r : logs) {
                o.write(("\n===== " + r.getName() + " =====\n").getBytes());
                try (InputStream in = new java.io.FileInputStream(r)) {
                    int n;
                    while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                }
            }
            Log.i(TAG, "[LOG] exported " + logs.length + " logs -> " + u);
            return "";
        } catch (Exception e) {
            Log.e(TAG, "[LOG] export failed: " + e);
            return "The log could not be exported: " + e.getMessage();
        }
    }

    // ---- helpers

    private static String stamp() {
        return new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
    }

    private static int countFiles(File f) {
        if (!f.isDirectory()) return f.isFile() ? 1 : 0;
        int n = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) n += countFiles(k);
        return n;
    }

    static void deleteTree(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }
}
