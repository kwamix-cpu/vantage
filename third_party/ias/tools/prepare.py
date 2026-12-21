"""Turns In-Game Account Switcher's sources into plain Java and resources for one Minecraft version.

Its own build uses Stonecutter for this: the sources hold every version's code, with "//? if >=26.3 {" comments
choosing between them. This does the same choosing and changes nothing else.

Usage: prepare.py <unpacked sources> <output folder> <Minecraft version>
"""
import json
import pathlib
import re
import shutil
import sys

SRC=pathlib.Path(sys.argv[1]);OUT=pathlib.Path(sys.argv[2]);MC=sys.argv[3]
v=lambda s:tuple(map(int,s.split('.')))+(0,)*(3-len(s.split('.')))
def cond(c):
    c=c.strip().replace(' ','')
    def rep(m):
        t=m.group(0)
        if t[0].isalpha(): return str(t=='fabric')
        op,ver=re.match(r'([<>=]*)(.*)',t).groups();a,b=v(MC),v(ver)
        return str({'>=':a>=b,'<=':a<=b,'<':a<b,'>':a>b,'=':a==b,'':a==b}[op])
    e=re.sub(r'[a-z_]+|[<>=]*\d[\d.]*',rep,c)
    assert re.fullmatch(r'(True|False|&&|\|\||!|\(|\))*',e),(c,e)
    return eval(e.replace('&&',' and ').replace('||',' or ').replace('!',' not '))
MARK=re.compile(r'^(\s*)(\*/|\^/)?\s*//\?\s*(.*?)\s*$')
def parse(lines,i,top):
    """returns nodes until a block terminator"""
    out=[]
    while i<len(lines):
        m=MARK.match(lines[i])
        if not m: out.append(lines[i]);i+=1;continue
        body=m.group(3)
        if re.match(r'(\}|el)',body):
            assert not top,(i+1,lines[i]);return out,i
        assert body.startswith('if '),(i+1,lines[i])
        br=[]
        while True:
            t=re.sub(r'^\}\s*','',body)
            if t=='': i+=1;break
            brace=t.endswith('{');t=t.rstrip('{').strip()
            c='1' if t=='else' else re.sub(r'^(else\s*if|elif|if)\s+','',t)
            i+=1
            if not brace:
                br.append((c,[lines[i]],bool(re.match(r'\s*/[*^].*[*^]/\s*$',lines[i]))));i+=1;break
            sub,i=parse(lines,i,False)
            m=MARK.match(lines[i]);br.append((c,sub,bool(m.group(2))));body=m.group(3)
        out.append(br)
    assert top;return out,i
def emit(nodes,o):
    for n in nodes:
        if isinstance(n,str): o.append(n);continue
        for c,sub,com in n:
            if c=='1' or cond(c):
                txt=[k for k,l in enumerate(sub) if not isinstance(l,str) or l.strip()]
                if not com and txt and isinstance(sub[txt[0]],str) and isinstance(sub[txt[-1]],str) \
                        and re.match(r'\s*/\*[^* ]',sub[txt[0]]) and re.search(r'\*/\s*$',sub[txt[-1]]):
                    com=True;sub=sub[:];sub[txt[-1]]=re.sub(r'\*/\s*$','',sub[txt[-1]])
                s=[];emit(sub,s)
                if com:
                    k=next(j for j,l in enumerate(s) if l.strip())
                    s[k],q=re.subn(r'^(\s*)/[*^]',r'\1',s[k],count=1);assert q,s[k]
                    if len(sub)==1 and isinstance(sub[0],str) and re.search(r'[*^]/\s*$',s[k]) : s[k]=re.sub(r'[*^]/\s*$','',s[k])
                    s=[l.replace('/^','/*').replace('^/','*/') for l in s]
                o+=s;break
def inline(l):
    def r(m):
        t=m.group(2) if cond(m.group(1)) else m.group(3)
        t=t.strip();return t[2:-2] if t.startswith('/*') else t
    return re.sub(r'/\*\? if (.*?) \{\*/(.*?)/\*\?\} else \{\*/(.*?)/\*\?\}\*/',r,l)
def run(t):
    ns,_=parse(t.split('\n'),0,True);o=[];emit(ns,o)
    o=[inline(l) for l in o]
    for i,l in enumerate(o):
        m=re.match(r"\s*//\$ ?set_screen (?:'([^']*)'|(\S+)) (?:'([^']*)'|(\S+))\s*$",l)
        if m:
            a,b=m.group(1) or m.group(2),m.group(3) or m.group(4)
            ind=re.match(r'\s*',l).group(0)
            o[i+1]=ind+(f'{a}.gui.setScreen({b});' if v(MC)>=v('26.2') else f'{a}.setScreen({b});')
    t='\n'.join(o)
    assert '//?' not in t and '/*?' not in t
    return t
shutil.rmtree(OUT,ignore_errors=True)
for d in ('src/main/java','src/_legacy/_shared'):
    for f in (SRC/d).rglob('*.java'):
        g=OUT/'java'/f.relative_to(SRC/d);g.parent.mkdir(parents=True,exist_ok=True)
        try:t=run(f.read_text('utf-8'))
        except AssertionError as e: print(f,e);raise
        # a file for another loader is empty or fully commented
        g.write_text(t,'utf-8')
props=dict(re.findall(r'^(\w+)=(.*)$',(SRC/'gradle.properties').read_text(),re.M))
ex={'version':f"{props['version']}+{MC}-fabric",'contributors':'", "'.join(props['contributors'].split(',')),'fabricResourceLoaderRevision':'v1','minecraft':MC,'fabricApiName':'fabric-api','mixinJava':'21' if v(MC)<v('26.1') else '25'}
R=SRC/'src/main/resources'
for f in R.rglob('*'):
    if f.is_dir() or f.name in('mods.toml','neoforge.mods.toml','pack.mcmeta'):continue
    g=OUT/'resources'/f.relative_to(R);g.parent.mkdir(parents=True,exist_ok=True)
    if f.name in('fabric.mod.json','ias.mixins.json'):
        t=run(f.read_text('utf-8'))
        for k,x in ex.items(): t=t.replace('${'+k+'}',x)
        assert '${' not in t; g.write_text(json.dumps(json.loads(re.sub(r',(\s*[\]}])',r'\1',t)),indent=2,ensure_ascii=False)+'\n','utf-8')
    else: shutil.copy(f,g)
for n in('LICENSE','NOTICE','GPL'): shutil.copy(SRC/n,OUT/'resources'/n)
