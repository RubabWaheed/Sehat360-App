# Sehat Scan 360: model training (run on your own PC)

Three small models. Heart rate has NO model (signal processing, already in the app).

| Scan | Model | Output file | Why |
|---|---|---|---|
| Eyelid (anemia risk) | **MobileNetV3-Small** (ImageNet weights, Apache 2.0), transfer learning, plus a 7x7 heat map | `eyelid_anemia.tflite` (~2-6 MB) | strong with little data, tiny, fast |
| Cough (pattern) | **YAMNet** (Google, Apache 2.0, frozen) + small dense head | `yamnet.tflite` (4 MB) + `cough_head.tflite` (<1 MB) | needs far less cough data than training from zero |
| Voice (wellness) | 5 hand-made features + small **MLP** | `voice_wellness.tflite` (<1 MB) | the task is small |

Honest limits (write them in your report): the cough and voice models are pattern checks on public, noisy
or acted data. The eyelid model is trained on a few hundred photos from two countries. None is a medical test.
Do not promise an accuracy; report exactly what `metrics.json` says.

## 0. One-time setup (Python 3.10 or 3.11)
```
cd ml_training
python -m venv venv && venv\Scripts\activate        (Windows)   |   source venv/bin/activate  (Linux/Mac)
pip install -r requirements.txt
python -m unittest discover -s tests -v              <- must say OK (no TensorFlow needed for this)
```

## 1. Downloads (checked 13 Dec 2026)
* **YAMNet tflite** (Apache-2.0, 4.13 MB): https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet
  -> save `yamnet.tflite` as `weights/yamnet.tflite`. It outputs the 521 AudioSet scores (not the 1024 embedding),
  so the cough head uses those 521 numbers.
* **MobileNetV3-Small weights**: easiest is `--weights imagenet` (Keras downloads them once). For fully offline
  training, run once with internet, then copy the downloaded `.h5` from `~/.keras/models/` into `weights/` and use `--weights weights/<that file>`.
* **Eyelid data: Eyes-defy-anemia**, IEEE DataPort, DOI 10.21227/t5s2-4j73, CC BY 4.0, 218 photos (Italy 123, India 95)
  with laboratory Hb values and hand-segmented conjunctiva. Free to use but needs an IEEE DataPort login to download.
  https://ieee-dataport.org/documents/eyes-defy-anemia . Cite the authors' papers listed there.
  (CP-AnemiC on Mendeley Data currently shows as REMOVED, so I do not rely on it. If you obtain another licensed
  conjunctiva dataset, or collect photos with written consent, put them in the same labels.csv format.)
* **Cough data: COUGHVID**, Zenodo record 4048312, CC BY 4.0, `public_dataset.zip` (951 MB).
* **Voice data: RAVDESS**, Zenodo record 1188976, CC BY-NC-SA 4.0 (non-commercial), `Audio_Speech_Actors_01-24.zip` (~208 MB).
* **ffmpeg** installed (to read COUGHVID .webm/.ogg).
No fake or generated medical images, ever.

## 2. Run in this order
```
# eyelid
python prepare_eyelid.py        # 1st run makes data/eyelid_raw/labels_template.csv -> fill Hb/sex/age -> save as labels.csv -> run again
python train_eyelid.py --weights imagenet

# cough
python prepare_cough.py
python train_cough.py

# voice
python train_voice.py
```
Everything ends in `models/`: the three `.tflite` files, `*_labels.txt`, `model_info.json` (shapes, thresholds,
test metrics, dataset names) and `models/selftest/` (real test samples for the app's "Model self-test").
Plots and metrics are in `out/`. Splits are saved as CSV so results can be reproduced.

## 3. Rules the code follows
* Split by PERSON (patient / actor / proxy subject key), never by file: 70/15/15, same person never in two sets.
  COUGHVID has no subject id, so (age, gender, latitude, longitude) is used as an approximate key. Say so in the report.
* Eyelid labels from WHO haemoglobin cut-offs (code in `prepare_eyelid.py`, source in its header).
* Augmentation on the training set only; no hue/saturation change (colour is the signal).
* Thresholds chosen on the VALIDATION set (anemic recall >= 0.90). The test set is used once.
* TFLite output is compared with the Keras model on the test set; if accuracy drops more than 1 point it uses float16.
* Pixel scaling: the eyelid model takes RAW 0..255 RGB and scales inside. The app must not rescale.
* Voice features are computed by `voice_features.py`; the Java app must compute them with the same algorithm.

## 4. Mapping used for voice (my choice, state it)
calm = neutral + calm, tired = sad, stressed = angry + fearful. Acted emotions are not real stress.

## 5. After training
Send me `models/model_info.json` (it has the exact shapes) and I will write the Java loaders
(`ModelLoader`, `EyelidClassifier`, `CoughClassifier`, voice classifier, heat-map overlay, "About the AI" screen,
self-test) matched to those shapes. Copy `*.tflite`, `yamnet.tflite`, `*_labels.txt`, `model_info.json` into
`app/src/main/assets/models/` and keep `noCompress 'tflite'` (already set).
