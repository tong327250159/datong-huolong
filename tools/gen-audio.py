"""生成大同攉龙 0.7.0 的音效与背景音乐（纯标准库合成，无需外部音频素材）。

用法：python scripts/gen-audio.py
输出：android/app/src/main/res/raw/sfx_*.wav 与 bgm_table.wav
"""
import math
import os
import random
import struct
import wave

SR = 22050
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, "android", "app", "src", "main", "res", "raw")

NOTE = {
    "D3": 146.83, "E3": 164.81, "F#3": 185.00, "A3": 220.00, "B3": 246.94,
    "D4": 293.66, "E4": 329.63, "F#4": 369.99, "A4": 440.00, "B4": 493.88,
    "D5": 587.33, "E5": 659.25, "F#5": 739.99, "A5": 880.00, "B5": 987.77,
    "D6": 1174.66, "E6": 1318.51, "F#6": 1479.98, "A6": 1760.00,
}


def write_wav(name, samples, peak_target=None):
    if peak_target:
        peak = max(1e-9, max(abs(s) for s in samples))
        k = peak_target / peak
        samples = [s * k for s in samples]
    frames = bytearray()
    for s in samples:
        v = int(max(-1.0, min(1.0, s)) * 32767)
        frames += struct.pack("<h", v)
    path = os.path.join(RAW, name)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(bytes(frames))
    print(f"{name}: {len(samples) / SR:.2f}s, {os.path.getsize(path)} bytes")


def lowpass(samples, alpha):
    out = []
    prev = 0.0
    for s in samples:
        prev = prev + alpha * (s - prev)
        out.append(prev)
    return out


def pluck(freq, dur, amp=0.5, decay=0.9955, seed=1, bright=0.6, attack=0.003):
    """Karplus-Strong 拨弦：接近古筝/吉他拨弦的音色。"""
    rnd = random.Random(seed)
    n = max(2, int(round(SR / freq)))
    buf = [rnd.uniform(-1.0, 1.0) for _ in range(n)]
    total = int(dur * SR)
    out = []
    idx = 0
    for _ in range(total):
        cur = buf[idx]
        nxt = buf[(idx + 1) % n]
        avg = (cur + nxt) * 0.5
        buf[idx] = decay * ((1.0 - bright) * avg + bright * avg)
        idx = (idx + 1) % n
        out.append(cur)
    a = max(1, int(attack * SR))
    for i in range(min(a, total)):
        out[i] *= i / a
    fade = max(1, int(min(0.18 * SR, total * 0.25)))
    for i in range(fade):
        out[total - 1 - i] *= i / fade
    peak = max(1e-9, max(abs(v) for v in out))
    return [v / peak * amp for v in out]


def bell(freq, dur, amp=0.35, decay=7.0, partials=((1, 1.0), (2, 0.22), (3, 0.07))):
    total = int(dur * SR)
    out = []
    a = max(1, int(0.004 * SR))
    for i in range(total):
        t = i / SR
        env = math.exp(-decay * t) * min(1.0, i / a)
        v = 0.0
        for mult, w in partials:
            v += w * math.sin(2 * math.pi * freq * mult * t)
        out.append(v * env * amp)
    fade = max(1, int(0.01 * SR))
    for i in range(fade):
        out[total - 1 - i] *= i / fade
    return out


def mix(dst, src, start_sec, gain=1.0):
    start = int(start_sec * SR)
    for i, v in enumerate(src):
        j = start + i
        if 0 <= j < len(dst):
            dst[j] += v * gain


def noise_burst(dur, amp=0.3, decay=60.0, lp=0.45, seed=7):
    rnd = random.Random(seed)
    total = int(dur * SR)
    raw = []
    for i in range(total):
        t = i / SR
        raw.append(rnd.uniform(-1.0, 1.0) * math.exp(-decay * t) * amp)
    raw = lowpass(raw, lp)
    return raw


def gen_sfx():
    # 选牌：清脆短促的「嗒」
    d = 0.06
    n = int(d * SR)
    sel = []
    for i in range(n):
        t = i / SR
        env = math.exp(-70 * t) * min(1.0, i / (0.0015 * SR))
        sel.append((0.55 * math.sin(2 * math.pi * 1150 * t) + 0.25 * math.sin(2 * math.pi * 2300 * t)) * env * 0.5)
    write_wav("sfx_select.wav", sel)

    # 发牌：轻轻的一张牌甩出
    write_wav("sfx_deal.wav", noise_burst(0.075, amp=0.6, decay=55, lp=0.5, seed=11))

    # 出牌：甩牌的「啪」+ 一点低频木质拍击
    d = 0.18
    n = int(d * SR)
    play = list(noise_burst(d, amp=0.85, decay=42, lp=0.55, seed=13))
    for i in range(n):
        t = i / SR
        play[i] += 0.6 * math.sin(2 * math.pi * 135 * t) * math.exp(-26 * t) * min(1.0, i / (0.002 * SR))
    fade = int(0.01 * SR)
    for i in range(fade):
        play[n - 1 - i] *= i / fade
    write_wav("sfx_play.wav", play, peak_target=0.85)

    # 得分：两下清亮的金币/银铃音
    score = [0.0] * int(0.7 * SR)
    mix(score, bell(NOTE["E6"], 0.32, amp=0.55, decay=9.0), 0.0)
    mix(score, bell(NOTE["A6"], 0.5, amp=0.5, decay=7.0), 0.085)
    write_wav("sfx_score.wav", score, peak_target=0.7)

    # 胜利：五声音阶上行拨弦 + 尾音和弦
    win = [0.0] * int(2.1 * SR)
    seq = [("D5", 0.0, 0.7), ("F#5", 0.10, 0.7), ("A5", 0.20, 0.75), ("B5", 0.31, 0.8),
           ("D6", 0.43, 0.9), ("F#6", 0.58, 1.1)]
    for k, (nm, at, dur) in enumerate(seq):
        mix(win, pluck(NOTE[nm], dur, amp=0.5, decay=0.997, seed=100 + k, bright=0.62), at)
    mix(win, pluck(NOTE["D5"], 1.2, amp=0.3, decay=0.9975, seed=201), 0.82)
    mix(win, pluck(NOTE["A5"], 1.2, amp=0.3, decay=0.9975, seed=202), 0.84)
    mix(win, pluck(NOTE["D6"], 1.2, amp=0.26, decay=0.9975, seed=203), 0.86)
    fade = int(0.25 * SR)
    for i in range(fade):
        win[len(win) - 1 - i] *= i / fade
    write_wav("sfx_win.wav", win, peak_target=0.8)

    # 失败：三音下行，柔和低沉
    lose = [0.0] * int(1.7 * SR)
    for k, (nm, at) in enumerate([("A4", 0.0), ("F#4", 0.22), ("D4", 0.46)]):
        mix(lose, pluck(NOTE[nm], 1.05, amp=0.55, decay=0.9962, seed=300 + k, bright=0.35), at)
    lose = lowpass(lose, 0.55)
    fade = int(0.3 * SR)
    for i in range(fade):
        lose[len(lose) - 1 - i] *= i / fade
    write_wav("sfx_lose.wav", lose, peak_target=0.7)


def gen_bgm():
    """8 小节 × 4 拍，80 BPM（24s）无缝循环：古筝式拨弦旋律 + 低音 + 柔和铺底 + 回声。"""
    beat = 0.75
    bars = 8
    total = int(bars * 4 * beat * SR)
    buf = [0.0] * total

    def place(samples, start_sec, gain=1.0):
        start = int(round(start_sec * SR))
        for i, v in enumerate(samples):
            buf[(start + i) % total] += v * gain

    # 和声根音与五度（每小节）
    roots = ["D3", "B3", "A3", "D3", "D3", "B3", "A3", "D3"]
    fifths = ["A3", "F#3", "E3", "A3", "A3", "F#3", "E3", "A3"]

    for b in range(bars):
        t0 = b * 4 * beat
        root_f = NOTE[roots[b]]
        fifth_f = NOTE[fifths[b]]
        # 铺底：根音 + 五度，慢起慢落
        pad_len = int(4 * beat * SR)
        for i in range(pad_len):
            t = i / SR
            env = min(1.0, t / 0.9) * min(1.0, (pad_len / SR - t) / 0.9)
            v = 0.5 * math.sin(2 * math.pi * root_f * 0.5 * t) + 0.35 * math.sin(2 * math.pi * fifth_f * 0.5 * t)
            buf[(int(t0 * SR) + i) % total] += v * env * 0.055
        # 低音拨弦：每小节第 1 拍与第 3 拍
        place(pluck(root_f, 1.6, amp=0.2, decay=0.9965, seed=400 + b, bright=0.3), t0, 1.0)
        place(pluck(fifth_f, 1.4, amp=0.14, decay=0.996, seed=410 + b, bright=0.3), t0 + 2 * beat, 1.0)

    # 主旋律（拍 → 音名）
    melody = [
        (0, "D5", 1.0), (1, "E5", 0.5), (1.5, "F#5", 0.5), (2, "A5", 1.0), (3, "F#5", 0.5), (3.5, "E5", 0.5),
        (4, "D5", 1.0), (5, "B4", 0.5), (5.5, "D5", 0.5), (6, "E5", 1.0), (7, "B4", 1.0),
        (8, "A4", 1.0), (9, "D5", 0.5), (9.5, "E5", 0.5), (10, "F#5", 1.0), (11, "E5", 0.5), (11.5, "D5", 0.5),
        (12, "D5", 1.5), (13.5, "A4", 0.5), (14, "F#4", 1.0), (15, "E4", 0.5), (15.5, "D4", 0.5),
        (16, "D5", 0.5), (16.5, "E5", 0.5), (17, "F#5", 1.0), (18, "A5", 0.5), (18.5, "B5", 0.5), (19, "A5", 1.0),
        (20, "F#5", 1.0), (21, "E5", 0.5), (21.5, "D5", 0.5), (22, "B4", 1.0), (23, "D5", 1.0),
        (24, "E5", 1.0), (25, "D5", 0.5), (25.5, "B4", 0.5), (26, "A4", 1.0), (27, "B4", 0.5), (27.5, "D5", 0.5),
        (28, "D5", 1.0), (29, "A4", 0.5), (29.5, "F#4", 0.5), (30, "D4", 2.0),
    ]
    for k, (b0, nm, dur_beats) in enumerate(melody):
        freq = NOTE[nm]
        dur = max(0.55, dur_beats * beat + 0.45)
        amp = 0.46 if dur_beats >= 1.0 else 0.38
        place(pluck(freq, dur, amp=amp, decay=0.9968, seed=500 + k, bright=0.58), b0 * beat, 1.0)

    # 稀疏点缀：高八度泛音（每两小节一次，很轻）
    for k, b0 in enumerate([6.5, 14.5, 22.5, 30.5]):
        nm = ["A5", "D6", "F#5", "A5"][k]
        place(pluck(NOTE[nm] * 2, 0.9, amp=0.07, decay=0.997, seed=700 + k, bright=0.7), b0 * beat, 1.0)

    # 环形回声（保持循环无缝）：两路延迟
    d1 = int(0.32 * SR)
    d2 = int(0.64 * SR)
    out = [buf[i] + 0.20 * buf[(i - d1) % total] + 0.07 * buf[(i - d2) % total] for i in range(total)]
    write_wav("bgm_table.wav", out, peak_target=0.62)


if __name__ == "__main__":
    os.makedirs(RAW, exist_ok=True)
    gen_sfx()
    gen_bgm()