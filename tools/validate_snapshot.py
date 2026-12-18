#!/usr/bin/env python3
"""Validate the bundled Quran asset without network access."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSET = ROOT / "app/src/main/assets/quran_data.json"
EXPECTED_SURAH_COUNT = 114
EXPECTED_AYAH_COUNT = 6236
EXPECTED_JUZ_COUNT = 30
EXPECTED_QURAN_JSON_COMMIT = "6523a9ad3b73bb7e8cb3a9cdf0ea774b8bab3123"
EXPECTED_KEMENAG_SHA256 = "01788dff3f4eeae066238f54a2f5ad111a088dd526fdd49fdbb780570c5d10c1"

raw = ASSET.read_bytes()
data = json.loads(raw.decode("utf-8"))
assert data["schemaVersion"] == 1
assert data["sourceQuranJsonCommit"] == EXPECTED_QURAN_JSON_COMMIT
assert data["sourceKemenagSnapshot"] == "data/kemenag/quran.json"
assert data["sourceKemenagSnapshotSha256"] == EXPECTED_KEMENAG_SHA256
assert len(data["surahs"]) == EXPECTED_SURAH_COUNT
assert len(data["juz"]) == EXPECTED_JUZ_COUNT
assert data["verseCount"] == EXPECTED_AYAH_COUNT

expected_global = 1
for surah_number, surah in enumerate(data["surahs"], start=1):
    assert surah["n"] == surah_number
    assert surah["latin"] and surah["arab"] and surah["meaning"]
    assert surah["verses"] == len(surah["ayahs"])
    for ayah_number, ayah in enumerate(surah["ayahs"], start=1):
        assert ayah["n"] == ayah_number
        assert ayah["global"] == expected_global
        assert 1 <= ayah["juz"] <= EXPECTED_JUZ_COUNT
        assert ayah["arab"] and ayah["latin"] and ayah["translation"]
        assert ayah["audio"].startswith("https://")
        expected_global += 1
assert expected_global - 1 == EXPECTED_AYAH_COUNT
assert data["surahs"][0]["ayahs"][0]["arab"] == "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ"
assert data["surahs"][0]["ayahs"][0]["translation"] == (
    "Dengan nama Allah Yang Maha Pengasih lagi Maha Penyayang."
)
assert data["surahs"][0]["ayahs"][1]["translation"] == (
    "Segala puji bagi Allah, Tuhan1) semesta alam"
)

for juz_number, juz in enumerate(data["juz"], start=1):
    assert juz["n"] == juz_number
    assert 1 <= juz["surah"] <= EXPECTED_SURAH_COUNT
    assert 1 <= juz["ayah"] <= data["surahs"][juz["surah"] - 1]["verses"]

print(
    f"OK: {EXPECTED_SURAH_COUNT} surahs, {EXPECTED_AYAH_COUNT} ayahs, "
    f"{EXPECTED_JUZ_COUNT} juz; asset={len(raw):,} bytes; "
    f"sha256={hashlib.sha256(raw).hexdigest()}"
)
