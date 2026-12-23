#!/usr/bin/env python3
"""Builds words.tsv from the curated lists, aligning every letter with its sound.
Usage: build.py <fa_full.txt frequency file> <output.tsv>"""
import sys, glob, os, re
HERE = os.path.dirname(os.path.abspath(__file__))
ZWNJ = "\u200c"
CONS = {'ب':'b','پ':'p','ت':'t','ث':'s','ج':'j','چ':'c','ح':'h','خ':'x','د':'d','ذ':'z','ر':'r','ز':'z','ژ':'Z','س':'s','ش':'S','ص':'s','ض':'z','ط':'t','ظ':'z','غ':'q','ف':'f','ق':'q','ک':'k','گ':'g','ل':'l','م':'m','ن':'n'}
SHORT = "aeo"; VOWELS = "aeoAiu"

def align(word, ph):
    L = [c for c in word if c != ZWNJ]; memo = {}
    def go(i, j):
        if (i, j) in memo: return memo[(i, j)]
        res = None
        if i == len(L) and j == len(ph): res = []
        else:
            moves = []  # (letters used, phonemes used, sound)
            c = L[i] if i < len(L) else None
            p = ph[j] if j < len(ph) else ''
            if c:
                if c in CONS:
                    if p == CONS[c]: moves.append((1,1,p))
                    if c=='ن' and p=='m' and i+1 < len(L) and L[i+1]=='ب': moves.append((1,1,'m'))
                elif c == 'آ':
                    if p == 'A': moves.append((1,1,'A'))
                    if ph[j:j+2] == "'A": moves.append((1,2,'A'))
                elif c == 'ا':
                    if p == 'A': moves.append((1,1,'A'))
                    if p and p in SHORT and (i == 0 or L[i-1]=='ا' or (ZWNJ+'ا') in word): moves.append((1,1,p))
                    if p and p in "iu": moves.append((1,0,''))
                    if i == len(L)-1 and ph[j:] == 'an': moves.append((1,2,'an'))
                elif c == 'و':
                    if p == 'v': moves.append((1,1,'v'))
                    if p and p in 'uo': moves.append((1,1,p))
                    if p == 'w': moves.append((1,1,'ow'))
                    if i and L[i-1]=='خ' and i+1 < len(L) and L[i+1]=='ا': moves.append((1,0,''))
                elif c == 'ی':
                    if p and p in 'yi': moves.append((1,1,p))
                    if p == 'A' and i == len(L)-1: moves.append((1,1,'A'))
                elif c == 'ه':
                    if p == 'h': moves.append((1,1,'h'))
                    if p and p in 'ae': moves.append((1,1,p))
                elif c in 'عئأؤء':
                    if p == "'": moves.append((1,1,"'"))
                    moves.append((1,0,''))
            if p and p in SHORT: moves.append((0,1,None))          # unwritten short vowel
            if j and p == ph[j-1] and p not in VOWELS: moves.append((0,1,None))  # tashdid
            if p == 'y' and j and ph[j-1] == 'i': moves.append((0,1,None))       # glide
            if p == "'": moves.append((0,1,None))
            for li, pj, s in moves:
                r = go(i+li, j+pj)
                if r is not None:
                    res = ([s] if li else []) + r; break
        memo[(i, j)] = res
        return res
    return go(0, 0)

def norm(w): return w.replace('ي','ی').replace('ك','ک')

def entries():
    for f in ["nouns1","nouns2","nouns3","nouns4","nouns5","nouns6","adj","misc"]:
        pos = None
        for line in open(f"{HERE}/{f}.txt", encoding="utf-8"):
            if line.startswith('#'): pos = line[1:].strip(); continue
            for tok in line.split():
                w, tr = tok.split(':'); yield w, pos, tr, False
    for line in open(f"{HERE}/verbs.txt", encoding="utf-8"):
        if line.startswith('#') or not line.strip(): continue
        past, pres, imp = line.split()
        p, pt = past.split(':'); r, rt = pres.split(':')
        yield p+'ن', 'v', pt+'an', False
        for suf, st in [('م','am'),('','') ,('یم','im'),('ند','and'),('ه','e')]:
            yield p+suf, 'v', pt+st, True
        if p[0] not in 'اآ': yield 'ن'+p, 'v', 'na'+pt, True
        if rt != '-':
            glide = rt[-1] in 'Au'
            for suf, st in [('م','am'),('د','ad'),('یم','im'),('ند','and')]:
                g, gt = ('ی','y') if glide and suf != 'یم' else (('ی','y') if glide else ('',''))
                yield 'می'+ZWNJ+r+g+suf, 'v', 'mi'+rt+gt+st, True
                yield 'نمی'+ZWNJ+r+g+suf, 'v', 'nemi'+rt+gt+st, True
        if imp != '-':
            w, t = imp.split(':'); yield w, 'v', t, False

def main(freqfile, out):
    freq = {}
    for line in open(freqfile, encoding="utf-8"):
        parts = line.split()
        if len(parts) == 2:
            w = norm(parts[0]); freq[w] = freq.get(w, 0) + int(parts[1])
    seen, rows, bad, missing = set(), [], [], []
    for w, pos, tr, generated in entries():
        w = norm(w); n = len(w.replace(ZWNJ, ''))
        if w in seen or n < 2 or n > 10: continue
        s = align(w, tr)
        if s is None: bad.append(f"{w}:{tr}"); continue
        c = freq.get(w, 0)
        if ZWNJ in w: c = max(c, freq.get(w.replace(ZWNJ,''), 0))
        # generated verb forms must be really used in the corpus
        if generated and c < 30: continue
        if c == 0: missing.append(w)
        seen.add(w); rows.append((w, pos, tr, c, ",".join(s)))
    rows.sort(key=lambda r: (-r[3], r[0]))
    with open(out, "w", encoding="utf-8") as f:
        f.write("# word\tpos\ttranslit\tfrequency\tletter_sounds\n")
        for r in rows: f.write("\t".join(map(str, r)) + "\n")
    from collections import Counter
    print("words:", len(rows), dict(Counter(r[1] for r in rows)))
    print("ALIGN FAIL:", bad); print("NOT IN CORPUS:", missing)

if __name__ == "__main__": main(sys.argv[1], sys.argv[2])
