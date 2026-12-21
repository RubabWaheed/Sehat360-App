"""Cough data prep: COUGHVID (Zenodo 4048312, CC BY 4.0, public_dataset.zip ~951 MB) -> YAMNet score features.

Setup:
  1. Download public_dataset.zip from Zenodo, unzip to  data/coughvid/public_dataset/
  2. Install ffmpeg (needed once to turn the .webm/.ogg recordings into 16 kHz wav) and make sure
     `ffmpeg -version` works.
  3. Download yamnet.tflite (Apache-2.0) from
     https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet  -> weights/yamnet.tflite
  4. python prepare_cough.py

Label rule (a PATTERN, never a disease), default COUGH_LABELS=status:
  normal_pattern  (0) : status == healthy
  unusual_pattern (1) : status == symptomatic or COVID-19
  (COUGH_LABELS=experts uses the expert majority instead; only ~100 recordings qualify.)
  Only cough_detected >= 0.8; at most MAX_PER_CLASS (1500) recordings per class.

Subject id: COUGHVID has none, so a proxy key (age, gender, latitude, longitude) is used to keep one
person in one split. This is approximate and must be written as a limitation in the report.
"""
import os, subprocess, sys, glob
import numpy as np
import pandas as pd
import tensorflow as tf
from audio_utils import load_wav_16k, cough_events, windows_around
from common import group_split, set_seed

ROOT = "data/coughvid/public_dataset"
WAV = "data/coughvid/wav"
OUT = "data/cough_features.npz"


def yamnet_scores(interp, win):
    i = interp.get_input_details()[0]
    o = interp.get_output_details()[0]
    interp.set_tensor(i["index"], win.reshape(i["shape"]).astype(np.float32))
    interp.invoke()
    return interp.get_tensor(o["index"]).reshape(-1)           # 521 AudioSet scores


def make_labels(m, source="status", max_per_class=1500, seed=42):
    """Return the table with columns uuid, subject, label (0 normal pattern, 1 unusual pattern).
    source="status": healthy -> 0, symptomatic / COVID-19 -> 1 (self-reported, noisy but large).
    source="experts": expert majority (needs >= 2 experts that agree)."""
    m = m.copy()
    m["cough_detected"] = pd.to_numeric(m["cough_detected"], errors="coerce")
    m = m[m.cough_detected >= 0.8]
    if source == "status":
        lab = m["status"].map({"healthy": 0, "symptomatic": 1, "COVID-19": 1})
    else:
        diag_cols = [c for c in m.columns if c.startswith("diagnosis_")]

        def one(row):
            v = [str(row[c]).strip() for c in diag_cols if pd.notna(row[c])]
            if len(v) < 2:
                return None
            h = sum(x == "healthy_cough" for x in v)
            o = len(v) - h
            return 0 if (h >= 2 and h > o) else 1 if (o >= 2 and o > h) else None
        lab = m.apply(one, axis=1)
    m["label"] = lab
    m = m.dropna(subset=["label"]).copy()
    m["label"] = m.label.astype(int)
    # one person must stay in one split: proxy key only when ALL four fields exist, otherwise unique
    key_cols = [c for c in ("age", "gender", "latitude", "longitude") if c in m.columns]
    full = m[key_cols].notna().all(axis=1) if key_cols else pd.Series(False, index=m.index)
    proxy = m[key_cols].apply(lambda r: "_".join(map(str, r)), axis=1) if key_cols else m.uuid
    m["subject"] = proxy.where(full, m.uuid)
    parts = [g.sample(min(len(g), max_per_class), random_state=seed) for _, g in m.groupby("label")]
    return pd.concat(parts)[["uuid", "subject", "label"]].reset_index(drop=True)


def main():
    set_seed()
    meta_path = os.path.join(ROOT, "metadata_compiled.csv")
    if not os.path.exists(meta_path):
        sys.exit(f"Missing {meta_path}. See the header of this file.")
    source = os.environ.get("COUGH_LABELS", "status")
    m = make_labels(pd.read_csv(meta_path), source, int(os.environ.get("MAX_PER_CLASS", "1500")))
    print("labelled recordings:", len(m), m.label.value_counts().to_dict(), "(label source:", source + ")")

    os.makedirs(WAV, exist_ok=True)
    interp = tf.lite.Interpreter(model_path="weights/yamnet.tflite")
    interp.allocate_tensors()
    feats, rows = [], []
    for n, (_, r) in enumerate(m.iterrows()):
        if n % 200 == 0:
            print("processed", n, "of", len(m), flush=True)
        wav = os.path.join(WAV, r.uuid + ".wav")
        if not os.path.exists(wav):
            src = [p for p in glob.glob(os.path.join(ROOT, r.uuid + ".*")) if not p.endswith(".json")]
            if not src:
                continue
            res = subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", src[0], "-ar", "16000",
                                  "-ac", "1", wav])
            if res.returncode != 0:
                continue
        try:
            x = load_wav_16k(wav)
        except Exception:
            continue
        if len(x) < 8000 or np.abs(x).max() < 1e-3:
            continue
        x = x / (np.abs(x).max() + 1e-9) * 0.9                  # peak-normalise (the app does the same)
        for w in windows_around(x, cough_events(x))[:4]:
            feats.append(yamnet_scores(interp, w))
            rows.append((r.uuid, r.subject, r.label))
    df = pd.DataFrame(rows, columns=["uuid", "subject", "label"])
    df = group_split(df, "subject", "label")
    np.savez_compressed(OUT, X=np.array(feats, dtype=np.float32), uuid=df.uuid.values,
                        y=df.label.values, split=df.split.values)
    with open("data/dataset_report_cough.md", "w") as f:
        f.write("# Cough dataset report\n\nCOUGHVID (CC BY 4.0). Label source: " + source + "\n\n")
        f.write("Counts are WINDOWS per split and class (0 normal pattern, 1 unusual pattern):\n\n")
        f.write(pd.crosstab(df.split, df.label).to_string() + "\n\n")
        f.write("Limits: crowd-sourced phone audio, self-reported status labels (noisy), no subject id "
                "(proxy key used). The model reports a pattern only, never a disease.\n")
    print(pd.crosstab(df.split, df.label))


if __name__ == "__main__":
    main()
