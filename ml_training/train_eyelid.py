"""Eyelid anemia-risk model: MobileNetV3-Small (ImageNet) transfer learning -> eyelid_anemia.tflite

Run (after prepare_eyelid.py):
    python train_eyelid.py --weights weights/mobilenet_v3_small_imagenet_notop.h5
If you have not downloaded the weights file, use  --weights imagenet  (needs internet once).

Output of the exported model: [probs (1,2) = (normal, anemic),  cam (1,7,7)]
Input: float32 (1,224,224,3), RAW pixels 0..255, RGB order. Preprocessing is INSIDE the model
(include_preprocessing=True), so the app must NOT rescale. Same in training and in the app.
"""
import argparse, os, datetime
import numpy as np
import pandas as pd
import tensorflow as tf
from tensorflow.keras import layers, models
from PIL import Image
from common import (set_seed, class_weights, binary_metrics, threshold_for_recall,
                    save_confusion_png, write_json, tflite_io, merge_model_info)

IMG = 224
CLASSES = ["normal", "anemic"]


def load_split(df, split):
    d = df[df.split == split]
    X = np.stack([np.asarray(Image.open(p).convert("RGB").resize((IMG, IMG), Image.BILINEAR), dtype=np.float32)
                  for p in d.crop])
    return X, d.label.values.astype(np.int32), d


def make_ds(X, y, training, batch=16):
    ds = tf.data.Dataset.from_tensor_slices((X, y))
    if training:
        aug = tf.keras.Sequential([
            layers.RandomFlip("horizontal"),
            layers.RandomRotation(15 / 360.0),          # up to 15 degrees
            layers.RandomZoom(0.1),                      # zoom 10 percent
            layers.RandomContrast(0.1),                  # mild contrast
        ])

        def f(x, t):
            x = aug(x[None], training=True)[0]
            x = x * tf.random.uniform([], 0.8, 1.2)      # brightness 0.8 .. 1.2 (multiplicative)
            return tf.clip_by_value(x, 0.0, 255.0), t    # NO hue / saturation change: colour is the signal
        ds = ds.shuffle(len(X), seed=42).map(f, num_parallel_calls=tf.data.AUTOTUNE)
    return ds.batch(batch).prefetch(tf.data.AUTOTUNE)


def build(weights):
    base = tf.keras.applications.MobileNetV3Small(
        input_shape=(IMG, IMG, 3), include_top=False,
        weights=None if weights != "imagenet" else "imagenet",
        include_preprocessing=True)
    if weights != "imagenet":
        base.load_weights(weights)
    base.trainable = False
    inp = layers.Input((IMG, IMG, 3))
    feat = base(inp, training=False)                       # (None, 7, 7, 576)
    pool = layers.GlobalAveragePooling2D()(feat)
    drop = layers.Dropout(0.3)(pool)
    dense = layers.Dense(2, activation="softmax", name="probs")
    probs = dense(drop)
    model = models.Model(inp, probs)
    return model, base, inp, feat, dense


def predict_pos(model, X):
    return model.predict(X, batch_size=16, verbose=0)[:, 1]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--weights", default="weights/mobilenet_v3_small_imagenet_notop.h5")
    ap.add_argument("--split_csv", default="data/eyelid_split.csv")
    ap.add_argument("--out", default="out/eyelid")
    ap.add_argument("--epochs1", type=int, default=10)
    ap.add_argument("--epochs2", type=int, default=15)
    a = ap.parse_args()
    set_seed()
    os.makedirs(a.out, exist_ok=True)
    df = pd.read_csv(a.split_csv)
    Xtr, ytr, _ = load_split(df, "train")
    Xva, yva, _ = load_split(df, "val")
    Xte, yte, dte = load_split(df, "test")
    print("train/val/test:", len(ytr), len(yva), len(yte))
    cw = class_weights(ytr)
    print("class weights:", cw)

    model, base, inp, feat, dense = build(a.weights)
    cbs = lambda ck, pat: [
        tf.keras.callbacks.EarlyStopping(monitor="val_auc", mode="max", patience=pat, restore_best_weights=True),
        tf.keras.callbacks.ReduceLROnPlateau(monitor="val_loss", factor=0.5, patience=3, min_lr=1e-7),
        tf.keras.callbacks.ModelCheckpoint(ck, monitor="val_auc", mode="max", save_best_only=True,
                                           save_weights_only=True)]
    ytr_oh = tf.keras.utils.to_categorical(ytr, 2)
    yva_oh = tf.keras.utils.to_categorical(yva, 2)
    dtr = make_ds(Xtr, ytr_oh, True)
    dva = make_ds(Xva, yva_oh, False)

    # ---- stage 1: base frozen
    model.compile(tf.keras.optimizers.Adam(1e-3), "categorical_crossentropy",
                  metrics=["accuracy", tf.keras.metrics.AUC(name="auc", curve="ROC")])
    model.fit(dtr, validation_data=dva, epochs=a.epochs1, class_weight=cw,
              callbacks=cbs(os.path.join(a.out, "stage1.h5"), 5))

    # ---- stage 2: unfreeze last 30 layers (BatchNorm stays frozen)
    base.trainable = True
    for l in base.layers[:-30]:
        l.trainable = False
    for l in base.layers:
        if isinstance(l, layers.BatchNormalization):
            l.trainable = False
    model.compile(tf.keras.optimizers.Adam(1e-5), "categorical_crossentropy",
                  metrics=["accuracy", tf.keras.metrics.AUC(name="auc", curve="ROC")])
    model.fit(dtr, validation_data=dva, epochs=a.epochs2, class_weight=cw,
              callbacks=cbs(os.path.join(a.out, "stage2.h5"), 6))

    # ---- thresholds chosen on VALIDATION only (recall of anemic >= 0.90)
    pva = predict_pos(model, Xva)
    t_screen = threshold_for_recall(yva, pva, 0.90)
    print("screening threshold (val, recall>=0.90):", t_screen)

    # ---- test set: evaluated ONCE
    pte = predict_pos(model, Xte)
    m05 = binary_metrics(yte, pte, 0.5)
    mscr = binary_metrics(yte, pte, t_screen)
    save_confusion_png(mscr["confusion_matrix"], CLASSES, os.path.join(a.out, "confusion_matrix.png"),
                       f"Eyelid test (thr {t_screen:.2f})")
    write_json({"at_0.5": m05, "at_screening_threshold": mscr}, os.path.join(a.out, "metrics.json"))
    print("TEST @0.5:", m05)
    print("TEST @screening threshold:", mscr)

    # ---- export model with CAM:  cam = ReLU(sum_k W[k,anemic] * feat[...,k])
    W = dense.get_weights()[0]                                  # (576, 2)
    cam_conv = layers.Conv2D(1, 1, use_bias=False, name="cam_conv")
    cam = cam_conv(feat)                                        # (None,7,7,1)
    cam_conv.set_weights([W[:, 1].reshape(1, 1, -1, 1)])
    cam = layers.ReLU()(cam)
    cam = layers.Reshape((7, 7), name="cam")(cam)
    export = models.Model(inp, [dense(layers.GlobalAveragePooling2D()(feat)), cam])

    def convert(fp16=False):
        c = tf.lite.TFLiteConverter.from_keras_model(export)
        c.optimizations = [tf.lite.Optimize.DEFAULT]
        if fp16:
            c.target_spec.supported_types = [tf.float16]
        return c.convert()

    def tflite_probs(buf, X):
        it = tf.lite.Interpreter(model_content=buf)
        it.allocate_tensors()
        i = it.get_input_details()[0]
        outs = it.get_output_details()
        pi = [o for o in outs if len(o["shape"]) == 2][0]
        res = []
        for x in X:
            it.set_tensor(i["index"], x[None].astype(np.float32))
            it.invoke()
            res.append(it.get_tensor(pi["index"])[0, 1])
        return np.array(res), it

    keras_acc = m05["accuracy"]
    buf = convert(False)
    p_tfl, it = tflite_probs(buf, Xte)
    acc_tfl = float(((p_tfl >= 0.5).astype(int) == yte).mean())
    mode = "dynamic-range"
    if keras_acc - acc_tfl > 0.01:
        print("accuracy dropped more than 1 point; using float16 instead")
        buf = convert(True)
        p_tfl, it = tflite_probs(buf, Xte)
        acc_tfl = float(((p_tfl >= 0.5).astype(int) == yte).mean())
        mode = "float16"
    os.makedirs("models", exist_ok=True)
    open("models/eyelid_anemia.tflite", "wb").write(buf)
    open("models/eyelid_labels.txt", "w").write("\n".join(CLASSES) + "\n")
    ins, outs = tflite_io(it)

    # ---- 3 real test samples for the app's "Model self-test" button
    os.makedirs("models/selftest", exist_ok=True)
    samples = []
    for k, idx in enumerate(np.linspace(0, len(yte) - 1, 3).astype(int)):
        fn = f"models/selftest/eyelid_{k}.png"
        Image.fromarray(Xte[idx].astype(np.uint8)).save(fn)
        samples.append({"file": os.path.basename(fn), "true_label": CLASSES[int(yte[idx])],
                        "tflite_p_anemic": float(p_tfl[idx])})

    merge_model_info("models/model_info.json", "eyelid", {
        "name": "eyelid_anemia", "version": "1.0",
        "architecture": "MobileNetV3-Small (ImageNet) + dense head, CAM 7x7",
        "trained": datetime.date.today().isoformat(),
        "datasets": ["Eyes-defy-anemia (IEEE DataPort, CC BY 4.0)"],
        "labels": CLASSES, "quantisation": mode,
        "input": ins, "outputs": outs,
        "input_scaling": "raw RGB 0..255 float32, no rescaling in the app",
        "thresholds": {"low_max": 0.35, "high_min": 0.65, "unclear_margin": 0.10,
                       "screening_threshold_val": t_screen},
        "test_metrics_at_0.5": m05, "test_metrics_at_screening_threshold": mscr,
        "tflite_test_accuracy_at_0.5": acc_tfl, "keras_test_accuracy_at_0.5": keras_acc,
        "size_kb": round(len(buf) / 1024, 1), "selftest": samples,
        "limits": "Small public datasets from Italy and India. A screening aid, not a medical test."})
    print("saved models/eyelid_anemia.tflite", round(len(buf) / 1024, 1), "KB")


if __name__ == "__main__":
    main()
