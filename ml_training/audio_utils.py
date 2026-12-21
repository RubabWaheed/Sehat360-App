"""Audio helpers shared by the cough and voice scripts (numpy / scipy only, so they can be ported to Java)."""
import numpy as np
from scipy.io import wavfile
from scipy.signal import resample_poly

SR = 16000


def load_wav_16k(path):
    sr, x = wavfile.read(path)
    if x.ndim > 1:
        x = x.mean(axis=1)
    if x.dtype.kind == "i":
        x = x.astype(np.float32) / float(np.iinfo(x.dtype).max)
    else:
        x = x.astype(np.float32)
    if sr != SR:
        from math import gcd
        g = gcd(sr, SR)
        x = resample_poly(x, SR // g, sr // g).astype(np.float32)
    return x


def frame_rms(x, frame=400, hop=160):
    """25 ms frames, 10 ms hop at 16 kHz -> RMS per frame."""
    if len(x) < frame:
        return np.zeros(0, dtype=np.float32)
    n = 1 + (len(x) - frame) // hop
    idx = np.arange(frame)[None, :] + hop * np.arange(n)[:, None]
    return np.sqrt((x[idx] ** 2).mean(axis=1) + 1e-12).astype(np.float32)


def cough_events(x, noise_seconds=0.5):
    """Same rule as the brief (10.2): threshold = 4 x noise floor, event 150-600 ms, gap >= 300 ms.
    Returns a list of (start_sample, end_sample). The noise floor is the 20th percentile of frame RMS
    (training clips are short and have no separate noise period)."""
    r = frame_rms(x)
    if len(r) == 0:
        return []
    floor = max(float(np.percentile(r, 20)), 1e-4)
    on = r > 4.0 * floor
    events, i = [], 0
    while i < len(on):
        if on[i]:
            j = i
            while j < len(on) and on[j]:
                j += 1
            events.append([i, j])
            i = j
        else:
            i += 1
    merged = []
    for s, e in events:                      # merge gaps shorter than 300 ms (30 frames)
        if merged and s - merged[-1][1] < 30:
            merged[-1][1] = e
        else:
            merged.append([s, e])
    out = [(s * 160, e * 160 + 400) for s, e in merged if 15 <= (e - s) <= 60]   # 150..600 ms
    return out


def windows_around(x, events, length=15600):
    """0.975 s windows (15600 samples) centred on each event. If there is no event, use the loudest window."""
    wins = []
    if not events:
        r = frame_rms(x)
        c = int(np.argmax(r)) * 160 + 200 if len(r) else len(x) // 2
        events = [(c, c)]
    for s, e in events:
        c = (s + e) // 2
        a = max(0, min(c - length // 2, max(0, len(x) - length)))
        w = x[a:a + length]
        if len(w) < length:
            w = np.pad(w, (0, length - len(w)))
        wins.append(w.astype(np.float32))
    return wins
