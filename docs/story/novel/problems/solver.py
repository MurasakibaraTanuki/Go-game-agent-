"""Exhaustive check of the small 9x9 problems from problems.json.

B and W are stones, * empty points that are searched, o and x white and black stones whose fate is decided."""
import sys
from functools import lru_cache
sys.setrecursionlimit(100000)
N=9
NB=[[ (y+dy)*N+x+dx for dx,dy in((1,0),(-1,0),(0,1),(0,-1)) if 0<=x+dx<N and 0<=y+dy<N] for y in range(N) for x in range(N)]
def chain(b,p):
    c=b[p];s={p};st=[p];l=set()
    while st:
        q=st.pop()
        for n in NB[q]:
            if b[n]=='.':l.add(n)
            elif b[n]==c and n not in s:s.add(n);st.append(n)
    return s,l
def play(b,p,c):
    if b[p]!='.':return None
    o='W' if c=='B' else 'B';L=list(b);L[p]=c;cap=0
    for n in NB[p]:
        if L[n]==o:
            s,l=chain(L,n)
            if not l:
                cap+=len(s)
                for q in s:L[q]='.'
    if not chain(L,p)[1]:return None
    return ''.join(L)
def parse(rows):
    b='';R=set();T=[]
    for y,r in enumerate(rows):
        r=r.replace(' ','')
        assert len(r)==9,(y,r)
        for x,ch in enumerate(r):
            p=y*N+x
            if ch in '*':R.add(p);b+='.'
            elif ch=='x':T.append(p);b+='B';
            elif ch=='o':T.append(p);b+='W'
            else:b+=ch
    return b,frozenset(R),tuple(T)
def solve(rows,goal,depth=12,anyT=False,free=None):
    b,R,T=parse(rows)
    att='B' if goal=='kill' else 'W'; tc='W' if goal=='kill' else 'B'
    R=set(R)|set(T)
    memo={}
    def dead(b):
        g=[b[t]!=tc for t in T];return any(g) if anyT else all(g)
    def kill(b,turn,prev,d,passed):
        """can the attacker capture the target?"""
        if dead(b):return True
        if d==0:return False
        k=(b,turn,prev,passed,d)
        if k in memo:return memo[k]
        me=turn==att;r=not me
        nt='W' if turn=='B' else 'B'
        for p in R:
            if b[p]!='.':continue
            n=play(b,p,turn)
            if n is None or (n==prev and turn!=free):continue
            v=kill(n,nt,b,d-1,False)
            if me and v:r=True;break
            if not me and not v:r=False;break
        else:
            if passed: r=False
            else:
                v=kill(b,nt,None,d-1,True)
                r=v
        memo[k]=r;return r
    def reply(n,bprev,d):
        # white's best answer to a wrong move
        for p in sorted(R):
            if n[p]!='.':continue
            m=play(n,p,'W')
            if m is None or m==bprev:continue
            v=kill(m,'B',n,d-1,False)
            if (goal=='kill' and not v) or (goal=='live' and v):return p
        return None
    good=[];bad={}
    for p in sorted(R):
        if b[p]!='.':continue
        n=play(b,p,'B')
        if n is None:continue
        v=kill(n,'W',b,depth,False)
        ok=v if goal=='kill' else not v
        if ok:good.append(p)
        else:bad[p]=reply(n,b,depth)
    return b,good,bad
L='abcdefghi'
nm=lambda p:None if p is None else L[p%9]+L[p//9]
def check(problem):
    """The single right first move and the best white answer to every wrong one.

    The result has to stay the same when either side is allowed to retake a ko at once,
    so no answer depends on ko threats. Moves outside the marked region are not searched."""
    answers=set()
    for free in (None,'W','B'):
        for depth in (12,15):
            b,good,_=solve(problem['rows'],problem['goal'],depth,problem['any'],free)
            answers.add(tuple(good))
    assert len(answers)==1 and len(next(iter(answers)))==1,(problem['id'],[[nm(p) for p in a] for a in answers])
    _,good,bad=solve(problem['rows'],problem['goal'],14,problem['any'])
    assert all(q is not None for q in bad.values()),(problem['id'],'a wrong move has no refutation')
    return b,good[0],bad
if __name__=='__main__':
    import json
    from pathlib import Path
    for p in json.loads((Path(__file__).parent/'problems.json').read_text(encoding='utf-8')):
        _,good,bad=check(p);print(p['id'],p['place'],p['goal'],'ответ',nm(good),'| опровержения',', '.join(nm(a)+'→'+nm(q) for a,q in bad.items()))
    print('PASS')
