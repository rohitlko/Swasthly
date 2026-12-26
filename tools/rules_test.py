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
def val(v): return {"mapValue":{"fields":{k:val(x) for k,x in v.items()}}} if isinstance(v,dict) else {"arrayValue":{"values":[val(x) for x in v]}} if isinstance(v,list) else {"booleanValue":v} if isinstance(v,bool) else {"stringValue":v} if isinstance(v,str) else {"doubleValue":v} if isinstance(v,float) else {"integerValue":str(v)}
def write(uid,p,t,time=True,path=None,add=None):
    w={"update":{"name":f"projects/demo-swasthly/databases/(default)/documents/{path or 'users/'+uid}","fields":{k:val(v) for k,v in p.items()}}}
    if time: w["updateTransforms"]=[{"fieldPath":"updatedAt","setToServerValue":"REQUEST_TIME"}]
    if add: # like FieldValue.increment with merge
        w["updateMask"]={"fieldPaths":[]}
        w["updateTransforms"].append({"fieldPath":"totalMl","increment":{"integerValue":str(add)}})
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
t('stranger delete',req('DELETE',B+'/users/alice',tok('bob')),False); t('logged-out delete',req('DELETE',B+'/users/alice',None),False)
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
D='users/alice/water/2026-12-25'
water=lambda p,path=D,who=a,**k:write('alice',p,who,path=path,**k)
t('water create',water({'totalMl':250}),True); t('water add',water({},add=500),True); t('water undo',water({},add=-500),True)
t('water first drink of a day',water({},'users/alice/water/2026-12-26',add=250),True)
t('water read',req('GET',B+'/'+D,a),True); t('water stranger read',req('GET',B+'/'+D,tok('bob')),False)
t('water stranger write',water({'totalMl':250},who=tok('bob')),False)
t('water unverified write',water({'totalMl':250},who=tok('alice',False)),False)
t('water logged-out read',req('GET',B+'/'+D,None),False)
t('water below zero',water({},add=-5000),False); t('water above limit',water({},add=9999),False)
t('water text',water({'totalMl':'250'}),False); t('water fraction',water({'totalMl':2.5}),False)
t('water extra field',water({'totalMl':250,'x':1}),False); t('water bad day',water({'totalMl':250},'users/alice/water/today'),False)
t('water no server time',water({'totalMl':250},time=False),False); t('water stranger delete',req('DELETE',B+'/'+D,tok('bob')),False)
t('water list',req('GET',B+'/users/alice/water',a),True); t('water stranger list',req('GET',B+'/users/alice/water',tok('bob')),False)
t('water logged-out list',req('GET',B+'/users/alice/water',None),False)
O='users/alice/settings/water'
t('goal set',water({'goalMl':2500},O),True); t('goal back to suggested',water({},O),True); t('goal read',req('GET',B+'/'+O,a),True)
t('goal stranger read',req('GET',B+'/'+O,tok('bob')),False); t('goal stranger write',water({'goalMl':2500},O,tok('bob')),False)
t('goal too low',water({'goalMl':499},O),False); t('goal too high',water({'goalMl':5001},O),False)
t('other settings',water({'goalMl':2500},'users/alice/settings/other'),False)
H='users/alice/habits/h1'; h=dict(name='Walk',weekdays=[1,3,5],doneDates=[],createdAtMillis=1)
hab=lambda who=a,path=H,time=True,**k:write('alice',{x:y for x,y in {**h,**k}.items() if y is not None},who,path=path,time=time)
t('habit create',hab(),True); t('habit tick',hab(doneDates=['2026-12-25']),True); t('habit rename',hab(name='Run'),True)
t('habit read',req('GET',B+'/'+H,a),True); t('habit list',req('GET',B+'/users/alice/habits',a),True)
t('habit stranger list',req('GET',B+'/users/alice/habits',tok('bob')),False); t('habit stranger write',hab(tok('bob')),False)
t('habit unverified',hab(tok('alice',False)),False); t('habit stranger delete',req('DELETE',B+'/'+H,tok('bob')),False)
t('habit created date changed',hab(createdAtMillis=2),False)
for n,k in {'empty name':dict(name=''),'long name':dict(name='a'*61),'no weekdays':dict(weekdays=[]),'weekday 8':dict(weekdays=[8]),
 'weekday text':dict(weekdays=['Mon']),'missing dates':dict(doneDates=None),'too many dates':dict(doneDates=['2026-12-25']*4001),'extra field':dict(x=1)}.items(): t('habit '+n,hab(**k),False)
t('habit with everything',hab(description='At night',icon='Read',color='Blue',type='Build',target=20,unit='pages',amounts={'2026-12-25':12}),True)
t('quit habit',hab(type='Quit',target=2,unit='cups'),True); t('habit back to plain',hab(),True)
for n,k in {'long description':dict(description='a'*121),'other type':dict(type='Maybe'),'target 0':dict(target=0),'target too high':dict(target=10001),'target text':dict(target='20'),
 'long unit':dict(unit='a'*21),'long icon':dict(icon='a'*31),'colour number':dict(color=5),'amounts list':dict(amounts=[1]),'too many amounts':dict(amounts={'d%d'%i:1 for i in range(4001)})}.items(): t('habit '+n,hab(**k),False)
t('habit no server time',hab(time=False),False); t('habit delete',req('DELETE',B+'/'+H,a),True)
F='users/alice/foodLog/f1'; f=dict(day='2026-12-26',meal='lunch',foodKey='usda:41305050',name='Dal',portion='1 cup',quantity=1.5,grams=360.0,calories=522.0,protein=31.0,carbs=69.0,fat=15.5,createdAtMillis=1)
fd=lambda who=a,time=True,**k:write('alice',{x:y for x,y in {**f,**k}.items() if y is not None},who,path=F,time=time)
t('food create',fd(),True); t('food change',fd(quantity=2),True); t('food in grams',fd(portion=None,quantity=360),True)
MORE={k:1.5 for k in 'fibre potassium calcium iron magnesium zinc vitaminA vitaminC vitaminD vitaminB12 vitaminK folate sugar saturatedFat salt'.split()}
t('food with vitamins',fd(more=MORE),True); t('food with unknown vitamin',fd(more={'x':1.0}),False); t('food with text as vitamins',fd(more='iron'),False)
t('food read',req('GET',B+'/'+F,a),True); t('food list',req('GET',B+'/users/alice/foodLog',a),True)
t('food stranger list',req('GET',B+'/users/alice/foodLog',tok('bob')),False); t('food stranger write',fd(tok('bob')),False)
t('food stranger delete',req('DELETE',B+'/'+F,tok('bob')),False); t('food unverified',fd(tok('alice',False)),False)
t('food created date changed',fd(createdAtMillis=2),False)
for n,k in {'bad day':dict(day='today'),'bad meal':dict(meal='brunch'),'empty name':dict(name=''),'long name':dict(name='a'*201),'no key':dict(foodKey=None),
 'zero grams':dict(grams=0),'negative calories':dict(calories=-1.0),'huge grams':dict(grams=3001),'text calories':dict(calories='500'),'extra field':dict(x=1)}.items(): t('food '+n,fd(**k),False)
t('food no server time',fd(time=False),False); t('food delete',req('DELETE',B+'/'+F,a),True)
t('food dish without weight',fd(grams=None,foodKey='dish:abc',portion='1 serving'),True); t('food no weight or portion',fd(grams=None,portion=None),False)
item={**{k:v for k,v in f.items() if k not in('day','meal','createdAtMillis')},'more':MORE}
def owned(label,coll,doc,good,wrong):
    P='users/alice/'+coll+'/x1'; w=lambda who=a,time=True,**k:write('alice',{x:y for x,y in {**doc,**k}.items() if y is not None},who,path=P,time=time)
    t(label+' create',w(),True); t(label+' read',req('GET',B+'/'+P,a),True); t(label+' list',req('GET',B+'/users/alice/'+coll,a),True)
    for n,k in good.items(): t(label+' '+n,w(**k),True)
    t(label+' stranger read',req('GET',B+'/'+P,tok('bob')),False); t(label+' stranger list',req('GET',B+'/users/alice/'+coll,tok('bob')),False)
    t(label+' stranger write',w(tok('bob')),False); t(label+' stranger delete',req('DELETE',B+'/'+P,tok('bob')),False)
    t(label+' unverified',w(tok('alice',False)),False); t(label+' logged out',w(None),False)
    for n,k in {'created date changed':dict(createdAtMillis=2),'no name':dict(name=None),'empty name':dict(name=''),'long name':dict(name='a'*61),'extra field':dict(x=1),**wrong}.items(): t(label+' '+n,w(**k),False)
    t(label+' no server time',w(time=False),False); t(label+' delete',req('DELETE',B+'/'+P,a),True)
owned('dish','dishes',dict(name='My dal',ingredients=[item,item],servings=4.0,cookedGrams=1200.0,calories=900.0,protein=50.0,carbs=120.0,fat=20.0,createdAtMillis=1),
 {'no weight':dict(cookedGrams=None),'typed numbers':dict(ingredients=[],servings=1),'picture':dict(picture='🍛'),'vitamins':dict(more=MORE)},
 {'zero servings':dict(servings=0),'too many servings':dict(servings=101),'zero weight':dict(cookedGrams=0),'51 ingredients':dict(ingredients=[item]*51),
  'text ingredients':dict(ingredients='rice'),'negative fat':dict(fat=-1.0),'no calories':dict(calories=None),'empty picture':dict(picture=''),'long picture':dict(picture='🍛'*11),'number as picture':dict(picture=1)})
owned('meal','savedMeals',dict(name='Usual lunch',items=[item,item],createdAtMillis=1),{'rename':dict(name='Lunch'),'30 foods':dict(items=[item]*30)},
 {'no foods':dict(items=[]),'31 foods':dict(items=[item]*31),'text foods':dict(items='rice')})
P='users/alice/products/8901058851298'; prod=dict(name='Noodles',calories=437.0,protein=10.4,carbs=44.5,fat=15.7,servingGrams=70.0,packGrams=280.0)
pw=lambda who=a,path=P,time=True,**k:write('alice',{x:y for x,y in {**prod,**k}.items() if y is not None},who,path=path,time=time)
t('product create',pw(),True); t('product with vitamins',pw(more=MORE),True); t('product with unknown vitamin',pw(more={'x':1.0}),False); t('product change',pw(calories=430),True); t('product no weights',pw(servingGrams=None,packGrams=None),True); t('product short barcode',pw(path='users/alice/products/96385074'),True)
t('product read',req('GET',B+'/'+P,a),True); t('product stranger read',req('GET',B+'/'+P,tok('bob')),False); t('product stranger list',req('GET',B+'/users/alice/products',tok('bob')),False)
t('product stranger write',pw(tok('bob')),False); t('product stranger delete',req('DELETE',B+'/'+P,tok('bob')),False); t('product unverified',pw(tok('alice',False)),False); t('product logged out',pw(None),False)
t('product bad barcode',pw(path='users/alice/products/abc'),False)
for n,k in {'no name':dict(name=None),'empty name':dict(name=''),'long name':dict(name='a'*101),'no fat':dict(fat=None),'kJ as calories':dict(calories=1545),'negative carbs':dict(carbs=-1),
 '200 g protein':dict(protein=200),'zero serving':dict(servingGrams=0),'huge pack':dict(packGrams=3001),'extra field':dict(x=1)}.items(): t('product '+n,pw(**k),False)
t('product no server time',pw(time=False),False); t('product delete',req('DELETE',B+'/'+P,a),True)
ex=dict(exercise='repdb:squat',name='Squat',bodyPart='legs',sets=3,repsFrom=8,repsTo=12,weightKg=40.0)
owned('workout','workouts',dict(name='Legs',exercises=[ex,ex],createdAtMillis=1),{'rename':dict(name='Leg day')},
 {'no exercises':dict(exercises=[]),'31 exercises':dict(exercises=[ex]*31),'text exercises':dict(exercises='squat')})
owned('own exercise','exercises',dict(name='Sled push',bodyPart='legs',isTimed=False,createdAtMillis=1),{'timed':dict(isTimed=True)},
 {'bad body part':dict(bodyPart='hair'),'timed text':dict(isTimed='yes')})
def doc(label,P,good_doc,good,wrong,canDelete):
    w=lambda who=a,path=P,time=True,**k:write('alice',{x:y for x,y in {**good_doc,**k}.items() if y is not None},who,path=path,time=time)
    t(label+' create',w(),True); t(label+' read',req('GET',B+'/'+P,a),True); t(label+' stranger read',req('GET',B+'/'+P,tok('bob')),False)
    t(label+' stranger write',w(tok('bob')),False); t(label+' unverified',w(tok('alice',False)),False); t(label+' logged out',w(None),False)
    for n,k in good.items(): t(label+' '+n,w(**k),True)
    for n,k in {'extra field':dict(x=1),**wrong}.items(): t(label+' '+n,w(**k),False)
    t(label+' no server time',w(time=False),False); t(label+' stranger delete',req('DELETE',B+'/'+P,tok('bob')),False)
    t(label+' delete',req('DELETE',B+'/'+P,a),canDelete)
doc('gym day','users/alice/gymDays/2026-12-26',dict(day='2026-12-26',workoutId='w1',name='Legs',exercises=[{**ex,'isDone':True}]),
 {'rest':dict(workoutId=None,name='',exercises=[]),'logged':dict(exercises=[{**ex,'isDone':True,'logged':[dict(reps=10,weightKg=40.0,atMillis=1)]}],minutes=45,calories=210)},{'minutes 0':dict(minutes=0),'minutes 601':dict(minutes=601),'minutes text':dict(minutes='45'),'calories -1':dict(calories=-1),'calories 20001':dict(calories=20001),'other date':dict(day='2026-12-27'),'31 exercises':dict(exercises=[ex]*31),'long name':dict(name='a'*61),'no exercises field':dict(exercises=None)},True)
t('gym day bad id',write('alice',dict(day='today',name='',exercises=[]),a,path='users/alice/gymDays/today'),False)
t('gym days list',req('GET',B+'/users/alice/gymDays',a),True); t('gym days stranger list',req('GET',B+'/users/alice/gymDays',tok('bob')),False)
doc('gym plan','users/alice/settings/gym',dict(plans=[{'from':'2026-12-26','days':{'1':'w1'}}]),{'empty':dict(plans=[])},{'101 plans':dict(plans=[{'from':'2026-12-26'}]*101),'text plans':dict(plans='x')},True)
doc('calorie settings','users/alice/settings/calories',dict(addsBurnt=True),{'off':dict(addsBurnt=False)},{'text':dict(addsBurnt='yes'),'missing':dict(addsBurnt=None)},True)
doc('weigh-in','users/alice/weights/2026-12-26',dict(day='2026-12-26',weightKg=72.4),{'heavier':dict(weightKg=90)},{'too light':dict(weightKg=29.9),'too heavy':dict(weightKg=300.1),'text':dict(weightKg='72'),'other date':dict(day='2026-12-27')},True)
t('weigh-in list',req('GET',B+'/users/alice/weights',a),True); t('weigh-in stranger list',req('GET',B+'/users/alice/weights',tok('bob')),False)
doc('consent','users/alice/settings/consent',dict(version=1),{'newer':dict(version=2)},{'zero':dict(version=0),'text':dict(version='1'),'missing':dict(version=None)},True)
# Deleting the account: the owner can remove every place, and then the profile itself.
W(G); water({'totalMl':250}); water({'goalMl':2500},O)
for P in (D,O,'users/alice/settings/gym','users/alice/settings/calories','users/alice/settings/consent','users/alice'):
    t('account delete '+P,req('DELETE',B+'/'+P,a),True); t('gone or refused after '+P,req('GET',B+'/'+P,tok('bob')),False)
print('problems:',bad); sys.exit(bad>0)
