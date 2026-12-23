#!/usr/bin/env python3
"""Builds the audio pack (ogg files + manifest.tsv) offline with a Piper Persian voice.

Phonemes are taken from the word bank transliteration, not guessed from spelling, so unwritten
short vowels are pronounced as recorded in the bank. A file named <id>.wav in
tools/audio/recordings/ (a human recording) always replaces the synthetic one.

Usage: generate.py --model voice.onnx --words words.tsv --out audio_dist [--limit N]
Requires: pip install onnxruntime numpy ; ffmpeg
"""
import argparse, hashlib, json, os, subprocess
from multiprocessing import Pool
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
IPA = {'a':'a','e':'e','o':'o','A':'ɑː','i':'iː','u':'uː','b':'b','p':'p','t':'t','s':'s','j':'dʒ',
       'c':'tʃ','h':'h','x':'x','d':'d','z':'z','r':'r','Z':'ʒ','S':'ʃ','q':'q','f':'f','k':'k',
       'g':'g','l':'l','m':'m','n':'n','v':'v','y':'j','w':'w',"'":'ʔ'}
VOWELS = set('aeoAiu')
STOPS = ['b','p','t','d','k','g','q','c','j',"'"]
LETTER_IDS = {'A':'aa','S':'sh','Z':'zh','c':'ch','x':'kh',"'":'hamze'}
SOUNDS = list('aeoAiu') + ['ow','an'] + list("bptsjchxdzrZSqfkglmnvy'")
VERSION = 1  # raise to make every client download all files again
session = None

def word_id(w): return "w_" + hashlib.sha256(w.encode()).hexdigest()[:16]
def letter_id(c): return "l_" + LETTER_IDS.get(c, c)

def phonemes(translit):
    """IPA with stress on the last syllable, the usual Persian pattern."""
    out = [IPA[c] for c in translit]
    nuclei = [i for i, c in enumerate(translit) if c in VOWELS]
    if nuclei:
        i = nuclei[-1]
        out[i] = 'ˈ' + out[i]
    return ''.join(out)

def init(model):
    global session, id_map, rate
    import onnxruntime as ort
    opts = ort.SessionOptions(); opts.intra_op_num_threads = 1
    session = ort.InferenceSession(model, opts, providers=["CPUExecutionProvider"])
    cfg = json.load(open(model + ".json", encoding="utf-8"))
    id_map, rate = cfg["phoneme_id_map"], cfg["audio"]["sample_rate"]

def synth(ipa, length_scale):
    ids = list(id_map["^"])
    for ch in ipa:
        ids += id_map[ch] + id_map["_"]
    ids += id_map["$"]
    audio = session.run(None, {
        "input": np.array([ids], dtype=np.int64),
        "input_lengths": np.array([len(ids)], dtype=np.int64),
        "scales": np.array([0.4, length_scale, 0.5], dtype=np.float32),
    })[0].squeeze()
    return audio

def trim(a):
    loud = np.where(np.abs(a) > 0.02 * max(np.abs(a).max(), 1e-6))[0]
    if len(loud) == 0: return a
    pad = int(rate * 0.03)
    return a[max(loud[0] - pad, 0): loud[-1] + pad]

def render_letter(code):
    if code == 'ow': return trim(synth('ˈoːw', 2.0))
    if code == 'an': return trim(synth('ˈaːn', 1.8))
    if code in VOWELS:
        ipa = IPA[code] if IPA[code].endswith('ː') else IPA[code] + 'ː'
        return trim(synth('ˈ' + ipa, 2.2))
    if code in STOPS:
        # A stop cannot be voiced alone: keep only its release and a very short vowel.
        a = trim(synth(IPA[code] + 'ˈe', 1.3))[:int(rate * 0.20)]
    else:
        # A lone continuant comes out as a click, so it is lengthened.
        a = trim(synth((IPA[code] + 'ː') * 3, 2.0))[:int(rate * 0.45)]
    fade = min(len(a), int(rate * 0.04))
    a[len(a) - fade:] *= np.linspace(1, 0, fade)
    return a

def encode(samples, path):
    peak = max(np.abs(samples).max(), 1e-6)
    pcm = (samples / peak * 0.9 * 32767).astype(np.int16).tobytes()
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(rate), "-ac", "1",
                    "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "3", path], input=pcm, check=True)

def work(job):
    ident, kind, text, out = job
    path = os.path.join(out, ident + ".ogg")
    recording = os.path.join(HERE, "recordings", ident + ".wav")
    if os.path.exists(recording):
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", recording, "-ac", "1",
                        "-c:a", "libvorbis", "-q:a", "4", path], check=True)
    else:
        encode(render_letter(text) if kind == "letter" else trim(synth(phonemes(text), 1.15)), path)
    return ident

def main():
    p = argparse.ArgumentParser()
    p.add_argument("--model", required=True); p.add_argument("--words", required=True)
    p.add_argument("--out", default="audio_dist"); p.add_argument("--limit", type=int)
    a = p.parse_args(); os.makedirs(a.out, exist_ok=True)
    rows = [l.rstrip("\n").split("\t") for l in open(a.words, encoding="utf-8") if not l.startswith("#")]
    # Early stages use short frequent words: download those first.
    order = sorted(range(len(rows)), key=lambda i: 0.55 * i / len(rows)
                   + 0.45 * min(max((len(rows[i][0].replace('\u200c', '')) - 2) / 5, 0), 1))
    jobs = [(letter_id(c), "letter", c, a.out) for c in SOUNDS]
    jobs += [(word_id(rows[i][0]), "word", rows[i][2], a.out) for i in order][:a.limit]
    with Pool(os.cpu_count(), init, (a.model,)) as pool:
        for n, _ in enumerate(pool.imap(work, jobs, chunksize=8), 1):
            if n % 250 == 0: print(n, "/", len(jobs), flush=True)
    with open(os.path.join(a.out, "manifest.tsv"), "w", encoding="utf-8") as m:
        m.write("# id\tpath\tsize\tsha256\trevision\tpriority\n")
        for priority, (ident, *_) in enumerate(jobs):
            data = open(os.path.join(a.out, ident + ".ogg"), "rb").read()
            m.write(f"{ident}\t{ident}.ogg\t{len(data)}\t{hashlib.sha256(data).hexdigest()}\t{VERSION}\t{priority}\n")
    print("done:", len(jobs), "files")

if __name__ == "__main__": main()
