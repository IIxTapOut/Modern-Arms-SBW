"""Prüft die Basis-Stücke: wo legt ein Stück Stacheldraht oder etwas Festes dorthin, wo ein anderes Maschendraht hat?
Aufruf aus dem Repo-Ordner: python3 tools/zaunkreuz.py (gewollt sind nur die Tore der Anbauten im Kernzaun)."""
import gzip, json, glob, os, collections
d='src/main/resources/data/masbw/fob/'
fence=collections.defaultdict(set); other=collections.defaultdict(dict)
for f in sorted(glob.glob(d+'*.json.gz')):
    n=os.path.basename(f)[:-8]
    if n.startswith('outpost'): continue
    j=json.load(gzip.open(f)); pal=j['palette']; b=j['blocks']
    for i in range(0,len(b),4):
        k=(b[i],b[i+1],b[i+2]); name=pal[b[i+3]].split('[')[0]
        if 'chain_link' in name: fence[k].add(n)
        else: other[k][n]=name
out=collections.Counter()
for k,ns in fence.items():
    for n,name in other.get(k,{}).items():
        if n in ns: continue
        if name.endswith(':air'): continue
        out[(sorted(ns)[0], n, name.split(':')[1])]+=1
for k,v in sorted(out.items()): print(v, k)
