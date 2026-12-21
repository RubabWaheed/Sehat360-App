"""Shared helpers: patient-level split, class weights, metrics, threshold choice, json."""
import json, os, random
import numpy as np
import pandas as pd

SEED = 42


def set_seed(seed=SEED):
    random.seed(seed)
    np.random.seed(seed)
    try:
        import tensorflow as tf
        tf.random.set_seed(seed)
    except Exception:
        pass


def group_split(df, group_col, label_col, fracs=(0.70, 0.15, 0.15), seed=SEED, tries=500):
    """Split by GROUP (patient / actor), never by row, so one person is in one set only.
    Tries many shuffles until every split contains every class. Returns df with column 'split'."""
    groups = df[group_col].astype(str).unique().tolist()
    classes = sorted(df[label_col].unique().tolist())
    rng = random.Random(seed)
    best = None
    for _ in range(tries):
        rng.shuffle(groups)
        n = len(groups)
        a = int(round(n * fracs[0]))
        b = a + int(round(n * fracs[1]))
        mapping = {}
        for i, g in enumerate(groups):
            mapping[g] = "train" if i < a else ("val" if i < b else "test")
        out = df.copy()
        out["split"] = out[group_col].astype(str).map(mapping)
        ok = all(set(out[out.split == s][label_col]) >= set(classes) for s in ("train", "val", "test"))
        if ok:
            return out
        best = out
    print("WARNING: could not get every class in every split; using the last shuffle.")
    return best


def class_weights(y):
    y = np.asarray(y)
    n = len(y)
    out = {}
    for c in sorted(set(y.tolist())):
        out[int(c)] = n / (len(set(y.tolist())) * float((y == c).sum()))
    return out


def binary_metrics(y_true, p_pos, threshold=0.5):
    from sklearn.metrics import (accuracy_score, precision_score, recall_score, f1_score,
                                 roc_auc_score, confusion_matrix)
    y_true = np.asarray(y_true).astype(int)
    p_pos = np.asarray(p_pos).astype(float)
    pred = (p_pos >= threshold).astype(int)
    m = {
        "n": int(len(y_true)),
        "threshold": float(threshold),
        "accuracy": float(accuracy_score(y_true, pred)),
        "precision": float(precision_score(y_true, pred, zero_division=0)),
        "recall": float(recall_score(y_true, pred, zero_division=0)),
        "f1": float(f1_score(y_true, pred, zero_division=0)),
        "confusion_matrix": confusion_matrix(y_true, pred, labels=[0, 1]).tolist(),
    }
    m["roc_auc"] = float(roc_auc_score(y_true, p_pos)) if len(set(y_true.tolist())) == 2 else None
    return m


def threshold_for_recall(y_val, p_val, min_recall=0.90):
    """Highest threshold whose recall on the positive (anemic / unusual) class is >= min_recall.
    Chosen on the VALIDATION set only. Falls back to 0.5 if impossible."""
    y_val = np.asarray(y_val).astype(int)
    p_val = np.asarray(p_val).astype(float)
    if y_val.sum() == 0:
        return 0.5
    best = None
    for t in np.unique(np.round(p_val, 4)):
        pred = (p_val >= t).astype(int)
        rec = (pred[y_val == 1] == 1).mean()
        if rec >= min_recall:
            best = float(t)  # unique() is ascending, so the last one is the highest
    return best if best is not None else 0.5


def save_confusion_png(cm, labels, path, title):
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    fig, ax = plt.subplots(figsize=(4, 4))
    ax.imshow(cm, cmap="Blues")
    ax.set_xticks(range(len(labels)))
    ax.set_yticks(range(len(labels)))
    ax.set_xticklabels(labels, rotation=30)
    ax.set_yticklabels(labels)
    ax.set_xlabel("predicted")
    ax.set_ylabel("true")
    ax.set_title(title)
    for i in range(len(cm)):
        for j in range(len(cm)):
            ax.text(j, i, str(cm[i][j]), ha="center", va="center")
    fig.tight_layout()
    fig.savefig(path, dpi=140)
    plt.close(fig)


def write_json(obj, path):
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)


def tflite_io(interpreter):
    ins = [{"name": d["name"], "shape": [int(x) for x in d["shape"]], "dtype": str(np.dtype(d["dtype"]))}
           for d in interpreter.get_input_details()]
    outs = [{"name": d["name"], "shape": [int(x) for x in d["shape"]], "dtype": str(np.dtype(d["dtype"]))}
            for d in interpreter.get_output_details()]
    return ins, outs


def merge_model_info(path, key, entry):
    """models/model_info.json holds one entry per model (eyelid, cough, voice)."""
    info = {}
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            info = json.load(f)
    info[key] = entry
    write_json(info, path)
