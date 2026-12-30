"""Local acceptance test against the running Compose application. No simulated providers."""
import json
import math
import sys
import time
from datetime import datetime, timedelta, timezone
from urllib import request, parse, error
from uuid import UUID, uuid4

G = 'http://gateway:8080'
K = 'http://keycloak:8080/realms/aquawise/protocol/openid-connect/token'
W = '/ms4/api/v1/water-estimates/week'
H = '/ms4/api/v1/water-estimates/season'
tokens = {}

def require(ok, message):
    if not ok:
        raise ValueError(message)

def passed(message):
    print('[PASS]', message, flush=True)

def call(url, method='GET', data=None, headers=None, expected=200):
    req = request.Request(url, data=data, method=method, headers=headers or {})
    try:
        response = request.urlopen(req, timeout=75)
    except error.HTTPError as exc:
        response = exc
    with response:
        status = response.status
        content = response.read()
    try:
        result = json.loads(content) if content else None
    except (ValueError, UnicodeError):
        result = None
    code = result.get('code', '') if isinstance(result, dict) else ''
    require(status == expected, f'{method} {parse.urlsplit(url).path} expected {expected}, got {status} {code}')
    return result

def token(user):
    if user not in tokens or time.monotonic() >= tokens[user][1]:
        with open('/realm.json', encoding='utf-8-sig') as f:
            realm = json.load(f)
        account = next(u for u in realm['users'] if u['username'] == user)
        form = parse.urlencode(dict(username=user, password=account['credentials'][0]['value'],
                                    client_id='aquawise-postman', grant_type='password')).encode()
        auth = call(K, 'POST', form, {'Content-Type': 'application/x-www-form-urlencoded'})
        tokens[user] = (auth['access_token'], time.monotonic() + max(1, auth.get('expires_in', 60)-20))
    return tokens[user][0]

def api(path, method='GET', body=None, expected=200, user='farmer'):
    headers = {'Authorization': 'Bearer '+token(user)} if user else {}
    if body is not None:
        headers['Content-Type'] = 'application/json'
    return call(G+path, method, json.dumps(body).encode() if body is not None else None, headers, expected)

def wait_for(check, name, limit=110):
    stop = time.monotonic()+limit
    while True:
        try:
            if check():
                passed(name)
                return
            reason = 'values have not converged'
        except (ValueError, OSError) as e:
            reason = str(e)
        if time.monotonic() >= stop:
            raise ValueError(name+' / '+reason)
        time.sleep(3)

def ready():
    apps = call('http://eureka:8761/eureka/apps', headers={'Accept':'application/json'})['applications']['application']
    live = {a['name'].lower() for a in apps if any(i['status']=='UP' for i in a['instance'])}
    wanted = {'ms1-farm-plot','ms2-agro-environment','ms3-crop-suitability','ms4-water-demand',
              'ms5-water-budget','ms6-irrigation-journal','leaf-screening'}
    require(not wanted-live, 'Eureka missing '+str(sorted(wanted-live)))
    health = api('/leaf/health')
    require(health.get('screeningEnabled') is True, 'Leaf screening unavailable')
    return bool(api('/ms3/api/v1/crops'))

def close(v,w):
    return v is not None and w is not None and math.isclose(v,w,abs_tol=0.0001)

def consumers(plan_id, analytics, plan=None):
    expected = {d['date']:d for d in plan['days']} if plan else {}
    budget = [d for d in api('/ms5/api/water-plans') if d['planId']==plan_id]
    journal = [d for d in api(analytics)['days']
               if d.get('plannedGrossM3') is not None or d.get('plannedCropUseM3') is not None]
    if len(budget)!=len(expected) or len(journal)!=len(expected):
        raise ValueError(f"Expected {len(expected)} planned days, MS5={len(budget)}, MS6={len(journal)}")
    if {r['planDate'] for r in budget}!=set(expected) or {r['date'] for r in journal}!=set(expected):
        return False
    return all(r['revision']==plan['revision'] and close(r['grossM3'],expected[r['planDate']]['grossM3'])
               and close(r['cropUseM3'],expected[r['planDate']]['cropUseM3']) for r in budget) and all(
               close(r['plannedGrossM3'],expected[r['date']]['grossM3']) and
               close(r['plannedCropUseM3'],expected[r['date']]['cropUseM3']) for r in journal)

def validate(p,revision,length,day):
    require(p['revision']==revision and len(p['days'])==length,'Unexpected plan length or revision')
    require(p['demoData'] is False and p['inputs']['weatherStale'] is False
            and p['inputs']['weatherKind']=='FORECAST' and 'open-meteo' in p['inputs']['weatherProvider'].lower(),
            'Demo, stale or unexpected weather source')
    for n,d in enumerate(p['days']):
        require(d['date']==str(day+timedelta(days=n)) and close(d['kc'],1.15)
                and close(d['etcMm'],d['et0Mm']*d['kc']) and close(d['cropUseM3'],d['etcMm']*5)
                and close(d['grossM3'],d['cropUseM3']/0.90), 'Invalid date, Kc, ETc or gross demand')
    require(close(p['totals']['grossM3'],sum(d['grossM3'] for d in p['days'])), 'Weekly total')
    passed(f"MS4 revision {revision}, {length} days, {p['totals']['grossM3']:.2f} m3, live forecast")

def history(planting,plot,budget):
    """Saved seasonal estimates of MS4, only on the test plot of this run."""
    body=dict(plantingId=planting,fromMonth=budget['months'][0]['month'],months=3,label='QA season')
    listed=H+'?plotId='+plot
    require(api(listed)==[],'The MS5 budget must not save an estimate')
    saved=api(H,'POST',body,201)
    url=H+'/'+str(UUID(saved['id']))
    require(saved['demoData'] is False and saved['plotId']==plot and saved['inputs']['climateProvider']=='Open-Meteo archive'
            and [s['scenario'] for s in saved['scenarios']]==['LOW','TYPICAL','HIGH'],'Saved season inputs or scenarios')
    for s,key in zip(saved['scenarios'],('lowM3','typicalM3','highM3')):
        require([m['month'] for m in s['months']]==[m['month'] for m in budget['months']]
                and all(close(m['grossM3'],b[key]) for m,b in zip(s['months'],budget['months'])),'MS4 history differs from MS5 budget')
    require(api(H,'POST',body)['id']==saved['id'] and len(api(listed))==1,'Duplicate season')
    require(api(url)==saved,'Saved season changed')
    other=api(H,'POST',dict(body,months=1),201)
    result=api(H+'/compare?first='+saved['id']+'&second='+other['id'])
    require([c['field'] for c in result['changedInputs']]==['months'] and close(result['scenarios'][1]['grossM3']['change'],0),
            'Season comparison')
    for path,method in ((url,'GET'),(url,'DELETE'),(H+'/compare?first='+saved['id']+'&second='+other['id'],'GET')):
        api(path,method,user='farmer2',expected=403)
        api(path,method,user='viewer',expected=403)
        api(path,method,user=None,expected=401)
    api(url,'DELETE',expected=204)
    api(url,expected=404)
    require(api(H,'POST',body,201)['id']==saved['id'],'A deleted season was not restored')
    passed('MS4 seasonal history: save, duplicate, read, compare, ownership, delete and restore')

def run():
    wait_for(ready,'Eureka, Keycloak, Gateway, crop catalogue and leaf health')
    api('/leaf/health',user=None,expected=401)
    api('/leaf/health',user='viewer',expected=403)
    call('http://frontend/')
    require(call('http://frontend/api/ms3/api/v1/crops',headers={'Authorization':'Bearer '+token('farmer')}),
            'Angular reverse proxy returned no crops')
    docs = api('/ms4/v3/api-docs',user=None)
    paths = docs['paths']
    path = W[4:]
    require({'post','get'} <= set(paths[path]) and {'get','put','delete'} <= set(paths[path+'/{planId}'])
            and 'get' in paths[path+'/{planId}/revisions'] and docs['components'].get('securitySchemes'),
            'MS4 OpenAPI paths or security declarations missing')
    api('/ms4/swagger-ui/index.html',user=None)
    passed('Nginx API proxy, MS4 OpenAPI + Swagger, secured leaf route')
    day = datetime.now(timezone(timedelta(hours=1))).date()
    tag = uuid4().hex[:8]
    print('Dedicated test dataset:',tag)
    farm = api('/ms1/api/v1/farms','POST',dict(name='QA '+tag,latitude=35.68,longitude=10.10,areaM2=20000),201)
    plot = api('/ms1/api/v1/farms/'+farm['id']+'/plots','POST',dict(name='Plot '+tag,areaM2=5000,
             latitude=35.68,longitude=10.10,irrigationMethod='DRIP',efficiencyFraction=.90,flowLps=1.5),201)
    require(plot['efficiencyKind']=='DECLARED' and not plot.get('demoData',False),'Plot efficiency/data')
    tomato = next(c for c in api('/ms3/api/v1/crops') if c.get('code')=='TOMATO')
    planting = api('/ms3/api/v1/plantings','POST',dict(plotId=plot['id'],cropId=tomato['id'],
                    plantedOn=str(day-timedelta(days=94))),201)
    pid=str(UUID(planting['publicId']))
    require(planting['status']=='ACTIVE' and planting['plotId']==plot['id'],'Unexpected planting')
    passed('MS1 plot and MS3 active planting with public UUID')
    p = api(W,'POST',dict(plantingId=pid,startDate=str(day),days=7),201)
    plan_id=str(UUID(p['planId']))
    url=W+'/'+plan_id
    require(p['plotId']==plot['id'] and p['farmId']==farm['id'] and p['plantingId']==pid,'Plan ownership links')
    validate(p,1,7,day)
    analytics='/ms6/api/v1/irrigation-analytics?plotId='+plot['id']+'&from='+str(day)+'&to='+str(day+timedelta(days=6))
    wait_for(lambda:consumers(plan_id,analytics,p),'MS5 and MS6 matched all seven days')
    require(api(url)['planId']==plan_id,'Owner GET')
    require(api(url,user='farmer2',expected=403)['code']=='PLAN_NOT_OWNED','Other farmer not rejected by MS4')
    api(url,user='viewer',expected=403)
    api(url,user=None,expected=401)
    api('/ms4/internal/water-estimates/season','POST',expected=403)
    passed('Owner 200, other farmer 403, viewer 403, anonymous 401, internal route denied')
    revised=api(url,'PUT',{'days':3})
    validate(revised,2,3,day)
    require([(r['revision'],len(r['days'])) for r in api(url+'/revisions')]==[(1,7),(2,3)],'History')
    wait_for(lambda:consumers(plan_id,analytics,revised),'MS5/MS6 revised from seven days to three')
    season=api('/ms5/api/v1/seasonal-water-budget?plantingId='+pid+'&months=3')
    require(season['status']=='AVAILABLE' and season['demoData'] is False and season['months']
            and all(all(m.get(k) is not None for k in ('lowM3','typicalM3','highM3')) for m in season['months']),
            'Seasonal climate is unavailable or uses demonstration data')
    passed('MS5 seasonal budget via MS4 and climate inputs')
    history(pid,plot['id'],season)
    records='/ms6/api/v1/irrigation-records'
    entry=api(records,'POST',dict(plotId=plot['id'],date=str(day),volumeM3=12,note='QA '+tag),201)
    wait_for(lambda:api('/ms5/api/v1/irrigation-receipts/'+entry['id'])['recordId']==entry['id'],'MS6 journal event reached MS5')
    require(api(url)['plantingId']==pid, 'Refusing to delete a different plan')
    api(url,'DELETE',expected=204)
    api(url,expected=404)
    wait_for(lambda:consumers(plan_id,analytics),'MS4 soft delete reached both consumers')
    require(close(api(records+'/'+entry['id'])['volumeM3'],12),'Recorded irrigation lost')
    passed('Recorded irrigation survived deletion')
    print('SCENARIO PASSED. Check the browser flow and oral demonstration separately.')

if __name__=='__main__':
    try:
        run()
    except Exception as exc:
        print('[FAIL]',type(exc).__name__,str(exc)[:300])
        sys.exit(1)
