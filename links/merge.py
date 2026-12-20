#!/usr/bin/env python3
"""Junta los enlaces nuevos (links/incoming/*.txt, que deja el portero) en links/songs.txt.
Cada línea es: clave<TAB>id del vídeo. La clave es «artista|título» normalizados. Un enlace ya publicado no se cambia."""
import glob, os, re
BASE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE, "songs.txt")
LINE = re.compile(r"^([^\t\n|]{1,200}\|[^\t\n|]{1,200})\t([A-Za-z0-9_-]{11})$")

def read(path):
    rows = []
    with open(path, encoding="utf-8") as f:
        for ln in f:
            m = LINE.match(ln.rstrip("\n"))
            if m: rows.append((m.group(1), m.group(2)))
    return rows

links = {}
if os.path.exists(OUT):
    for k, v in read(OUT): links.setdefault(k, v)
before = len(links)
files = sorted(glob.glob(os.path.join(BASE, "incoming", "*.txt")))
for p in files:
    for k, v in read(p): links.setdefault(k, v)      # el primero manda: lo publicado no se pisa
    os.remove(p)
with open(OUT, "w", encoding="utf-8", newline="\n") as f:
    for k in sorted(links): f.write(k + "\t" + links[k] + "\n")
print(f"{before} -> {len(links)} enlaces ({len(files)} archivos nuevos)")
