# -*- coding: utf-8 -*-
"""采集抖音上的大同方言短视频音轨，供大同话语音包做口音参考（不直接使用原视频人声做游戏语音）。

流程：抖音分享页 HTML 的 _ROUTER_DATA → video.play_addr.url_list（playwm 换 play 去水印）→ 下载 mp4
→ ffmpeg 抽 24kHz 单声道 wav → 输出每条的时长/响度/语音段（纯标准库，不依赖 numpy/soundfile）。

用法：
    python scripts/collect-dialect-refs.py <video_id> [<video_id> ...]
输出：
    scripts/_dialect_src/<id>.mp4 / <id>.wav / index.json
"""
import array
import json
import math
import os
import re
import subprocess
import sys
import urllib.request
import wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "scripts", "_dialect_src")
FFMPEG = os.environ.get(
    "FFMPEG_BIN",
    r"C:\Users\tong\AppData\Roaming\bilibili\ffmpeg\ffmpeg.exe",
)
UA = (
    "Mozilla/5.0 (iPhone; CPU iPhone OS 16_6 like Mac OS X) AppleWebKit/605.1.15 "
    "(KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1"
)
SR = 24000


def fetch(url: str, timeout: int = 40) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


def resolve(video_id: str):
    page = fetch("https://www.iesdouyin.com/share/video/%s/" % video_id).decode("utf-8", "ignore")
    m = re.search(r"_ROUTER_DATA\s*=\s*(\{.*?\})\s*</script>", page, re.S)
    if not m:
        raise RuntimeError("no _ROUTER_DATA for %s" % video_id)
    data = json.loads(m.group(1))
    found = {}

    def walk(node):
        if isinstance(node, dict):
            if "video" in node and isinstance(node["video"], dict) and "play_addr" in node["video"]:
                va = node["video"]["play_addr"]
                urls = va.get("url_list") or []
                if urls and "play" not in found:
                    found["play"] = urls[0]
                    found["video_id"] = va.get("uri")
                    found["desc"] = (node.get("desc") or "").strip()
                    found["duration"] = node.get("duration")
                    author = node.get("author") or {}
                    found["author"] = author.get("nickname")
            for v in node.values():
                walk(v)
        elif isinstance(node, list):
            for v in node:
                walk(v)

    walk(data)
    if not found:
        raise RuntimeError("no play_addr in _ROUTER_DATA for %s" % video_id)
    return found


def speech_segments(pcm, sr: int = SR):
    """返回语音段（20ms 窗能量门限），单位秒。pcm: array('h')。"""
    win = int(0.02 * sr)
    hop = int(0.01 * sr)
    n = len(pcm)
    if n < win * 2:
        return []
    # 每 10ms 的平方和（整数运算足够快）
    prefix = [0.0] * (n + 1)
    acc = 0.0
    for i in range(n):
        v = pcm[i]
        acc += v * v
        prefix[i + 1] = acc
    count = 1 + (n - win) // hop
    rms = []
    for i in range(count):
        s = i * hop
        rms.append(math.sqrt(max(prefix[s + win] - prefix[s], 0.0) / win) / 32768.0)
    top = max(rms) or 1.0
    thr = max(top * 0.08, 0.003)
    segs = []
    start = last = None
    for i, r in enumerate(rms):
        on = r > thr
        if not on:
            continue
        if start is None:
            start = last = i
        elif i - last > 30:  # 0.30s 以上静音算断开
            segs.append((start * hop / sr, (last * hop + win) / sr))
            start = last = i
        else:
            last = i
    if start is not None:
        segs.append((start * hop / sr, (last * hop + win) / sr))
    return [(round(a, 2), round(b, 2)) for a, b in segs if b - a >= 0.45]


def main():
    os.makedirs(OUT, exist_ok=True)
    idx_path = os.path.join(OUT, "index.json")
    index = {}
    if os.path.exists(idx_path):
        index = json.load(open(idx_path, encoding="utf-8"))
    for vid in sys.argv[1:]:
        dst_mp4 = os.path.join(OUT, vid + ".mp4")
        dst_wav = os.path.join(OUT, vid + ".wav")
        meta = resolve(vid)
        play_url = meta["play"].replace("playwm", "play")
        if not os.path.exists(dst_mp4) or os.path.getsize(dst_mp4) < 50_000:
            # 用 curl 下载，断流自动重试（urllib 对大文件偶发 IncompleteRead）
            for attempt in range(4):
                subprocess.run(
                    ["curl.exe", "-sL", "--retry", "3", "--retry-all-errors", "-A", UA, "--max-time", "180",
                     "-o", dst_mp4, play_url],
                    check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                )
                if os.path.exists(dst_mp4) and os.path.getsize(dst_mp4) > 200_000:
                    break
            else:
                raise RuntimeError("download failed: %s" % vid)
        subprocess.run(
            [FFMPEG, "-y", "-i", dst_mp4, "-vn", "-ac", "1", "-ar", str(SR), "-c:a", "pcm_s16le", dst_wav],
            check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )
        with wave.open(dst_wav, "rb") as w:
            pcm = array.array("h")
            pcm.frombytes(w.readframes(w.getnframes()))
        dur = len(pcm) / SR
        rms = math.sqrt(sum(v * v for v in pcm) / max(1, len(pcm))) / 32768.0
        peak = max(abs(v) for v in pcm) / 32768.0 if len(pcm) else 0.0
        segs = speech_segments(pcm)
        idx = index.setdefault(vid, {})
        idx.update({
            "author": meta.get("author"),
            "desc": meta.get("desc"),
            "duration_s": round(dur, 2),
            "rms": round(rms, 4),
            "peak": round(peak, 4),
            "speech_segments": segs,
            "wav_bytes": os.path.getsize(dst_wav),
            "mp4_bytes": os.path.getsize(dst_mp4),
        })
        print("%s | %s | %s | dur=%.1fs rms=%.3f segs=%d" % (
            vid, meta.get("author"), (meta.get("desc") or "")[:36].replace("\n", " "), dur, rms, len(segs)))
        print("   segs:", segs[:24])
    json.dump(index, open(idx_path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print("saved index ->", idx_path)


if __name__ == "__main__":
    main()