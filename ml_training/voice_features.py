"""Five voice features (brief 10.4). Written with plain numpy loops so the SAME algorithm can be ported
to Java exactly. Order of the returned vector:
    [mean_pitch_hz, pitch_var_pct, energy_var_db, pause_ratio, syllable_rate_per_s]
Steps: trim leading/trailing silence -> 25 ms frames / 10 ms hop -> RMS dB -> speech frames are those
within 30 dB of the peak -> pitch by autocorrelation (60..400 Hz, peak >= 0.30) on speech frames.
"""
import numpy as np
from audio_utils import SR, frame_rms

FEATURE_NAMES = ["mean_pitch_hz", "pitch_var_pct", "energy_var_db", "pause_ratio", "syllable_rate"]


def _pitch(frame):
    frame = frame - frame.mean()
    e = float(np.dot(frame, frame))
    if e < 1e-8:
        return 0.0
    lo, hi = SR // 400, SR // 60
    ac = np.correlate(frame, frame, mode="full")[len(frame) - 1:]
    ac = ac / (ac[0] + 1e-12)
    seg = ac[lo:hi + 1]
    k = int(np.argmax(seg))
    if seg[k] < 0.30:
        return 0.0
    return SR / float(lo + k)


def extract(x):
    r = frame_rms(x)
    if len(r) < 20:
        return None
    db = 20 * np.log10(r + 1e-9)
    peak = float(db.max())
    speech = db > (peak - 30.0)
    idx = np.where(speech)[0]
    if len(idx) < 10:
        return None
    a, b = int(idx[0]), int(idx[-1])                 # trim leading / trailing silence
    sp = speech[a:b + 1]
    dbt = db[a:b + 1]
    pause_ratio = float(1.0 - sp.mean())

    pitches = []
    for f in np.where(sp)[0] + a:
        seg = x[f * 160:f * 160 + 400]
        if len(seg) < 400:
            continue
        p = _pitch(seg.astype(np.float64))
        if p > 0:
            pitches.append(p)
    if len(pitches) < 5:
        return None
    pitches = np.array(pitches)
    pitches = pitches[np.abs(pitches - np.median(pitches)) < 0.5 * np.median(pitches)]   # drop octave jumps
    if len(pitches) < 5:
        return None
    mean_p = float(pitches.mean())
    var_pct = float(100.0 * pitches.std() / mean_p)
    energy_var = float(dbt[sp].std())

    env = np.convolve(np.maximum(dbt, peak - 40.0), np.ones(5) / 5.0, mode="same")           # 50 ms smoothing
    thr = float(np.percentile(env, 10) + np.percentile(env, 90)) / 2.0   # midway between quiet and loud
    peaks, last = 0, -100
    for i in range(1, len(env)):                      # upward crossings of the mid level = syllable starts
        if env[i - 1] <= thr < env[i] and i - last >= 12:
            peaks += 1
            last = i
    dur = len(dbt) * 0.01
    return np.array([mean_p, var_pct, energy_var, pause_ratio, peaks / dur], dtype=np.float32)
