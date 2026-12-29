import glob,json,collections,sys
freq=[l.rstrip('\n').split('\t') for l in open('unique_forms.txt',encoding='utf-8') if l.strip()]
order={f:i for i,(f,_) in enumerate(freq)}
rows={};bad=[]
for fn in sorted(glob.glob('out/forms_*.tsv')):
    for l in open(fn,encoding='utf-8').read().split('\n'):
        if not l: continue
        p=l.split('\t')
        if len(p)!=7 or any(not x.strip() for x in p[:6]): bad.append((fn,l[:80])); continue
        if p[0] in rows: bad.append((fn,'dup '+p[0])); continue
        rows[p[0]]=p
missing=[f for f,_ in freq if f not in rows]
extra=[f for f in rows if f not in order]
print('rows',len(rows),'bad',len(bad),'missing',len(missing),'extra',len(extra))
for b in bad[:10]: print(b)
if bad or missing or extra: print(missing[:20],extra[:20]); sys.exit(1)
fs=sorted(rows,key=lambda f:order[f])
with open('lematy.tsv','w',encoding='utf-8') as o:
    for f in fs: o.write('\t'.join(rows[f][:4])+'\n')
gl=collections.defaultdict(collections.Counter)
for f in fs: gl[rows[f][1]][rows[f][4].strip()]+=1
lemgloss={l:c.most_common(1)[0][0] for l,c in gl.items()}
with open('slownik_lematow.tsv','w',encoding='utf-8') as o:
    for l in sorted(lemgloss): o.write(f'{l}\t{lemgloss[l]}\n')
with open('formy_tlumaczenia.tsv','w',encoding='utf-8') as o:
    for f in fs: o.write(f'{f}\t{rows[f][5]}\n')
g=collections.defaultdict(list)
for f in sorted(rows): 
    d={'forma':f,'tlumaczenie':rows[f][5]}
    if rows[f][6].strip()=='niska': d['pewnosc']='niska'
    g[rows[f][1]].append(d)
js=[{'forma_podstawowa':l,'tlumaczenie':lemgloss[l],'formy':g[l]} for l in sorted(g)]
json.dump(js,open('slownik_lacina.json','w',encoding='utf-8'),ensure_ascii=False,indent=1)
# validation
d=json.load(open('slownik_lacina.json',encoding='utf-8'))
allf=[x['forma'] for e in d for x in e['formy']]
print('lematy',len(d),'formy',len(allf),'unik',len(set(allf)))
assert len(set(allf))==len(allf)==4388==len(freq)
assert all(x['forma'] and x['tlumaczenie'] for e in d for x in e['formy'])
assert all(e['tlumaczenie'] and e['forma_podstawowa'] for e in d)
lem={l.split('\t')[0] for l in open('slownik_lematow.tsv',encoding='utf-8')}
assert {e['forma_podstawowa'] for e in d}==lem
print('niska',sum(1 for e in d for x in e['formy'] if 'pewnosc' in x))
