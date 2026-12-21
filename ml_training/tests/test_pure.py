"""Tests for the parts that do not need TensorFlow:  python -m unittest discover -s tests -v   (run from ml_training/)"""
import os, sys, unittest
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import numpy as np, pandas as pd
from common import group_split, threshold_for_recall, class_weights, binary_metrics
from prepare_eyelid import who_anemic
from voice_features import extract
from audio_utils import cough_events, windows_around, SR


class T(unittest.TestCase):
    def test_split_has_no_patient_in_two_sets(self):
        df = pd.DataFrame({"p": [f"p{i // 2}" for i in range(100)], "y": [i % 2 for i in range(100)]})
        s = group_split(df, "p", "y")
        sets = s.groupby("p").split.nunique()
        self.assertTrue((sets == 1).all())
        self.assertEqual(set(s.split), {"train", "val", "test"})

    def test_threshold_recall(self):
        y = np.array([1, 1, 1, 1, 0, 0, 0, 0, 0, 0])
        p = np.array([.9, .8, .7, .3, .6, .2, .1, .1, .05, .0])
        t = threshold_for_recall(y, p, 0.75)
        pred = p >= t
        self.assertGreaterEqual(pred[y == 1].mean(), 0.75)
        self.assertEqual(t, 0.7)

    def test_who(self):
        self.assertEqual(who_anemic(12.5, "M", 30), 1)
        self.assertEqual(who_anemic(12.5, "F", 30), 0)
        self.assertEqual(who_anemic(10.9, "F", 3), 1)
        self.assertEqual(who_anemic(11.2, "F", 30, True), 0)
        self.assertIsNone(who_anemic(float("nan"), "F", 30))

    def test_class_weights(self):
        w = class_weights([0, 0, 0, 1])
        self.assertGreater(w[1], w[0])

    def test_metrics(self):
        m = binary_metrics([0, 0, 1, 1], [.1, .6, .4, .9], 0.5)
        self.assertEqual(m["confusion_matrix"], [[1, 1], [1, 1]])

    def test_voice_features(self):
        t = np.arange(SR * 3) / SR
        tone = 0.5 * np.sin(2 * np.pi * 150 * t)
        env = (np.sin(2 * np.pi * 3 * t) > -0.3).astype(float)    # ~3 syllables per second with short gaps
        x = (tone * env).astype(np.float32)
        x = np.concatenate([np.zeros(SR // 2, np.float32), x, np.zeros(SR // 2, np.float32)])
        f = extract(x)
        self.assertIsNotNone(f)
        self.assertAlmostEqual(f[0], 150, delta=6)
        self.assertLess(f[1], 5)
        self.assertGreater(f[3], 0.05)
        self.assertGreater(f[4], 1.5)
        self.assertIsNone(extract(np.zeros(SR, np.float32)))

    def test_cough_windows(self):
        rng = np.random.default_rng(0)
        x = rng.normal(0, 0.002, SR * 4).astype(np.float32)
        for c in (1.0, 2.5):                       # two 300 ms bursts
            a = int(c * SR)
            x[a:a + 4800] += rng.normal(0, 0.3, 4800).astype(np.float32)
        ev = cough_events(x)
        self.assertEqual(len(ev), 2)
        w = windows_around(x, ev)
        self.assertEqual([len(i) for i in w], [15600, 15600])
        self.assertEqual(len(windows_around(np.zeros(SR, np.float32), [])), 1)


if __name__ == "__main__":
    unittest.main()


class TCough(unittest.TestCase):
    def test_make_labels(self):
        import importlib, types, sys as _s
        # prepare_cough imports tensorflow at module level; stub it for this pure test
        _s.modules.setdefault("tensorflow", types.ModuleType("tensorflow"))
        pc = importlib.import_module("prepare_cough")
        n = 400
        rng = np.random.default_rng(0)
        m = pd.DataFrame({
            "uuid": [f"u{i}" for i in range(n)],
            "cough_detected": rng.choice([0.2, 0.9], n),
            "status": rng.choice(["healthy", "symptomatic", "COVID-19", None], n, p=[.5, .2, .1, .2]),
            "age": 30.0, "gender": "male",
            "latitude": [1.0 if i % 2 else np.nan for i in range(n)],
            "longitude": [2.0 if i % 2 else np.nan for i in range(n)]})
        out = pc.make_labels(m, "status", max_per_class=50)
        self.assertEqual(set(out.label), {0, 1})
        self.assertLessEqual(out.label.value_counts().max(), 50)
        self.assertTrue(set(out.uuid) <= set(m[m.cough_detected >= .8].uuid))   # quality gate
        # rows with a missing latitude must get their own subject key
        miss = out[out.uuid.isin(m[m.latitude.isna()].uuid)]
        self.assertTrue((miss.subject == miss.uuid).all())
        self.assertTrue(((out.subject != out.uuid) | out.uuid.isin(miss.uuid)).all())
