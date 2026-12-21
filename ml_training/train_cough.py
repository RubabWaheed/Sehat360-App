"""Cough pattern head on top of YAMNet scores -> cough_head.tflite
Input of the head: the 521 YAMNet AudioSet scores of ONE 0.975 s window. The app runs weights/yamnet.tflite
(the SAME file) on each cough window, feeds the 521 numbers to this head and averages the probabilities.
(The brief mentions 1024-number embeddings; the public yamnet.tflite exposes only the 521 scores, so the
head uses those. This is consistent between training and the app.)
"""
import datetime, os
import numpy as np
import tensorflow as tf
from tensorflow.keras import layers, models
from common import (set_seed, class_weights, binary_metrics, threshold_for_recall,
                    save_confusion_png, tflite_io, merge_model_info)

CLASSES = ["normal_pattern", "unusual_pattern"]


def rec_level(uuid, p, y):
    """Average window probabilities per recording, like the app does across events."""
    out = {}
    for u, pi, yi in zip(uuid, p, y):
        out.setdefault(u, [[], yi])[0].append(pi)
    return (np.array([np.mean(v[0]) for v in out.values()]), np.array([v[1] for v in out.values()]))


def main():
    set_seed()
    d = np.load("data/cough_features.npz", allow_pickle=True)
    X, y, split, uuid = d["X"], d["y"].astype(int), d["split"], d["uuid"]
    tr, va, te = (split == "train"), (split == "val"), (split == "test")
    inp = layers.Input((521,))
    h = layers.Dense(128, activation="relu")(inp)
    h = layers.Dropout(0.3)(h)
    out = layers.Dense(2, activation="softmax")(h)
    model = models.Model(inp, out)
    model.compile(tf.keras.optimizers.Adam(1e-3), "sparse_categorical_crossentropy",
                  metrics=["accuracy", tf.keras.metrics.SparseCategoricalAccuracy(name="acc2")])
    cb = [tf.keras.callbacks.EarlyStopping(monitor="val_loss", patience=8, restore_best_weights=True),
          tf.keras.callbacks.ReduceLROnPlateau(monitor="val_loss", factor=0.5, patience=3)]
    model.fit(X[tr], y[tr], validation_data=(X[va], y[va]), epochs=100, batch_size=64,
              class_weight=class_weights(y[tr]), callbacks=cb, verbose=2)

    pv, yv = rec_level(uuid[va], model.predict(X[va], verbose=0)[:, 1], y[va])
    thr = threshold_for_recall(yv, pv, 0.90)
    pt, yt = rec_level(uuid[te], model.predict(X[te], verbose=0)[:, 1], y[te])
    m05, mthr = binary_metrics(yt, pt, 0.5), binary_metrics(yt, pt, thr)
    os.makedirs("out/cough", exist_ok=True)
    save_confusion_png(mthr["confusion_matrix"], CLASSES, "out/cough/confusion_matrix.png", "Cough test")
    print("TEST (recording level) @0.5:", m05)
    print("TEST @threshold", thr, mthr)

    conv = tf.lite.TFLiteConverter.from_keras_model(model)
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    buf = conv.convert()
    it = tf.lite.Interpreter(model_content=buf)
    it.allocate_tensors()
    i, o = it.get_input_details()[0], it.get_output_details()[0]
    pw = []
    for x in X[te]:
        it.set_tensor(i["index"], x[None].astype(np.float32))
        it.invoke()
        pw.append(it.get_tensor(o["index"])[0, 1])
    pw = np.array(pw)
    acc_k = float(((model.predict(X[te], verbose=0)[:, 1] >= .5) == y[te]).mean())
    acc_t = float(((pw >= .5) == y[te]).mean())
    if acc_k - acc_t > 0.01:
        conv.target_spec.supported_types = [tf.float16]
        buf = conv.convert()
    os.makedirs("models", exist_ok=True)
    open("models/cough_head.tflite", "wb").write(buf)
    open("models/cough_labels.txt", "w").write("\n".join(CLASSES) + "\n")
    it = tf.lite.Interpreter(model_content=buf)
    ins, outs = tflite_io(it)
    os.makedirs("models/selftest", exist_ok=True)
    samples = []
    for k, idx in enumerate(np.where(te)[0][np.linspace(0, te.sum() - 1, 3).astype(int)]):
        np.save(f"models/selftest/cough_{k}.npy", X[idx])
        samples.append({"file": f"cough_{k}.npy", "true_label": CLASSES[int(y[idx])]})
    merge_model_info("models/model_info.json", "cough", {
        "name": "cough_head", "version": "1.0", "architecture": "YAMNet scores(521) -> Dense128 -> Dense2",
        "trained": datetime.date.today().isoformat(), "datasets": ["COUGHVID (CC BY 4.0)"],
        "labels": CLASSES, "input": ins, "outputs": outs,
        "needs": "weights/yamnet.tflite copied to assets/models/yamnet.tflite",
        "threshold_unusual_val": thr, "test_metrics_recording_level_at_0.5": m05,
        "test_metrics_recording_level_at_threshold": mthr,
        "size_kb": round(len(buf) / 1024, 1), "selftest": samples,
        "limits": "Crowd-sourced, noisy labels. Pattern check only, not a medical test."})


if __name__ == "__main__":
    main()
