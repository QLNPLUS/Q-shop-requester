"""Immutable one-batch GitHub Actions publisher. Receipts are not acceptance by moderation."""
import datetime,hashlib,io,json,os,re,subprocess,sys,urllib.error,urllib.parse,urllib.request,uuid
from pathlib import Path
CFG=Path('.github/release/frozen-ports.json')
raw=CFG.read_bytes()
def require(v,label):
 if not v: raise RuntimeError(label)
require(hashlib.sha256(raw).hexdigest()==os.environ['LOCK'],'release lock mismatch')
j=json.loads(raw); repo=j['repository']; project=j['project']; rows=j['files']; env=os.environ
def gh(*args):
 return subprocess.check_output(['gh',*args],text=True,encoding='utf-8').strip()
def api(path,*ext):return json.loads(gh('api',path,*ext))
def note(msg):
 print(msg,flush=True)
 with open(env['GITHUB_STEP_SUMMARY'],'a',encoding='utf-8') as out:out.write(msg+'\n\n')
def h(data):return hashlib.sha256(data).hexdigest()
def default_meta(row):
 m=dict(row['meta']);m['gameVersions']=row['version_ids']
 related=(m.get('relations') or {}).get('projects',[])
 expected=([(1654563,'q-shop')] if project!=1654563 else [])+([(306612,'fabric-api')] if row['target'].startswith('fabric-') else [])
 require(len(related)==len(expected) and all(set(r)=={'projectID','slug','type'} and type(r['projectID']) is int and r['type']=='requiredDependency' for r in related) and {(r['projectID'],r['slug']) for r in related}==set(expected),'unexpected dependency declaration')
 if not related:m.pop('relations',None)
 return m
def get_asset(aid):
 return subprocess.check_output(['gh','api','-H','Accept: application/octet-stream',f'repos/{repo}/releases/assets/{aid}'])
def checked(row):
 tag=row['tag']; rid=row['release'];r=api(f'repos/{repo}/releases/{rid}');a,=r['assets']
 rt=api(f'repos/{repo}/git/ref/tags/{tag}')['object']
 require(rt['type']=='commit' and rt['sha']==row['source'],'tag no longer matches the tested source')
 require(r['tag_name']==tag and r['prerelease'] and r['name']==row['meta']['displayName'],'release drift')
 require(a['state']=='uploaded' and a['id']==row['asset'] and a['name']==row['filename'] and a['size']==row['size'] and a['digest']=='sha256:'+row['sha256'],'asset metadata drift')
 data=get_asset(a['id']);require(h(data)==row['sha256'],'download hash mismatch')
 return r,data
def base():
 require(env['GITHUB_REPOSITORY']==repo and env['GITHUB_REF']=='refs/heads/'+j['branch'] and env['GITHUB_EVENT_NAME']=='workflow_dispatch','unexpected execution context')
 require(env['GITHUB_ACTOR']==repo.split('/')[0] and env.get('GITHUB_TRIGGERING_ACTOR',env['GITHUB_ACTOR'])==env['GITHUB_ACTOR'],'only repository owner dispatches this frozen batch')
 require(len(rows)==12 and len({r['target'] for r in rows})==12 and len({r['release'] for r in rows})==12,'unexpected batch scope')
 for x in rows:
  default_meta(x) # validate all dependencies before any submission
  require(x['meta']['releaseType']=='beta' and x['meta']['displayName']+'.jar'==x['filename'] and x['meta']['gameVersions'][0]==x['target'].split('-',1)[1],'metadata mismatch')
def review():
 if not j.get('review_environment'):return
 hist=api(f'repos/{repo}/actions/runs/{env["GITHUB_RUN_ID"]}/approvals')
 require(any(e['state']=='approved' and e['user']['login']==repo.split('/')[0] and any(t['name']==j['review_environment'] for t in e['environments']) for e in hist),'repository owner deployment review was not recorded')
def reconcile_prior():
 prev=j.get('previousAttempt')
 if not prev:return
 origin=api(f'repos/{repo}/actions/runs/{prev["run"]}')
 require(origin['conclusion']=='failure' and origin['head_sha']==prev['opsSha'] and origin['run_attempt']==1 and origin['head_branch']==j['branch'],'recovery predecessor mismatch')
 ls=api(f'repos/{repo}/actions/runs/{prev["run"]}/artifacts?per_page=100')
 require(ls['total_count']==1,'unexpected receipt in predecessor; reconcile before submit')
 art,=ls['artifacts']
 require(art['name']==prev['artifactName'] and art['id']==prev['artifactId'] and art['digest']==prev['artifactDigest'] and not art['expired'],'predecessor audit artifact changed')
 jobs=api(f'repos/{repo}/actions/runs/{prev["run"]}/jobs?per_page=100')['jobs']
 require({k['name']:k['conclusion'] for k in jobs}=={'github':'success','pre-submit':'success','submit-curseforge':'failure'},'predecessor jobs changed')
def no_prior_attempt():
 reconcile_prior()
 lst=api(f'repos/{repo}/actions/artifacts?name={j["attempt"]}&per_page=100')
 require(lst['total_count']==0,'a submission attempt already exists; reconcile individual receipts, never retry a batch blindly')
def dependent():
 if repo=='QLNPLUS/Q-shop':return
 run_id=env.get('BASE_RUN','')
 require(run_id.isdecimal(),'supply the verified main QShop submission run')
 run=api('repos/QLNPLUS/Q-shop/actions/runs/'+run_id)
 require(run['status']=='completed' and run['conclusion']=='success' and run['event']=='workflow_dispatch' and run['head_branch']=='ops/qshop-2.4.1-ports-20261228','invalid base run')
 jobs=api('repos/QLNPLUS/Q-shop/actions/runs/'+run_id+'/jobs?per_page=100')['jobs']
 require(any(y['name']=='submit-curseforge' and y['conclusion']=='success' for y in jobs),'main QShop file submission has not succeeded')
class NoRedirect(urllib.request.HTTPRedirectHandler):
 def redirect_request(self,*args):return None
CF=urllib.request.build_opener(NoRedirect())
def cf(url,tok,dat=None,extra=None):
 req=urllib.request.Request('https://minecraft.curseforge.com/api/'+url,dat,{'X-Api-Token':tok,'User-Agent':'QShop-release-Actions/1','Accept':'application/json',**(extra or {})})
 with CF.open(req,timeout=90) as resp:return json.load(resp)
def submit():
 review();dependent();reconcile_prior()
 require(env['GITHUB_RUN_ATTEMPT']=='1','workflow reruns may not upload')
 token=env.get('CF_UPLOAD_TOKEN','');require(token,'repository CurseForge credential missing')
 require(str(project)==env['CF_PROJECT'],'repository project ID mismatch')
 versions={k['id']:k['name'] for k in cf('game/versions',token)}
 files=[]
 for x in rows:
  require([versions.get(i) for i in x['version_ids']]==x['meta']['gameVersions'],'CurseForge version-ID mapping changed')
  r,bs=checked(x);require(not r['draft'],'must publish GitHub prerelease first');files.append((x,bs))
 # All checks complete before sending; no HTTP retries or POST redirects.
 receipts=[]
 for x,bs in files:
  boundary='QShop-'+uuid.uuid4().hex
  lead=('--'+boundary+'\r\nContent-Disposition: form-data; name="metadata"\r\nContent-Type: application/json\r\n\r\n').encode()
  mid=('\r\n--'+boundary+'\r\nContent-Disposition: form-data; name="file"; filename="'+x['filename']+'"\r\nContent-Type: application/java-archive\r\n\r\n').encode()
  data=lead+json.dumps(default_meta(x),ensure_ascii=False).encode()+mid+bs+('\r\n--'+boundary+'--\r\n').encode()
  print('Submitting '+x['filename'],flush=True)
  try:
   res=cf(f'projects/{project}/upload-file',token,data,{'Content-Type':'multipart/form-data; boundary='+boundary})
  except urllib.error.HTTPError as exc:
   # Only a limited diagnostic; never print URLs/headers, request bodies or secrets. No retries.
   try:
    obj=json.loads(exc.read(8192))
    msg=str(obj.get('errorMessage') or obj.get('message') or 'no API message')[:600] if isinstance(obj,dict) else 'no API message'
    msg=msg.replace(token,'[redacted]').replace(env.get('GH_TOKEN') or token,'[redacted]')
    msg=re.sub(r'[^\w\s.,:;/()\[\]+=\-]','?',msg)
    msg=' '.join(msg.split())
   except Exception:msg='no structured API message'
   Path('submission-error.json').write_text(json.dumps({'project':project,'file':x['filename'],'sha256':x['sha256'],'http':exc.code,'message':msg,'acceptedEarlier':len(receipts)}))
   raise RuntimeError(f'CurseForge rejected {x["filename"]}: HTTP {exc.code} ({msg}); no automatic retry') from None
  fid=res.get('id');require(type(fid)==int and fid>0,'missing upload ID; do not retry without checking author list')
  rr={'file':x['filename'],'target':x['target'],'sha256':h(bs),'project':project,'fileId':fid,'url':'https://www.curseforge.com/minecraft/mc-mods/'+j['slug']+'/files/'+str(fid)}
  receipts.append(rr);Path('submission-receipts.json').write_text(json.dumps(receipts,indent=2))
  note('Accepted for processing: ['+x['filename']+']('+rr['url']+') (file '+str(fid)+')')
base()
mode=sys.argv[1]
if mode in ('verify','github'):
 require(mode=='verify' or env.get('CONFIRM')=='PUBLISH '+env['LOCK'],'explicit batch confirmation missing')
 inspected=[(x,checked(x)[0]) for x in rows]
 for x,r in inspected:
  if mode=='github' and r['draft']:
   r=api(f'repos/{repo}/releases/{r["id"]}','-X','PATCH','-F','draft=false','-F','prerelease=true','-f','make_latest=false')
   require(not r['draft'] and r['prerelease'],'GitHub prerelease state not confirmed')
  note(('Draft verified: ' if r['draft'] else 'GitHub prerelease verified: ')+'['+x['filename']+']('+r['html_url']+')')
elif mode=='pre-submit':
 require(env.get('CONFIRM')=='PUBLISH '+env['LOCK'] and env['GITHUB_RUN_ATTEMPT']=='1','fresh confirmed run required')
 review();dependent();no_prior_attempt()
 for x in rows:require(not checked(x)[0]['draft'],'GitHub prerelease missing')
 Path('submission-attempt.json').write_text(json.dumps({'run':env['GITHUB_RUN_ID'],'repo':repo,'digest':env['LOCK'],'files':[x['sha256'] for x in rows]},indent=2))
elif mode=='submit':submit()
else:raise ValueError(mode)
