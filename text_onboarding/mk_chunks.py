import json
counts=[80,52,38,44,39,49,50,56,62,42,54,59,35,35,32,31,37,43,48,47,38,71,56,53]
rows=open('luke_lacina_wujek_pl.csv',encoding='utf-8').read().split('\n')[1:]
rows=[r for r in rows if r]
assert len(rows)==1151
idx=[(c+1,v+1) for c,n in enumerate(counts) for v in range(n)]
out=[]
for i,r in enumerate(rows):
    p=r.split('|',2); out.append(f"{i+1}|{idx[i][0]}|{idx[i][1]}|{p[0]}|{p[2]}")
json.dump(idx,open('idx.json','w'))
n=10; sz=-(-1151//n)
for k in range(n):
    open(f'chunks/verses_{k+1:02d}.txt','w',encoding='utf-8').write('\n'.join(out[k*sz:(k+1)*sz])+'\n')
forms=[l.split('\t')[0] for l in open('unique_forms.txt',encoding='utf-8') if l.strip()]
forms.sort()
n=22; sz=-(-len(forms)//n)
for k in range(n):
    open(f'chunks/forms_{k+1:02d}.txt','w',encoding='utf-8').write('\n'.join(forms[k*sz:(k+1)*sz])+'\n')
print(len(forms),sz)
