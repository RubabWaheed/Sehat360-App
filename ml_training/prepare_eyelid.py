"""Step 1 for the eyelid model: build labels, crop the conjunctiva, split by patient.

Dataset used: Eyes-defy-anemia (IEEE DataPort, DOI 10.21227/t5s2-4j73, CC BY 4.0).
  218 eye photos (Italy + India) with the patient's laboratory haemoglobin (Hb) in .xlsx files.
  Download needs a free IEEE DataPort login. Put the folders at:
      data/eyelid_raw/Italy/<n>/...   data/eyelid_raw/India/<n>/...
  Each <n> folder has the original .jpg and hand-segmented palpebral.png / forniceal*.png.

Run once:   python prepare_eyelid.py
  1st run  -> writes data/eyelid_raw/labels_template.csv (one row per photo). Fill the hb_value column
              (and sex M/F, age_years) from the dataset's .xlsx files, save as labels.csv, run again.
  2nd run  -> labels, crops (224x224 is done in training), patient-level split, dataset_report.md.

WHO anemia cut-offs (haemoglobin g/dL): below 13 adult men, below 12 adult women/non-pregnant,
below 11 children 6-59 months and pregnant women (WHO, "Haemoglobin concentrations for the diagnosis of
anaemia", 2011). Children 5-11 y: below 11.5, 12-14 y: below 12 (same document).
"""
import glob, os, sys
import numpy as np
import pandas as pd
from PIL import Image
from common import group_split, set_seed

RAW = "data/eyelid_raw"
CROPS = "data/eyelid_crops"


def who_anemic(hb, sex, age, pregnant=False):
    if pd.isna(hb):
        return None
    age = 30 if pd.isna(age) else float(age)
    if pregnant:
        return int(hb < 11.0)
    if age < 5:
        return int(hb < 11.0)
    if age < 12:
        return int(hb < 11.5)
    if age < 15:
        return int(hb < 12.0)
    s = str(sex).strip().upper()[:1]
    return int(hb < 13.0) if s == "M" else int(hb < 12.0)


def find_photos():
    rows = []
    for country in ("Italy", "India"):
        for d in sorted(glob.glob(os.path.join(RAW, country, "*"))):
            if not os.path.isdir(d):
                continue
            jpgs = [f for f in os.listdir(d) if f.lower().endswith((".jpg", ".jpeg"))]
            if not jpgs:
                continue
            rows.append({"file": os.path.join(country, os.path.basename(d), jpgs[0]).replace("\\", "/"),
                         "patient_id": f"{country}_{os.path.basename(d)}",
                         "hb_value": "", "sex": "", "age_years": ""})
    return pd.DataFrame(rows)


def crop_conjunctiva(img_path):
    """Crop to the bounding box of the hand-segmented conjunctiva (any non-black pixel)."""
    img = Image.open(img_path).convert("RGB")
    d = os.path.dirname(img_path)
    for name in ("palpebral.png", "forniceal_palpebral.png", "forniceal.png"):
        mp = os.path.join(d, name)
        if os.path.exists(mp):
            m = Image.open(mp).convert("RGB").resize(img.size)
            a = (np.asarray(m).max(axis=2) > 10)
            if a.sum() > 200:
                ys, xs = np.where(a)
                x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
                pad_x, pad_y = int(0.10 * (x1 - x0)), int(0.10 * (y1 - y0))
                box = (max(0, x0 - pad_x), max(0, y0 - pad_y),
                       min(img.width, x1 + pad_x), min(img.height, y1 + pad_y))
                return img.crop(box), True
    return img, False


def main():
    set_seed()
    lab = os.path.join(RAW, "labels.csv")
    if not os.path.exists(lab):
        df = find_photos()
        if df.empty:
            sys.exit(f"No photos found under {RAW}/Italy and {RAW}/India. See the header of this file.")
        tpl = os.path.join(RAW, "labels_template.csv")
        df.to_csv(tpl, index=False)
        sys.exit(f"Wrote {tpl} with {len(df)} photos.\nFill hb_value (and sex, age_years) from the "
                 f"dataset .xlsx, save it as {lab}, then run this script again.")
    df = pd.read_csv(lab)
    for c in ("hb_value", "age_years"):
        df[c] = pd.to_numeric(df[c], errors="coerce")
    if "pregnant" not in df.columns:
        df["pregnant"] = 0
    df["label"] = [who_anemic(h, s, a, bool(p)) for h, s, a, p in
                   zip(df.hb_value, df.sex, df.age_years, df.pregnant)]
    before = len(df)
    df = df.dropna(subset=["label"]).copy()
    df["label"] = df["label"].astype(int)
    df = df.drop_duplicates(subset=["file"])
    print(f"{before - len(df)} rows dropped (no Hb value or duplicates).")

    os.makedirs(CROPS, exist_ok=True)
    keep, masked = [], 0
    for _, r in df.iterrows():
        src = os.path.join(RAW, r.file)
        try:
            crop, used_mask = crop_conjunctiva(src)
        except Exception as e:
            print("skip unreadable", src, e)
            continue
        masked += int(used_mask)
        out = os.path.join(CROPS, r.patient_id + ".png")
        crop.save(out)
        keep.append(dict(r, crop=out.replace("\\", "/")))
    df = pd.DataFrame(keep)
    print(f"{masked}/{len(df)} images were cropped with the dataset's masks.")

    df = group_split(df, "patient_id", "label")
    df.to_csv("data/eyelid_split.csv", index=False)
    with open("data/dataset_report_eyelid.md", "w") as f:
        f.write("# Eyelid dataset report\n\nSource: Eyes-defy-anemia (CC BY 4.0). Labels: WHO Hb cut-offs.\n\n")
        f.write(pd.crosstab(df.split, df.label).rename(columns={0: "normal", 1: "anemic"}).to_string() + "\n\n")
        f.write("Limitation: only two countries (Italy, India), a few hundred patients. Not a medical test.\n")
    print(pd.crosstab(df.split, df.label))
    pos = df.label.mean()
    if pos > 0.6 or pos < 0.4:
        print(f"Class balance {pos:.0%} anemic: class weights will be used in training.")


if __name__ == "__main__":
    main()
