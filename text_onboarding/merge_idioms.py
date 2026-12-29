import json,glob
idx=json.load(open('idx.json'))
rows=[r for r in open('luke_lacina_wujek_pl.csv',encoding='utf-8').read().split('\n')[1:] if r]
lat=[r.split('|',2)[0] for r in rows]
by={}
for fn in sorted(glob.glob('out/idioms_*.json')):
    for o in json.load(open(fn,encoding='utf-8')):
        assert o['nr'] not in by,o['nr']; by[o['nr']]=o
out=[];bad=0
for i in range(1151):
    nr=i+1;o=by.get(nr)
    assert o,nr
    assert (o['rozdzial'],o['werset'])==tuple(idx[i]),nr
    idi=[]
    for x in o['idiomy']:
        if x['lacina'] in lat[i]: idi.append({'lacina':x['lacina'],'tlumaczenie':x['tlumaczenie'],'uwaga':x.get('uwaga','')})
        else: bad+=1; print('BAD',nr,x['lacina'])
    out.append({'nr':nr,'rozdzial':idx[i][0],'werset':idx[i][1],'idiomy':idi})
json.dump(out,open('idioms.json','w',encoding='utf-8'),ensure_ascii=False,indent=1)
print(len(out),sum(1 for o in out if o['idiomy']),sum(len(o['idiomy']) for o in out),'bad',bad)
