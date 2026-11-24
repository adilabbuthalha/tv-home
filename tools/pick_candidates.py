import json, glob, os, re, sys
meta = sys.argv[1]
out = []
seen = set()
for f in sorted(glob.glob(os.path.join(meta, '*.json'))):
    theme = os.path.basename(f)[:-5].replace('s_', '')
    try: d = json.load(open(f))
    except Exception: continue
    pages = list(d.get('query', {}).get('pages', {}).values())
    pages.sort(key=lambda p: p.get('index', 0))
    n = 0
    for p in pages:
        ii = (p.get('imageinfo') or [{}])[0]
        w, h = ii.get('width', 0), ii.get('height', 0)
        if not h or ii.get('mime') != 'image/jpeg': continue
        ar = w / h
        if ar < 1.4 or ar > 2.4 or w < 2400: continue
        em = ii.get('extmetadata', {})
        lic = em.get('LicenseShortName', {}).get('value', '')
        if not re.search(r'(CC0|Public domain|CC BY)', lic, re.I): continue
        if p['title'] in seen: continue
        seen.add(p['title'])
        artist = re.sub('<[^>]+>', '', em.get('Artist', {}).get('value', '')).strip()
        out.append(dict(theme=theme, title=p['title'], w=w, h=h, lic=lic, artist=artist,
                        thumb=ii.get('thumburl'), url=ii.get('url'), page=ii.get('descriptionurl')))
        n += 1
        if n >= 12: break
json.dump(out, open(os.path.join(meta, '..', 'candidates.json'), 'w'), indent=1)
from collections import Counter
print(len(out), Counter(c['theme'] for c in out))
