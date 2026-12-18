package com.ishar.quran;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Immutable reader for the bundled, offline Quran snapshot. */
final class QuranData {
    final List<Surah> surahs;
    final List<Juz> juz;
    final List<Ayah> ayahs;
    private final Map<String, Integer> indexByVerse;

    private QuranData(List<Surah> surahs, List<Juz> juz, List<Ayah> ayahs,
                      Map<String, Integer> indexByVerse) {
        this.surahs = Collections.unmodifiableList(surahs);
        this.juz = Collections.unmodifiableList(juz);
        this.ayahs = Collections.unmodifiableList(ayahs);
        this.indexByVerse = Collections.unmodifiableMap(indexByVerse);
    }

    static QuranData load(Context context) throws IOException {
        String json = readAsset(context, "quran_data.json");
        try {
            JSONObject root = new JSONObject(json);
            if (root.optInt("schemaVersion") != 1) {
                throw new IOException("Versi data Quran tidak didukung.");
            }
            JSONArray surahArray = root.getJSONArray("surahs");
            JSONArray juzArray = root.getJSONArray("juz");
            List<Surah> surahs = new ArrayList<>(surahArray.length());
            List<Ayah> ayahs = new ArrayList<>(root.optInt("verseCount", 6236));
            List<Juz> juz = new ArrayList<>(juzArray.length());
            Map<String, Integer> indexes = new HashMap<>();

            for (int i = 0; i < surahArray.length(); i++) {
                JSONObject source = surahArray.getJSONObject(i);
                int number = source.getInt("n");
                JSONArray ayahArray = source.getJSONArray("ayahs");
                List<Ayah> surahAyahs = new ArrayList<>(ayahArray.length());
                for (int j = 0; j < ayahArray.length(); j++) {
                    JSONObject item = ayahArray.getJSONObject(j);
                    Ayah ayah = new Ayah(
                            number,
                            item.getInt("n"),
                            item.getInt("global"),
                            item.getInt("juz"),
                            item.optInt("page", 0),
                            item.optInt("ruku", 0),
                            item.getString("arab"),
                            item.getString("latin"),
                            item.getString("translation"),
                            item.getString("audio")
                    );
                    surahAyahs.add(ayah);
                    indexes.put(key(number, ayah.number), ayahs.size());
                    ayahs.add(ayah);
                }
                if (source.getInt("verses") != surahAyahs.size()) {
                    throw new IOException("Jumlah ayat Surah " + number + " tidak cocok.");
                }
                surahs.add(new Surah(
                        number,
                        source.getString("arab"),
                        source.getString("latin"),
                        source.getString("meaning"),
                        source.getInt("verses"),
                        source.optString("revelation", ""),
                        Collections.unmodifiableList(surahAyahs)
                ));
            }

            for (int i = 0; i < juzArray.length(); i++) {
                JSONObject item = juzArray.getJSONObject(i);
                juz.add(new Juz(item.getInt("n"), item.getInt("surah"), item.getInt("ayah")));
            }
            int expected = root.optInt("verseCount", ayahs.size());
            if (surahs.size() != 114 || ayahs.size() != expected || juz.size() != 30) {
                throw new IOException("Snapshot Quran tidak lengkap.");
            }
            return new QuranData(surahs, juz, ayahs, indexes);
        } catch (IOException error) {
            throw error;
        } catch (Exception error) {
            throw new IOException("Snapshot Quran tidak dapat dibaca.", error);
        }
    }

    int indexOf(int surah, int ayah) {
        Integer index = indexByVerse.get(key(surah, ayah));
        return index == null ? -1 : index;
    }

    Surah surah(int number) {
        if (number < 1 || number > surahs.size()) return null;
        return surahs.get(number - 1);
    }

    private static String key(int surah, int ayah) {
        return surah + ":" + ayah;
    }

    private static String readAsset(Context context, String filename) throws IOException {
        try (InputStream input = context.getAssets().open(filename);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toString(StandardCharsets.UTF_8.name());
        }
    }

    static final class Surah {
        final int number;
        final String arabicName;
        final String latinName;
        final String meaning;
        final int verseCount;
        final String revelation;
        final List<Ayah> ayahs;

        Surah(int number, String arabicName, String latinName, String meaning,
              int verseCount, String revelation, List<Ayah> ayahs) {
            this.number = number;
            this.arabicName = arabicName;
            this.latinName = latinName;
            this.meaning = meaning;
            this.verseCount = verseCount;
            this.revelation = revelation;
            this.ayahs = ayahs;
        }
    }

    static final class Ayah {
        final int surahNumber;
        final int number;
        final int globalNumber;
        final int juzNumber;
        final int pageNumber;
        final int rukuNumber;
        final String arabic;
        final String transliteration;
        final String translation;
        final String audioUrl;

        Ayah(int surahNumber, int number, int globalNumber, int juzNumber,
             int pageNumber, int rukuNumber, String arabic, String transliteration,
             String translation, String audioUrl) {
            this.surahNumber = surahNumber;
            this.number = number;
            this.globalNumber = globalNumber;
            this.juzNumber = juzNumber;
            this.pageNumber = pageNumber;
            this.rukuNumber = rukuNumber;
            this.arabic = arabic;
            this.transliteration = transliteration;
            this.translation = translation;
            this.audioUrl = audioUrl;
        }
    }

    static final class Juz {
        final int number;
        final int startSurah;
        final int startAyah;

        Juz(int number, int startSurah, int startAyah) {
            this.number = number;
            this.startSurah = startSurah;
            this.startAyah = startAyah;
        }
    }
}
