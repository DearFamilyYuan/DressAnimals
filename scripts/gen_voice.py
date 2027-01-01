#!/usr/bin/env python3
"""Generate the bilingual voice lines for Dress Up Animals
(给小熊穿衣服)
with MiMo TTS.

Each line is synthesized twice:
  app/src/main/res/raw/<id>.wav      -> English (default)
  app/src/main/res/raw-zh/<id>.wav   -> Chinese (zh* locales)

Android's locale resource rule then picks the language automatically
(same convention as the sibling projects).

The TTS CLI is passed via the MIMO_TTS environment variable (absolute
path to mimo_tts.py) so no machine-specific path is committed:

  MIMO_TTS=/path/to/mimo_tts.py python3 scripts/gen_voice.py

Requires: the MiMo TTS skill launcher (mimo_tts.py) and ffmpeg on PATH.
Re-runnable; existing outputs are skipped unless --force is given.
Parallel workers: TTS_WORKERS (default 4).
"""
import os
import re
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor, as_completed

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
RAW = os.path.join(ROOT, "app", "src", "main", "res", "raw")        # English
RAW_ZH = os.path.join(ROOT, "app", "src", "main", "res", "raw-zh")  # Chinese

TTS = os.environ.get("MIMO_TTS", "")
WORKERS = int(os.environ.get("TTS_WORKERS", "4"))
FORCE = "--force" in sys.argv

ZH_STYLE = "活泼可爱的童声，语速稍慢，句尾上扬带着笑意"
EN_STYLE = ("A lively cheerful young child's voice, slightly slow, "
            "with a happy rising tone at the end of each sentence")
ZH_VOICE = "冰糖"
EN_VOICE = "Mia"

TARGET_PEAK_DB = -1.5
SILENCE_DB = "-45dB"
MIN_DUR, MAX_DUR = 0.5, 8.0

# (id, Chinese text, English text)
LINES = [
    # ---- flow prompts ----
    ("welcome", "来玩给小熊穿衣服吧！", "Let's dress up the animals!"),
    ("prompt", "把衣服拖到小动物身上吧！", "Drag the clothes onto the animal!"),
    # ---- one line per garment slot (the learning moment) ----
    ("slot_hat", "帽子戴好啦！", "Hat on!"),
    ("slot_top", "上衣穿好啦！", "Shirt on!"),
    ("slot_bottom", "裤子穿好啦！", "Pants on!"),
    ("slot_shoes", "鞋子穿好啦！", "Shoes on!"),
    # ---- wrong drop (never a scold) ----
    ("retry1", "哎呀，不是穿在这里的哦，再试试～", "Oops, that doesn't go there. Try again~"),
    ("retry2", "没关系，再试试看～", "That's okay, try again~"),
    # ---- the ten animals arrive ----
    ("animal_bear", "小熊来啦！", "Here comes the bear!"),
    ("animal_rabbit", "小兔来啦！", "Here comes the bunny!"),
    ("animal_cat", "小猫来啦！", "Here comes the kitten!"),
    ("animal_dog", "小狗来啦！", "Here comes the puppy!"),
    ("animal_duck", "小鸭来啦！", "Here comes the duckling!"),
    ("animal_pig", "小猪来啦！", "Here comes the piggy!"),
    ("animal_monkey", "小猴来啦！", "Here comes the monkey!"),
    ("animal_elephant", "小象来啦！", "Here comes the elephant!"),
    ("animal_fox", "小狐狸来啦！", "Here comes the fox!"),
    ("animal_penguin", "小企鹅来啦！", "Here comes the penguin!"),
    # ---- round / session celebration ----
    ("round_done1", "穿好啦，真好看！", "All dressed - you look great!"),
    ("round_done2", "转个圈圈，真可爱！", "Take a spin - so cute!"),
    ("finish", "太棒啦！所有小动物都穿好衣服啦！", "Amazing! Every animal is dressed!"),
    # ---- 10-minute session timer + goodbye ----
    ("timer_notice", "时间到啦，休息一下眼睛吧！", "Time is up! Let's take a little break!"),
    ("bye", "今天的游戏结束啦，明天再来！", "That's all for today - see you tomorrow!"),
]


def run(cmd):
    p = subprocess.run(cmd, capture_output=True, text=True)
    if p.returncode != 0:
        raise RuntimeError(f"{' '.join(cmd)}\n{p.stderr[-1500:]}")
    return p


def probe(path):
    p = subprocess.run(["ffmpeg", "-y", "-i", path, "-f", "null", "-"],
                       capture_output=True, text=True)
    m = re.search(r"Duration: (\d+):(\d+):(\d+\.\d+)", p.stderr)
    dur = int(m.group(1)) * 3600 + int(m.group(2)) * 60 + float(m.group(3))
    mv = re.search(r"max_volume: (-?\d+\.\d+) dB", p.stderr)
    peak = float(mv.group(1)) if mv else 0.0
    return dur, peak


def synth_one(line_id, text, lang):
    out_dir = RAW if lang == "en" else RAW_ZH
    out = os.path.join(out_dir, f"{line_id}.wav")
    if os.path.exists(out) and not FORCE:
        return line_id, lang, "skip"
    os.makedirs(out_dir, exist_ok=True)
    voice = ZH_VOICE if lang == "zh" else EN_VOICE
    style = ZH_STYLE if lang == "zh" else EN_STYLE
    with tempfile.TemporaryDirectory() as td:
        raw = os.path.join(td, "raw.wav")
        run(["python3", TTS, text, "--voice", voice, "--style", style,
             "--out", raw])
        # trim silence both ends (areverse trick) + 15 ms fades
        trimmed = os.path.join(td, "trim.wav")
        run(["ffmpeg", "-y", "-i", raw,
             "-af", f"silenceremove=start_periods=1:start_threshold={SILENCE_DB}:"
                    f"start_silence=0.05,areverse,"
                    f"silenceremove=start_periods=1:start_threshold={SILENCE_DB}:"
                    f"start_silence=0.05,areverse,"
                    f"afade=t=in:st=0:d=0.015,areverse,afade=t=in:st=0:d=0.015,"
                    f"areverse",
             "-ar", "44100", "-ac", "1", "-sample_fmt", "s16", trimmed])
        # peak-normalize to TARGET_PEAK_DB
        _, peak = probe(trimmed)
        gain = TARGET_PEAK_DB - peak
        run(["ffmpeg", "-y", "-i", trimmed,
             "-af", f"volume={gain:.1f}dB",
             "-ar", "44100", "-ac", "1", "-sample_fmt", "s16", out])
    dur, peak = probe(out)
    if not (MIN_DUR <= dur <= MAX_DUR):
        print(f"WARN {line_id} ({lang}): duration {dur:.2f}s out of range")
    return line_id, lang, f"{dur:.2f}s peak {peak:.1f}dB"


def main():
    if not TTS or not os.path.exists(TTS):
        sys.exit("Set MIMO_TTS=/absolute/path/to/mimo_tts.py first")
    jobs = [(lid, text, lang) for lid, zh, en in LINES
            for lang, text in (("zh", zh), ("en", en))]
    todo = [j for j in jobs
            if FORCE or not os.path.exists(
                os.path.join(RAW if j[2] == "en" else RAW_ZH, f"{j[0]}.wav"))]
    print(f"{len(jobs)} outputs total, {len(todo)} to synthesize "
          f"({WORKERS} workers)")
    errors = 0
    with ThreadPoolExecutor(max_workers=WORKERS) as ex:
        futs = {ex.submit(synth_one, *j): j for j in todo}
        for fut in as_completed(futs):
            lid, lang, info = None, None, None
            try:
                lid, lang, info = fut.result()
                print(f"[{lang}] {lid}: {info}", flush=True)
            except Exception as e:
                errors += 1
                j = futs[fut]
                print(f"ERROR {j[0]} ({j[2]}): {e}", flush=True)
    if errors:
        sys.exit(f"{errors} lines failed")
    print("done ->", RAW, "|", RAW_ZH)


if __name__ == "__main__":
    main()
