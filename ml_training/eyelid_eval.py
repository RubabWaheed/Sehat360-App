"""Test a trained eyelid .tflite on the Eyes-defy-anemia data (Colab or PC).

Reads dataset.zip directly (India/India.xlsx, Italy/Italy.xlsx, patient folders), builds WHO anemia labels
from Hb, splits by PATIENT (70/15/15, seed 42), and scores the model three ways:
   mask   = crop to the hand-segmented conjunctiva (tight)
   centre = centre square of the whole photo (like the app's guide box)
   full   = whole photo squashed to 224x224
It prints AUC, accuracy, recall (anemic caught), specificity, the app's risk bands, and saves a contact sheet
so you can LOOK at what the model sees.
IMPORTANT: if the model was trained on any of these patients, the numbers are too good. Only a patient that
the model never saw in training gives an honest result.

Colab:  !python /content/drive/MyDrive/sehat/eyelid_eval.py
"""
import glob, io, os, random, sys, zipfile
import numpy as np
import pandas as pd
from PIL import Image

ZIP = os.environ.get("EYE_ZIP", "/content/drive/MyDrive/Nazar/dataset.zip")
MODEL = os.environ.get("EYE_MODEL", "")
OUT = os.environ.get("EYE_OUT", "/content/drive/MyDrive/sehat/eyelid_eval_out")
WORK = os.environ.get("EYE_WORK", "/content/eyes_raw")
SEED = 42
DRY = "--dry" in sys.argv


def who_anemic(hb, sex, age):
    """WHO 2011 cut-offs (g/dL): <13 men, <12 women, <11 children under 5, <11.5 age 5-11, <12 age 12-14."""
    if pd.isna(hb):
        return None
    age = 30 if pd.isna(age) else float(age)
    if age < 5:
        return int(hb < 11.0)
    if age < 12:
        return int(hb < 11.5)
    if age < 15:
        return int(hb < 12.0)
    return int(hb < 13.0) if str(sex).strip().upper()[:1] == "M" else int(hb < 12.0)


def build_table(root):
    rows = []
    for country in ("India", "Italy"):
        xl = glob.glob(os.path.join(root, "**", country, f"{country}.xlsx"), recursive=True)
        if not xl:
            continue
        t = pd.read_excel(xl[0])
        base = os.path.dirname(xl[0])
        for _, r in t.iterrows():
            try:
                num = int(r["Number"])
            except Exception:
                continue
            d = os.path.join(base, str(num))
            jpgs = [f for f in os.listdir(d) if f.lower().endswith((".jpg", ".jpeg"))] if os.path.isdir(d) else []
            if not jpgs:
                continue
            stem = os.path.splitext(sorted(jpgs)[0])[0]
            mask = None
            for suf in ("_forniceal_palpebral.png", "_palpebral.png", "_forniceal.png"):
                if os.path.exists(os.path.join(d, stem + suf)):
                    mask = os.path.join(d, stem + suf)
                    break
            rows.append(dict(patient=f"{country}_{num}", country=country, photo=os.path.join(d, sorted(jpgs)[0]),
                             mask=mask, hb=pd.to_numeric(r["Hgb"], errors="coerce"),
                             sex=r.get("Gender"), age=pd.to_numeric(r.get("Age"), errors="coerce")))
    df = pd.DataFrame(rows)
    df["label"] = [who_anemic(h, s, a) for h, s, a in zip(df.hb, df.sex, df.age)]
    return df.dropna(subset=["label"]).assign(label=lambda x: x.label.astype(int)).reset_index(drop=True)


def split(df, fr=(0.70, 0.15, 0.15), tries=500):
    ids = df.patient.tolist()
    rng = random.Random(SEED)
    for _ in range(tries):
        rng.shuffle(ids)
        a, b = int(round(len(ids) * fr[0])), int(round(len(ids) * (fr[0] + fr[1])))
        m = {p: ("train" if i < a else "val" if i < b else "test") for i, p in enumerate(ids)}
        out = df.assign(split=df.patient.map(m))
        if all(set(out[out.split == s].label) == {0, 1} for s in ("train", "val", "test")):
            return out
    return out


def load_variants(r):
    img = Image.open(r.photo).convert("RGB")
    v = {}
    w, h = img.size
    s = min(w, h)
    v["centre"] = img.crop(((w - s) // 2, (h - s) // 2, (w + s) // 2, (h + s) // 2))
    v["full"] = img
    if r["mask"]:
        m = np.asarray(Image.open(r["mask"]).convert("RGB").resize(img.size)).max(axis=2) > 10
        if m.sum() > 200:
            ys, xs = np.where(m)
            px, py = int(0.1 * (xs.max() - xs.min())), int(0.1 * (ys.max() - ys.min()))
            v["mask"] = img.crop((max(0, xs.min() - px), max(0, ys.min() - py),
                                  min(w, xs.max() + px), min(h, ys.max() + py)))
    return v


def metrics(y, p, thr=0.5):
    from sklearn.metrics import roc_auc_score
    y = np.asarray(y); p = np.asarray(p)
    pred = p >= thr
    tp = int((pred & (y == 1)).sum()); fn = int((~pred & (y == 1)).sum())
    tn = int((~pred & (y == 0)).sum()); fp = int((pred & (y == 0)).sum())
    return dict(n=len(y), anemic=int(y.sum()), auc=round(float(roc_auc_score(y, p)), 3) if len(set(y)) == 2 else None,
                acc=round((tp + tn) / len(y), 3), recall=round(tp / max(1, tp + fn), 3),
                specificity=round(tn / max(1, tn + fp), 3), tp=tp, fn=fn, tn=tn, fp=fp)


def main():
    if not os.path.isdir(WORK) or not os.listdir(WORK):
        os.makedirs(WORK, exist_ok=True)
        zipfile.ZipFile(ZIP).extractall(WORK)
    df = split(build_table(WORK))
    os.makedirs(OUT, exist_ok=True)
    print(pd.crosstab(df.split, df.label).rename(columns={0: "normal", 1: "anemic"}).to_string())
    print("patients without photo/Hb were dropped; total used:", len(df))

    # contact sheet: 12 crops with labels, to check the crop visually
    sheet = Image.new("RGB", (4 * 224, 3 * 224))
    for k, (_, r) in enumerate(df.sample(min(12, len(df)), random_state=1).iterrows()):
        v = load_variants(r)
        sheet.paste(v.get("mask", v["centre"]).resize((224, 224)), ((k % 4) * 224, (k // 4) * 224))
    sheet.save(os.path.join(OUT, "contact_sheet_mask_crops.png"))
    df.drop(columns=["photo", "mask"]).to_csv(os.path.join(OUT, "split.csv"), index=False)
    if DRY:
        print("dry run done")
        return

    import tensorflow as tf
    path = MODEL or (glob.glob("/content/drive/MyDrive/sehat/*.tflite") + glob.glob("/content/drive/MyDrive/Nazar/*v3*.tflite"))[0]
    print("model:", path)
    it = tf.lite.Interpreter(model_path=path)
    it.allocate_tensors()
    i, o = it.get_input_details()[0], it.get_output_details()[0]

    def run(img):
        x = np.asarray(img.convert("RGB").resize((224, 224), Image.BILINEAR), dtype=np.float32)[None]
        it.set_tensor(i["index"], x)
        it.invoke()
        return float(it.get_tensor(o["index"]).reshape(-1)[0])

    scores = {"mask": [], "centre": [], "full": []}
    for _, r in df.iterrows():
        v = load_variants(r)
        for k in scores:
            scores[k].append(run(v[k]) if k in v else np.nan)
    for k in scores:
        df["p_" + k] = scores[k]
    df.drop(columns=["photo", "mask"]).to_csv(os.path.join(OUT, "scores.csv"), index=False)

    for k in scores:
        ok = df["p_" + k].notna()
        d = df[ok]
        print(f"\n=== crop: {k}  ({len(d)} images) ===")
        a = metrics(d.label, d["p_" + k])
        print("ALL patients  :", a, "  <- if the model saw these in training this is too optimistic")
        if a["auc"] is not None and a["auc"] < 0.5:
            print("   AUC below 0.5: the output probably means P(NORMAL), not P(anemic)")
        t = d[d.split == "test"]
        if len(t) and t.label.nunique() == 2:
            print("TEST split    :", metrics(t.label, t["p_" + k]))
            for thr in (0.35, 0.5, 0.65):
                print(f"   thr {thr}:", {kk: vv for kk, vv in metrics(t.label, t['p_' + k], thr).items() if kk in ('recall', 'specificity', 'acc')})
        print("mean score  anemic:", round(d[d.label == 1]["p_" + k].mean(), 3), " normal:", round(d[d.label == 0]["p_" + k].mean(), 3))
    print("\nsaved in", OUT)


if __name__ == "__main__":
    main()
