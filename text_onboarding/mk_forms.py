import re,collections
c=collections.Counter()
for i,l in enumerate(open('luke_lacina_wujek_pl.csv',encoding='utf-8').read().split('\n')[1:]):
    if not l: continue
    lat=l.split('|',2)[0]
    for w in re.findall(r"[A-Za-zÆÅæœ]+",lat): c[w.lower()]+=1
print(len(c),sum(c.values()),sum(1 for v in c.values() if v>=2))
open('unique_forms.txt','w',encoding='utf-8').write(''.join(f"{w}\t{n}\n" for w,n in sorted(c.items(),key=lambda x:(-x[1],x[0]))))
