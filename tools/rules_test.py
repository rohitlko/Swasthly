"""Checks firestore.rules against a local Firestore server. Never touches the real database.

Start the server first (get the jar from Google, see CLAUDE.md), then run: python3 tools/rules_test.py
"""
import json,base64,urllib.request,urllib.error,datetime,sys
B='http://127.0.0.1:8099/v1/projects/demo-swasthly/databases/(default)/documents'
def tok(uid,ver=True):
    e=lambda o:base64.urlsafe_b64encode(json.dumps(o).encode()).decode().rstrip('=')
    return e({"alg":"none","typ":"JWT"})+'.'+e({"sub":uid,"user_id":uid,"email_verified":ver,"aud":"demo-swasthly","iss":"https://securetoken.google.com/demo-swasthly","iat":1,"exp":9999999999})+'.'
def req(m,u,t,b=None):
    h={'Content-Type':'application/json'}
    if t: h['Authorization']='Bearer '+t
    try: urllib.request.urlopen(urllib.request.Request(u,method=m,headers=h,data=json.dumps(b).encode() if b else None),timeout=15); return 200
    except urllib.error.HTTPError as e: return e.code
def val(v): return {"stringValue":v} if isinstance(v,str) else {"doubleValue":v} if isinstance(v,float) else {"integerValue":str(v)}
def write(uid,p,t,time=True,path=None):
    w={"update":{"name":f"projects/demo-swasthly/databases/(default)/documents/{path or 'users/'+uid}","fields":{k:val(v) for k,v in p.items()}}}
    if time: w["updateTransforms"]=[{"fieldPath":"updatedAt","setToServerValue":"REQUEST_TIME"}]
    return req('POST',B+':commit',t,{"writes":[w]})
G=dict(firstName="Asha",birthDate="1990-05-31",sex="female",heightCm=165.0,weightKg=70.0,activityLevel="light",goal="lose",targetWeightKg=62.0,weeklyPaceKg=0.5,units="metric")
def but(**k):
    d={**G,**k}; return {a:b for a,b in d.items() if b is not None}
a=tok('alice'); td=datetime.date.today()
ago=lambda y,days=0:(td.replace(year=td.year-y)+datetime.timedelta(days=days)).isoformat()
bad=0
def t(name,got,ok):
    global bad; good=(got==200)==ok and got in(200,403); bad+=not good
    print('ok  ' if good else 'FAIL',name,got)
W=lambda p:write('alice',p,a)
t('owner create',W(G),True); t('owner update',W(but(weightKg=69)),True)
t('owner read',req('GET',B+'/users/alice',a),True)
t('stranger read',req('GET',B+'/users/alice',tok('bob')),False)
t('stranger write',write('alice',G,tok('bob')),False)
t('logged-out read',req('GET',B+'/users/alice',None),False)
t('unverified read',req('GET',B+'/users/alice',tok('alice',False)),False)
t('unverified write',write('alice',G,tok('alice',False)),False)
t('list all users',req('GET',B+'/users',a),False)
t('delete (not until step 16)',req('DELETE',B+'/users/alice',a),False)
t('other collection',write('alice',G,a,path='other/alice'),False)
M=but(goal='maintain',targetWeightKg=None,weeklyPaceKg=None,firstName=None)
t('maintain without target',W(M),True); t('gain',W(but(goal='gain',targetWeightKg=75.0,weeklyPaceKg=0.25)),True)
t('born 29 Feb',W(but(birthDate='1992-02-29')),True); t('born 08-09 (leading zeros)',W(but(birthDate='1988-08-09')),True)
t('18 today',W(but(birthDate=ago(18))),True); t('17 for another week',W(but(birthDate=ago(18,7))),False)
for n,p in {'extra field':but(admin='yes'),'missing height':but(heightCm=None),'height 17':but(heightCm=17),'height text':but(heightCm='165'),'weight 700':but(weightKg=700),
 'bad sex':but(sex='x'),'bad activity':but(activityLevel='x'),'bad goal':but(goal='x'),'bad units':but(units='x'),'bad pace':but(weeklyPaceKg=2.0),'no pace':but(weeklyPaceKg=None),
 'lose but target higher':but(targetWeightKg=80.0),'gain but target lower':but(goal='gain'),'maintain with target':but(goal='maintain'),'long name':but(firstName='a'*51),'empty name':but(firstName=''),
 'bad date':but(birthDate='soon'),'impossible date':but(birthDate='1990-13-45')}.items(): t(n,W(p),False)
t('no server time',write('alice',G,a,time=False),False)
print('problems:',bad); sys.exit(bad>0)
