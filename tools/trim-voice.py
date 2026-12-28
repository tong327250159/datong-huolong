# -*- coding: utf-8 -*-
"""语音母带处理：裁静音 / 保留自然停顿 / 响度统一 / 轻微牌桌空间感，输出到 assets/voice/<variant>/<key>.wav

0.21.1「真实大同方言参考重制」：
- 源文件优先级：scripts/_voice_v2/raw/<variant>（audio_to_audio_plus 以抖音真实大同话音频为参考重生成，
  目前只有 dm/df）→ scripts/_voice_new/raw/<variant>（0.18.0 生成）→ scripts/_voice_tmp/<variant>（cm/cf 等）；
- 不再把 >0.30s 的停顿一律压成 0.14s：只在停顿 >0.55s 时收成约 0.55s 内保留自然换气；
- 按活动段 RMS 统一响度（而不是每句都顶到 0.9 峰值），带软限幅避免爆音；
- 叠一层很轻的短混响/早期反射（湿声约 9%），让声音像在牌桌房间里录的而不是干棚音；
- 输出统一 24kHz 单声道 16bit PCM（VoicePackAssetsTest 断言）。

依赖只保留 numpy（不依赖 soundfile/ffmpeg）：读写 WAV 用标准库 wave，44.1k 立体声 -> 24k 单声道
用窗函数 sinc 低通 + 线性插值重采样。
"""
import json
import os
import sys
import wave

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TMP = os.path.join(ROOT, "scripts", "_voice_tmp")
NEW_RAW = os.path.join(ROOT, "scripts", "_voice_new", "raw")
V2_RAW = os.path.join(ROOT, "scripts", "_voice_v2", "raw")
DST = os.path.join(ROOT, "android", "app", "src", "main", "assets", "voice")
TARGET_SR = 24000
TARGET_RMS = 0.135


def resample_linear(x, sr):
    if sr == TARGET_SR:
        return x.astype(np.float32)
    # 先做窗函数 sinc 低通（截止 0.45 * 目标采样率），避免降采样混叠
    cutoff = 0.45 * TARGET_SR / sr
    half = 32
    n = np.arange(-half, half + 1, dtype=np.float64)
    h = np.sinc(2.0 * cutoff * n) * np.hanning(2 * half + 3)[1:-1]
    h = (h / h.sum()).astype(np.float32)
    if len(x) > len(h):
        xf = np.convolve(x.astype(np.float32), h, mode="same")
    else:
        xf = x.astype(np.float32)
    n_out = int(round(len(xf) * TARGET_SR / sr))
    if n_out <= 0:
        return np.zeros(0, dtype=np.float32)
    xi = np.linspace(0, len(xf) - 1, n_out)
    return np.interp(xi, np.arange(len(xf)), xf).astype(np.float32)


def load_mono(path):
    with wave.open(path, "rb") as w:
        sr = w.getframerate()
        ch = w.getnchannels()
        sw = w.getsampwidth()
        n = w.getnframes()
        raw = w.readframes(n)
    if sw == 2:
        data = np.frombuffer(raw, dtype="<i2").astype(np.float32) / 32768.0
    elif sw == 1:
        data = (np.frombuffer(raw, dtype=np.uint8).astype(np.float32) - 128.0) / 128.0
    elif sw == 3:
        b = np.frombuffer(raw, dtype=np.uint8).reshape(-1, 3).astype(np.int32)
        v = b[:, 0] | (b[:, 1] << 8) | (b[:, 2] << 16)
        v = np.where(v >= 0x800000, v - 0x1000000, v)
        data = v.astype(np.float32) / 8388608.0
    elif sw == 4:
        data = np.frombuffer(raw, dtype="<i4").astype(np.float32) / 2147483648.0
    else:
        raise RuntimeError("unsupported sample width %d: %s" % (sw, path))
    if ch > 1:
        data = data.reshape(-1, ch).mean(axis=1)
    return resample_linear(data, sr)


def save_wav16(path, y, sr):
    pcm = np.clip(y, -0.98, 0.98)
    pcm = np.round(pcm * 32767.0).astype("<i2")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(pcm.tobytes())


def speech_islands(x):
    """20ms 窗/10ms 步长能量，返回 [(start_sample, end_sample)] 语音岛。"""
    win = int(0.02 * TARGET_SR)
    hop = int(0.01 * TARGET_SR)
    n = len(x)
    if n < win * 2:
        return [(0, n)]
    count = 1 + (n - win) // hop
    # 用累计平方和算 RMS，避免逐帧 Python 循环太慢
    sq = np.concatenate([[0.0], np.cumsum(x.astype(np.float64) ** 2)])
    starts = np.arange(count) * hop
    frames = sq[starts + win] - sq[starts]
    rms = np.sqrt(np.maximum(frames, 0) / win)
    top = float(rms.max()) or 1.0
    thr = max(top * 0.07, 0.004)
    active = rms > thr
    merge_gap = int(0.26 * TARGET_SR / hop)
    raw = []
    start = last = None
    for i, on in enumerate(active):
        if not on:
            continue
        if start is None:
            start = last = i
        elif i - last > merge_gap:
            raw.append((start, last))
            start = last = i
        else:
            last = i
    if start is not None:
        raw.append((start, last))
    islands = []
    for a, b in raw:
        dur = ((b - a) * hop + win) / TARGET_SR
        if dur < 0.12:
            continue
        islands.append((a * hop, min(n, b * hop + win)))
    if not islands:
        on_idx = np.flatnonzero(active)
        if len(on_idx) == 0:
            return [(0, n)]
        return [(int(on_idx[0] * hop), min(n, int(on_idx[-1] * hop + win)))]
    return islands


def add_room(x):
    """很轻的牌桌房间感：近场早期反射 + 短扩散尾音，湿声约 9%，不糊字。"""
    sr = TARGET_SR
    ir_len = int(0.26 * sr)
    rng = np.random.default_rng(20261218)
    tail = rng.standard_normal(ir_len).astype(np.float32) * 0.012
    # 尾部平滑并指数衰减
    k = np.ones(48, dtype=np.float32) / 48.0
    tail = np.convolve(tail, k, mode="same")
    t = np.arange(ir_len, dtype=np.float32) / sr
    tail *= np.exp(-t / 0.070)
    tail[: int(0.012 * sr)] = 0.0
    wet = np.convolve(x, tail, mode="full")[: len(x)]
    # 早期反射（几处墙面/桌面反射）
    echo = np.zeros_like(x)
    for delay_ms, gain in ((9.5, 0.13), (17.0, -0.08), (29.0, 0.065), (43.0, -0.04)):
        d = int(delay_ms * 0.001 * sr)
        if d < len(x):
            echo[d:] += x[: len(x) - d] * gain
    return x + 0.085 * wet + 0.10 * echo


def process(src_path, dst_path):
    x = load_mono(src_path)
    if len(x) == 0:
        raise RuntimeError("empty audio: %s" % src_path)
    x = x - float(x.mean())
    islands = speech_islands(x)
    first_start = islands[0][0]
    last_end = islands[-1][1]
    start = max(0, first_start - int(0.018 * TARGET_SR))
    end = min(len(x), last_end + int(0.060 * TARGET_SR))

    # 只压缩 >0.55s 的长停顿到约 0.34s（保留正常换气/分句停顿）
    pieces = []
    pos = start
    max_gap = int(0.55 * TARGET_SR)
    for i in range(len(islands) - 1):
        gap_start = islands[i][1]
        gap_end = islands[i + 1][0]
        if gap_end - gap_start > max_gap:
            keep_head = int(0.13 * TARGET_SR)
            keep_tail = int(0.21 * TARGET_SR)
            cut_a = gap_start + keep_head
            cut_b = gap_end - keep_tail
            if cut_b > cut_a:
                pieces.append((pos, min(max(pos, cut_a), end)))
                pos = max(start, cut_b)
    pieces.append((pos, end))
    clip = np.concatenate([x[a:b] for a, b in pieces if b > a])
    if len(clip) == 0:
        clip = x

    # 轻微房间混响
    clip = add_room(clip).astype(np.float32)

    # 按 RMS 统一响度（避免有的句轻有的句炸），再用软限幅保护峰值
    rms = float(np.sqrt(np.mean(clip.astype(np.float64) ** 2))) or 1e-6
    gain = TARGET_RMS / rms
    y = clip * gain
    # 软限幅：0.86 以下线性，以上平滑压到 0.97 以内
    mag = np.abs(y)
    knee = 0.86
    limit = 0.965
    over = mag > knee
    y[over] = np.sign(y[over]) * (knee + (limit - knee) * np.tanh((mag[over] - knee) / (limit - knee)))

    # 首尾淡入淡出，避免咔哒声
    fade_in = max(1, int(0.006 * TARGET_SR))
    fade_out = max(1, int(0.045 * TARGET_SR))
    if len(y) > fade_in + fade_out:
        y[:fade_in] *= np.linspace(0.0, 1.0, fade_in, dtype=np.float32)
        y[-fade_out:] *= np.linspace(1.0, 0.0, fade_out, dtype=np.float32)

    y = np.clip(y, -0.98, 0.98).astype(np.float32)
    save_wav16(dst_path, y, TARGET_SR)
    return len(y) / TARGET_SR


def source_dir(variant):
    for root in (V2_RAW, NEW_RAW):
        d = os.path.join(root, variant)
        if os.path.isdir(d) and any(f.endswith(".wav") for f in os.listdir(d)):
            return d
    return os.path.join(TMP, variant)


def main():
    total = 0
    count = 0
    details = {}
    only = [a for a in sys.argv[1:] if not a.startswith("-")]
    for variant in sorted(os.listdir(DST)):
        vdir = os.path.join(DST, variant)
        if not os.path.isdir(vdir):
            continue
        if only and variant not in only:
            continue
        src = source_dir(variant)
        if not os.path.isdir(src):
            print("skip %s (no source dir)" % variant, file=sys.stderr)
            continue
        durs = []
        keys = sorted(f[:-4] for f in os.listdir(src) if f.endswith(".wav"))
        for name in sorted(os.listdir(vdir)):
            if not name.endswith(".wav"):
                continue
            if name[:-4] not in keys:
                print("missing raw for %s/%s, keep old asset" % (variant, name), file=sys.stderr)
                continue
            dst = os.path.join(vdir, name)
            dur = process(os.path.join(src, name), dst)
            durs.append(dur)
            total += os.path.getsize(dst)
            count += 1
        details[variant] = {
            "count": len(durs),
            "avg_sec": round(sum(durs) / max(1, len(durs)), 3),
            "min_sec": round(min(durs), 3) if durs else 0,
            "max_sec": round(max(durs), 3) if durs else 0,
            "source": os.path.relpath(src, ROOT).replace("\\", "/"),
        }
    report_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "_voice_new", "master_report.json")
    report = {"clips": count, "bytes": total, "target_sr": TARGET_SR, "target_rms": TARGET_RMS, "variants": details}
    if os.path.isdir(os.path.dirname(report_path)):
        with open(report_path, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=2)
    print("clips=%d bytes=%d" % (count, total))
    print(json.dumps(details, ensure_ascii=False))


if __name__ == "__main__":
    sys.exit(main())