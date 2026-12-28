# -*- coding: utf-8 -*-
"""0.21.1 大同话语音包（dm/df）下载与体检：
读取 scripts/_voice_v2/{dm,df}_urls.txt（audio_to_audio_plus 以真实抖音大同方言音频为口音参考生成的 57×2 条），
逐条 curl 下载到 scripts/_voice_v2/raw/<v>/<key>.wav，并输出时长/采样率/声道/响度体检表。
"""
import array
import json
import math
import os
import subprocess
import sys
import wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BASE = os.path.join(ROOT, "scripts", "_voice_v2")
RAW = os.path.join(BASE, "raw")
CURL = r"C:\windows\system32\curl.exe"


def load_urls(variant):
    out = {}
    with open(os.path.join(BASE, "%s_urls.txt" % variant), encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if "=" not in line:
                continue
            k, u = line.split("=", 1)
            out[k.strip()] = u.strip()
    return out


def probe(path):
    with wave.open(path, "rb") as w:
        ch, sr, sw, n = w.getnchannels(), w.getframerate(), w.getsampwidth(), w.getnframes()
        pcm = array.array("h")
        pcm.frombytes(w.readframes(n))
    if ch > 1:
        pcm = pcm[::ch]
    rms = math.sqrt(sum(v * v for v in pcm) / max(1, len(pcm))) / 32768.0
    peak = max(abs(v) for v in pcm) / 32768.0 if len(pcm) else 0.0
    return {"ch": ch, "sr": sr, "bits": sw * 8, "dur": round(n / sr, 2), "rms": round(rms, 4), "peak": round(peak, 3)}


def main():
    report = {}
    for v in ("dm", "df"):
        urls = load_urls(v)
        vdir = os.path.join(RAW, v)
        os.makedirs(vdir, exist_ok=True)
        report[v] = {}
        for key, url in urls.items():
            dst = os.path.join(vdir, key + ".wav")
            if not os.path.exists(dst) or os.path.getsize(dst) < 4000:
                subprocess.run([CURL, "-sL", "--retry", "3", "--retry-all-errors", "-o", dst, url], check=False)
            try:
                info = probe(dst)
            except Exception as exc:  # noqa: BLE001
                info = {"error": str(exc)}
            info["url"] = url
            report[v][key] = info
    json.dump(report, open(os.path.join(BASE, "gen_report.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    for v in ("dm", "df"):
        rows = report[v]
        bad = [k for k, r in rows.items() if "error" in r or r.get("dur", 0) < 0.35]
        durs = sorted(r.get("dur", 0) for r in rows.values())
        print("%s: %d clips, dur min/med/max = %.2f/%.2f/%.2f, bad=%s" % (
            v, len(rows), durs[0], durs[len(durs) // 2], durs[-1], bad))
        for k, r in rows.items():
            if "error" in r:
                print("   ERR", k, r)
        for k in ("turn", "bury_wait", "win", "bj", "s10", "pa"):
            if k in rows:
                print("   %-9s %s" % (k, rows[k]))


if __name__ == "__main__":
    sys.exit(main())