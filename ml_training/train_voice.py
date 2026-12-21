"""Voice wellness pattern (Calm / Tired / Stressed) -> voice_wellness.tflite

Data: RAVDESS speech (Zenodo 1188976, CC BY-NC-SA 4.0 = non-commercial use only, fine for a student project).
  Download Audio_Speech_Actors_01-24.zip, unzip to  data/ravdess/Actor_01 ... Actor_24 .
Filename 03-01-EE-II-SS-RR-AA.wav : EE = emotion. Mapping used (my choice, state it in the report):
  01 neutral, 02 calm   -> calm
  04 sad                -> tired   (low energy, slow)
  05 angry, 06 fearful  -> stressed (high arousal)
  03 happy, 07 disgust, 08 surprised are NOT used.
Acted emotion is not real stress or tiredness. The app must call this a wellness signal only.
Split by ACTOR (24 actors): the same person is never in two sets.

The standardisation is inside the model, so the app feeds the 5 RAW features from voice_features.py
(ported to Java exactly):  mean_pitch_hz, pitch_var_pct, energy_var_db, pause_ratio, syllable_rate.
"""
import datetime, glob, os, sys
import numpy as np
import pandas as pd
import tensorflow as tf
from tensorflow.keras import layers, models
from audio_utils import load_wav_16k
from voice_features import extract, FEATURE_NAMES
from common import (set_seed, class_weights, group_split, save_confusion_png, tflite_io,
                    merge_model_info, write_json)

CLASSES = ["calm", "tired", "stressed"]
MAP = {"01": 0, "02": 0, "04": 1, "05": 2, "06": 2}


def build_table():
    rows = []
    for p in sorted(glob.glob("data/ravdess/Actor_*/*.wav")):
        parts = os.path.basename(p)[:-4].split("-")
        if len(parts) != 7 or parts[2] not in MAP or parts[0] != "03":
            continue
        f = extract(load_wav_16k(p))
        if f is None:
            continue
        rows.append(dict(file=p, actor=parts[6], label=MAP[parts[2]], **dict(zip(FEATURE_NAMES, f.tolist()))))
    return pd.DataFrame(rows)


def multi_metrics(y, pred):
    from sklearn.metrics import accuracy_score, f1_score, confusion_matrix
    return {"n": int(len(y)), "accuracy": float(accuracy_score(y, pred)),
            "macro_f1": float(f1_score(y, pred, average="macro")),
            "confusion_matrix": confusion_matrix(y, pred, labels=[0, 1, 2]).tolist()}


def main():
    set_seed()
    df = build_table()
    if df.empty:
        sys.exit("No usable RAVDESS files under data/ravdess/Actor_*/ . See the header of this file.")
    df = group_split(df, "actor", "label")
    df.to_csv("data/voice_split.csv", index=False)
    print(pd.crosstab(df.split, df.label))
    X = df[FEATURE_NAMES].values.astype(np.float32)
    y = df.label.values
    tr, va, te = (df.split == "train").values, (df.split == "val").values, (df.split == "test").values

    norm = layers.Normalization(axis=-1)
    norm.adapt(X[tr])                                            # mean/std from TRAIN only
    inp = layers.Input((5,))
    h = norm(inp)
    h = layers.Dense(32, activation="relu")(h)
    h = layers.Dropout(0.2)(h)
    h = layers.Dense(16, activation="relu")(h)
    out = layers.Dense(3, activation="softmax")(h)
    model = models.Model(inp, out)
    model.compile(tf.keras.optimizers.Adam(3e-3), "sparse_categorical_crossentropy", metrics=["accuracy"])
    model.fit(X[tr], y[tr], validation_data=(X[va], y[va]), epochs=300, batch_size=32,
              class_weight=class_weights(y[tr]), verbose=2,
              callbacks=[tf.keras.callbacks.EarlyStopping(monitor="val_loss", patience=25, restore_best_weights=True),
                         tf.keras.callbacks.ReduceLROnPlateau(monitor="val_loss", factor=0.5, patience=8)])

    pred = model.predict(X[te], verbose=0).argmax(1)
    m = multi_metrics(y[te], pred)
    os.makedirs("out/voice", exist_ok=True)
    save_confusion_png(m["confusion_matrix"], CLASSES, "out/voice/confusion_matrix.png", "Voice test")
    write_json(m, "out/voice/metrics.json")
    print("TEST:", m)

    conv = tf.lite.TFLiteConverter.from_keras_model(model)
    buf = conv.convert()                                          # tiny model: keep float32
    it = tf.lite.Interpreter(model_content=buf)
    it.allocate_tensors()
    i, o = it.get_input_details()[0], it.get_output_details()[0]
    tp = []
    for x in X[te]:
        it.set_tensor(i["index"], x[None])
        it.invoke()
        tp.append(int(it.get_tensor(o["index"])[0].argmax()))
    acc_t = float((np.array(tp) == y[te]).mean())
    os.makedirs("models", exist_ok=True)
    open("models/voice_wellness.tflite", "wb").write(buf)
    open("models/voice_labels.txt", "w").write("\n".join(CLASSES) + "\n")
    ins, outs = tflite_io(it)
    os.makedirs("models/selftest", exist_ok=True)
    samples = []
    for k, idx in enumerate(np.where(te)[0][np.linspace(0, te.sum() - 1, 3).astype(int)]):
        samples.append({"features": X[idx].tolist(), "true_label": CLASSES[int(y[idx])]})
    write_json(samples, "models/selftest/voice_samples.json")
    merge_model_info("models/model_info.json", "voice", {
        "name": "voice_wellness", "version": "1.0", "architecture": "Normalization + MLP 32-16-3",
        "trained": datetime.date.today().isoformat(), "datasets": ["RAVDESS speech (CC BY-NC-SA 4.0)"],
        "labels": CLASSES, "features": FEATURE_NAMES, "input": ins, "outputs": outs,
        "mapping": {"calm": "neutral+calm", "tired": "sad", "stressed": "angry+fearful"},
        "test_metrics": m, "tflite_test_accuracy": acc_t, "size_kb": round(len(buf) / 1024, 1),
        "selftest": "voice_samples.json",
        "limits": "Acted emotions in North American English. A wellness signal, not a medical or mental-health result."})


if __name__ == "__main__":
    main()
