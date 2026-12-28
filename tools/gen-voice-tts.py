# -*- coding: utf-8 -*-
"""普通话语音包（cm/cf）生成器：edge-tts 神经语音

0.16.1 起：dm/df 两套大同话语音包改由 seed-audio 的 text_to_audio_plus / audio_to_audio_plus
按「晋语大包片大同城里口音」提示词生成（45 条短句用同一 T2A 参考音色做 A2A 保持音色一致，
原始 WAV 与录音来源记录在 scripts/_voice_tmp/{dm,df} 与 scripts/_a2a_urls.json），
trim-voice.py 再统一裁静音/压缩分句停顿/转 24kHz 单声道写回 assets/voice。本脚本默认只重生成
cm,cf（普通话），避免误跑把大同话又覆盖成普通话；确实要重跑全部四套时显式传 --variants cm,cf,dm,df。

用法（Windows）：
    "C:\\Program Files\\Freefall\\brain\\python\\python.exe" -B scripts/gen-voice-tts.py
    # 只重生成某几套：... gen-voice-tts.py --variants cm,cf

说明：
- 台词来自 scripts/voice-lines.json（c=普通话 / d=大同话），每套 57 条；
- 用 edge-tts 神经语音（Yunxi 青年男声 / Xiaoxiao 温暖女声），通过 rate/pitch/volume 与逐条
  语速（报牌短促、提示句正常）制造牌桌情绪；
- 输出先落到 scripts/_voice_tmp/<variant>/<key>.wav（24kHz 16bit 单声道），再调用 trim-voice.py
  统一裁静音、淡入淡出、归一化到 assets/voice/<variant>/<key>.wav。

注意：神经 TTS 与 seed-audio 都是合成语音，不是真人录音；seed-audio 按提示词学习大同口音，
但仍需大同本地亲友实际试听，最终真人母语录音到位后用同名 WAV 覆盖即可。
"""
import argparse
import asyncio
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import wave

import edge_tts
import numpy as np
import soundfile as sf

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TMP = os.path.join(ROOT, "scripts", "_voice_tmp")
LINES_PATH = os.path.join(ROOT, "scripts", "voice-lines.json")

# variant: c=普通话 d=大同话 m=男声 f=女声
VOICES = {
    "cm": {"voice": "zh-CN-YunxiNeural", "rate": 12, "pitch": "+0Hz", "volume": "+0%", "lang": "c"},
    "cf": {"voice": "zh-CN-XiaoxiaoNeural", "rate": 12, "pitch": "+0Hz", "volume": "+0%", "lang": "c"},
    "dm": {"voice": "zh-CN-YunjianNeural", "rate": 14, "pitch": "-3Hz", "volume": "+8%", "lang": "d"},
    "df": {"voice": "zh-CN-XiaoyiNeural", "rate": 14, "pitch": "+2Hz", "volume": "+8%", "lang": "d"},
}

# 短促报牌/喊话：在基础语速上再提速，做出牌桌的干脆劲
SHORT_CALL_KEYS = {
    "kill", "liu", "follow", "bj", "sj", "p2", "pbj", "psj",
    "tj", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "tjq", "tq", "tk", "ta", "t2",
    "s3", "s4", "s5", "s6", "s7", "s8", "s9", "s10", "sjq", "sq", "sk", "sa", "s2",
    "p3", "p4", "p5", "p6", "p7", "p8", "p9", "p10", "pjq", "pq", "pk", "pa",
}

SEM = asyncio.Semaphore(4)


async def synth_one(text: str, voice: str, rate_pct: int, pitch: str, volume: str, dst_wav: str, retries: int = 4) -> None:
    last_err = None
    for attempt in range(retries):
        tmp_mp3 = tempfile.mktemp(suffix=".mp3")
        try:
            async with SEM:
                comm = edge_tts.Communicate(
                    text, voice,
                    rate=("%+d%%" % rate_pct),
                    pitch=pitch,
                    volume=volume,
                )
                await comm.save(tmp_mp3)
            data, sr = sf.read(tmp_mp3, dtype="float32")
            os.remove(tmp_mp3)
            if data.ndim > 1:
                data = data.mean(axis=1)
            if len(data) / sr < 0.12:
                raise RuntimeError("clip too short: %.2fs" % (len(data) / sr))
            if sr != 24000:
                # edge-tts 正常输出 24kHz；万一变化就线性重采样
                target_n = int(len(data) * 24000 / sr)
                x = np.linspace(0, len(data) - 1, target_n)
                data = np.interp(x, np.arange(len(data)), data).astype("float32")
                sr = 24000
            pcm = np.clip(data * 32767.0, -32768, 32767).astype("<i2")
            os.makedirs(os.path.dirname(dst_wav), exist_ok=True)
            with wave.open(dst_wav, "wb") as w:
                w.setnchannels(1)
                w.setsampwidth(2)
                w.setframerate(sr)
                w.writeframes(pcm.tobytes())
            return
        except Exception as exc:  # noqa: BLE001
            last_err = exc
            try:
                if os.path.exists(tmp_mp3):
                    os.remove(tmp_mp3)
            except OSError:
                pass
            await asyncio.sleep(0.6 * (attempt + 1))
    raise RuntimeError("synth failed (%s): %s" % (voice, last_err))


async def build_variant(vname: str, lines: dict) -> int:
    cfg = VOICES[vname]
    vdir = os.path.join(TMP, vname)
    if os.path.isdir(vdir):
        shutil.rmtree(vdir)
    os.makedirs(vdir, exist_ok=True)
    jobs = []
    for key, row in lines.items():
        text = row.get(cfg["lang"], "")
        if not text:
            raise RuntimeError("missing %s line for key %s" % (cfg["lang"], key))
        rate = cfg["rate"] + (12 if key in SHORT_CALL_KEYS else 0)
        jobs.append(synth_one(text, cfg["voice"], rate, cfg["pitch"], cfg["volume"], os.path.join(vdir, key + ".wav")))
    await asyncio.gather(*jobs)
    print("variant %s done (%d clips, voice=%s)" % (vname, len(jobs), cfg["voice"]), flush=True)
    return len(jobs)


async def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--variants", default="cm,cf", help="comma separated: cm,cf (or add dm,df explicitly)")
    args = parser.parse_args()
    variants = [v.strip() for v in args.variants.split(",") if v.strip()]
    for v in variants:
        if v not in VOICES:
            print("unknown variant: %s" % v, file=sys.stderr)
            return 2
    with open(LINES_PATH, "r", encoding="utf-8") as f:
        lines = json.load(f)["keys"]
    os.makedirs(TMP, exist_ok=True)
    # 只清理本次要生成的变体目录，避免误删其他变体的临时文件
    for v in variants:
        vdir = os.path.join(TMP, v)
        if os.path.isdir(vdir):
            shutil.rmtree(vdir)
    t0 = time.time()
    total = 0
    for v in variants:
        total += await build_variant(v, lines)

    # 统一裁静音/淡入淡出/归一化到 assets/voice
    py = sys.executable
    subprocess.check_call([py, "-B", os.path.join(ROOT, "scripts", "trim-voice.py")])
    print("done: %d clips in %.1fs" % (total, time.time() - t0))
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))