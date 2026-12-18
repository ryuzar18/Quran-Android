package com.ishar.quran;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Offline per-Surah audio in internal storage, one folder per reciter edition:
 * files/audio/&lt;edition&gt;/&lt;surah&gt;/&lt;global&gt;.mp3.
 *
 * Migration: Alafasy downloads from 1.1.0–2.0.1 already live at the legacy
 * files/audio/&lt;surah&gt;/&lt;global&gt;.mp3 with no edition folder. That path IS the
 * ar.alafasy folder now — legacy files are counted, played and never
 * re-downloaded or deleted by the migration. Other editions get their own
 * folder; switching reciter never deletes another reciter's downloads.
 * Downloads run on one background thread, skip complete files, clean partials,
 * and can be cancelled. Playback prefers a local file when present.
 */
final class AudioDownloads {
    interface Listener {
        void onProgress(int surahNumber, int doneAyahs, int totalAyahs);
        void onFinished(int surahNumber, boolean success, boolean cancelled);
    }

    private final File root;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);
    private volatile int downloadingSurah = -1;
    private volatile String edition = Reciters.DEFAULT_EDITION;

    AudioDownloads(Context context) {
        this(context.getFilesDir());
    }

    /** Test-only: point the store at a scratch directory. */
    AudioDownloads(File filesDir) {
        root = new File(filesDir, "audio");
    }

    void setEdition(String edition) {
        this.edition = Reciters.sanitize(edition);
    }

    String getEdition() {
        return edition;
    }

    /**
     * Folder holding one edition's files. Alafasy keeps the legacy root so
     * pre-2.0.2 downloads stay valid without being moved or re-downloaded.
     */
    static File editionRoot(File audioRoot, String edition) {
        if (Reciters.DEFAULT_EDITION.equals(edition)) return audioRoot;
        return new File(audioRoot, edition);
    }

    /** File for one ayah under a given edition (pure, unit-tested incl. migration). */
    static File fileFor(File audioRoot, String edition, QuranData.Ayah ayah) {
        return new File(new File(editionRoot(audioRoot, edition), String.valueOf(ayah.surahNumber)),
                ayah.globalNumber + ".mp3");
    }

    File localFile(QuranData.Ayah ayah) {
        File file = fileFor(root, edition, ayah);
        return isUsable(file) ? file : null;
    }

    private File fileFor(QuranData.Ayah ayah) {
        return fileFor(root, edition, ayah);
    }

    private static boolean isUsable(File file) {
        return file.isFile() && file.length() > 1024;
    }

    int downloadedCount(QuranData.Surah surah) {
        return downloadedCount(surah, edition);
    }

    static int downloadedCount(File audioRoot, String edition, QuranData.Surah surah) {
        int count = 0;
        for (QuranData.Ayah ayah : surah.ayahs) {
            if (isUsable(fileFor(audioRoot, edition, ayah))) count++;
        }
        return count;
    }

    int downloadedCount(QuranData.Surah surah, String edition) {
        return downloadedCount(root, edition, surah);
    }

    boolean isComplete(QuranData.Surah surah) {
        return downloadedCount(surah) == surah.verseCount;
    }

    boolean isComplete(QuranData.Surah surah, String edition) {
        return downloadedCount(surah, edition) == surah.verseCount;
    }

    boolean isDownloading(int surahNumber) {
        return downloadingSurah == surahNumber;
    }

    /** True while the download-everything job runs (downloadingSurah == 0). */
    boolean isDownloadingAll() {
        return downloadingSurah == 0;
    }

    int totalDownloadedCount(java.util.List<QuranData.Surah> surahs) {
        return totalDownloadedCount(surahs, edition);
    }

    int totalDownloadedCount(java.util.List<QuranData.Surah> surahs, String edition) {
        int count = 0;
        for (QuranData.Surah surah : surahs) count += downloadedCount(surah, edition);
        return count;
    }

    boolean isBusy() {
        return downloadingSurah != -1;
    }

    void download(QuranData.Surah surah, Listener listener) {
        download(surah, edition, listener);
    }

    void download(QuranData.Surah surah, String edition, Listener listener) {
        if (isBusy()) return;
        cancelRequested.set(false);
        downloadingSurah = surah.number;
        executor.execute(() -> {
            boolean success = true;
            int done = 0;
            try {
                File dir = new File(editionRoot(root, edition), String.valueOf(surah.number));
                if (!dir.exists() && !dir.mkdirs()) throw new IOException("mkdir");
                for (QuranData.Ayah ayah : surah.ayahs) {
                    if (cancelRequested.get()) break;
                    File target = fileFor(root, edition, ayah);
                    if (!isUsable(target)) {
                        downloadOne(Reciters.audioUrl(edition, ayah.globalNumber), target);
                    }
                    done++;
                    listener.onProgress(surah.number, done, surah.verseCount);
                }
            } catch (IOException error) {
                success = false;
            }
            boolean cancelled = cancelRequested.get();
            downloadingSurah = -1;
            if (cancelled) cleanPartFiles();
            listener.onFinished(surah.number, success && !cancelled, cancelled);
        });
    }

    private void downloadOne(String url, File target) throws IOException {
        File partial = new File(target.getParentFile(), target.getName() + ".part");
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + connection.getResponseCode());
            }
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(partial)) {
                byte[] buffer = new byte[16 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (cancelRequested.get()) {
                        output.close();
                        //noinspection ResultOfMethodCallIgnored
                        partial.delete();
                        return;
                    }
                    output.write(buffer, 0, count);
                }
            }
            if (!isUsable(partial) || !partial.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                partial.delete();
                throw new IOException("Berkas unduhan tidak utuh");
            }
        } finally {
            connection.disconnect();
        }
    }

    void cancel() {
        cancelRequested.set(true);
    }

    /** Delete every stray ".part" file left by an interrupted download. */
    void cleanPartFiles() {
        cleanPartFiles(root);
    }

    static void cleanPartFiles(File file) {
        if (file == null || !file.exists()) return;
        if (file.isFile()) {
            if (file.getName().endsWith(".part")) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
            return;
        }
        File[] children = file.listFiles();
        if (children != null) for (File child : children) cleanPartFiles(child);
    }

    void deleteSurah(QuranData.Surah surah) {
        deleteSurah(surah, edition);
    }

    void deleteSurah(QuranData.Surah surah, String edition) {
        deleteTree(new File(editionRoot(root, edition), String.valueOf(surah.number)));
    }

    /** Delete one reciter's downloads only; other reciters are untouched. */
    void deleteEdition(String edition) {
        if (Reciters.DEFAULT_EDITION.equals(edition)) {
            // Alafasy lives in the legacy root: delete only its per-surah folders,
            // never another edition's folder sitting next to them.
            File[] children = root.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (child.isDirectory() && child.getName().matches("[0-9]+")) deleteTree(child);
                }
            }
        } else {
            deleteTree(new File(root, edition));
        }
    }

    void deleteAll() {
        deleteTree(root);
    }

    long totalBytes() {
        return treeBytes(root);
    }

    long totalBytes(String edition) {
        if (Reciters.DEFAULT_EDITION.equals(edition)) {
            // Alafasy shares the legacy root with other editions' folders:
            // count only the numeric per-surah folders, not sibling editions.
            long total = 0;
            File[] children = root.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (child.isDirectory() && child.getName().matches("[0-9]+")) {
                        total += treeBytes(child);
                    }
                }
            }
            return total;
        }
        return treeBytes(editionRoot(root, edition));
    }

    /** Bytes of one Surah's files for one edition (0 when nothing downloaded). */
    long surahBytes(QuranData.Surah surah, String edition) {
        return treeBytes(new File(editionRoot(root, edition), String.valueOf(surah.number)));
    }

    private static long treeBytes(File file) {
        if (file == null || !file.exists()) return 0;
        if (file.isFile()) return file.getName().endsWith(".part") ? 0 : file.length();
        long total = 0;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) total += treeBytes(child);
        return total;
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    interface AllListener {
        void onProgress(int surahNumber, int doneAyahs, int totalAyahs);
        void onFinished(boolean success, boolean cancelled);
    }

    /** Downloads every ayah of every surah in order, skipping complete files. */
    void downloadAll(java.util.List<QuranData.Surah> surahs, AllListener listener) {
        downloadAll(surahs, edition, listener);
    }

    void downloadAll(java.util.List<QuranData.Surah> surahs, String edition, AllListener listener) {
        if (isBusy()) return;
        cancelRequested.set(false);
        downloadingSurah = 0;
        executor.execute(() -> {
            boolean success = true;
            int total = 0;
            for (QuranData.Surah surah : surahs) total += surah.verseCount;
            int done = 0;
            try {
                for (QuranData.Surah surah : surahs) {
                    File dir = new File(editionRoot(root, edition), String.valueOf(surah.number));
                    if (!dir.exists() && !dir.mkdirs()) throw new IOException("mkdir");
                    for (QuranData.Ayah ayah : surah.ayahs) {
                        if (cancelRequested.get()) break;
                        File target = fileFor(root, edition, ayah);
                        if (!isUsable(target)) {
                            downloadOne(Reciters.audioUrl(edition, ayah.globalNumber), target);
                        }
                        done++;
                        if (done % 5 == 0 || done == total) {
                            listener.onProgress(surah.number, done, total);
                        }
                    }
                    if (cancelRequested.get()) break;
                }
            } catch (IOException error) {
                success = false;
            }
            boolean cancelled = cancelRequested.get();
            downloadingSurah = -1;
            if (cancelled) cleanPartFiles();
            listener.onFinished(success && !cancelled, cancelled);
        });
    }
}
