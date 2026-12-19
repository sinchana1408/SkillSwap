import { spawn, spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { createWriteStream } from 'node:fs';
import { mkdir, mkdtemp, readFile, writeFile, rm } from 'node:fs/promises';
import { auditPage, saveAccessibility } from './phase11-accessibility.mjs';
import path from 'node:path';

if (process.env.SKILLSWAP_ISOLATED_E2E !== '1' ||
    !process.env.SPRING_DATASOURCE_URL?.startsWith('jdbc:mysql://127.0.0.1:'))
  throw Error('Run through verify-mysql.ps1 with -RunBrowser and its isolated loopback database.');
const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase10-'));
const args=path.join(temp,'phase10-'+tag+'.args'), probeArgs=path.join(temp,'phase10-probe-'+tag+'.args');
const shots=path.resolve(process.env.SKILLSWAP_SCREENSHOT_DIR || 'docs/screenshots/phase10');
await mkdir(shots,{recursive:true});
const origin='http://127.0.0.1:5180', api='http://127.0.0.1:18088/api', debug='http://127.0.0.1:19230';
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const clockKey=randomBytes(40).toString('hex');
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp,
  SERVER_ADDRESS:'127.0.0.1',SERVER_PORT:'18088',CORS_ALLOWED_ORIGINS:origin,
  API_PROXY_TARGET:'http://127.0.0.1:18088',JWT_SECRET:randomBytes(48).toString('hex'),
  SKILLSWAP_TEST_CLOCK_KEY:clockKey,AUTH_REQUESTS_PER_MINUTE:'500',EXCHANGE_REQUESTS_PER_MINUTE:'1000'};
delete env.MYSQL_PWD;
const xml=await readFile('backend/target/surefire-reports/TEST-com.skillswap.AdminIntegrationTest.xml','utf8');
const cp=xml.match(/<property name="java.class.path" value="([^"]+)"/)?.[1]
  ?.replaceAll('&amp;','&').replaceAll('&quot;','"').replaceAll('&lt;','<').replaceAll('&gt;','>').replaceAll('\\','/');
if(!cp)throw Error('Run Maven verify before browser verification.');
await writeFile(args,'-cp\n"'+cp+'"\ncom.skillswap.SkillSwapApplication\n');
await writeFile(probeArgs,'-cp\n"'+cp+'"\ncom.skillswap.Phase10DatabaseProbe\n');
const opts={cwd:root,windowsHide:true,stdio:'ignore'};
const log=createWriteStream(path.join(temp,'phase10-browser-'+tag+'.log'));
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function until(fn,label,timeout=30000){
  const end=Date.now()+timeout;let last;
  while(Date.now()<end){try{const v=await fn();if(v)return v;}catch(e){last=e;}await sleep(150);}
  throw Error('Timed out '+label+(last?' · '+last.message:''));
}
function start(username){
  const p=spawn(java,['@'+args],{...opts,env:{...env,
    SPRING_PROFILES_ACTIVE:username?'local,scheduling-e2e,local-admin':'local,scheduling-e2e',
    SKILLSWAP_BOOTSTRAP_ADMIN_USERNAME:username||''},stdio:['ignore','pipe','pipe']});
  p.stdout.pipe(log,{end:false});p.stderr.pipe(log,{end:false});return p;
}
let backend=start(),socket,browserEvaluate;
const responses=[],exceptions=[],consoleErrors=[];
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js',...(process.env.SKILLSWAP_PHASE11_MYSQL==='1'?['preview']:[]),'--host','127.0.0.1','--port','5180','--strictPort'],
  {...opts,env,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
  ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19230','--user-data-dir='+profile,
   '--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],{...opts,env});
async function ready(){await until(async()=>(await fetch(api+'/v1/system/status')).ok,'backend startup',90000);}
async function stop(){backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'backend stop',20000);}
const people={};
function client(label){
  const cookies=new Map();
  async function call(route,method='GET',data,token,extra={}){
    const headers={...extra};
    if(cookies.size)headers.Cookie=[...cookies].map(([k,v])=>k+'='+v).join('; ');
    if(cookies.has('XSRF-TOKEN'))headers['X-XSRF-TOKEN']=cookies.get('XSRF-TOKEN');
    if(data!==undefined)headers['Content-Type']='application/json';
    if(token)headers.Authorization='Bearer '+token;
    const r=await fetch(api+route,{method,headers,body:data===undefined?undefined:JSON.stringify(data)});
    for(const cookie of r.headers.getSetCookie()){
      const pair=cookie.split(';',1)[0],i=pair.indexOf('=');if(i>0)cookies.set(pair.slice(0,i),pair.slice(i+1));
    }
    return r;
  }
  async function ok(route,method='GET',data,token,extra){
    const r=await call(route,method,data,token,extra);
    if(!r.ok)throw Error(label+' '+method+' '+route+' HTTP '+r.status);
    const text=await r.text();return text?JSON.parse(text):null;
  }
  return {call,ok};
}
async function register(label){
  const username='p10_'+label.toLowerCase()+'_'+tag,email=username+'@example.test';
  const password=randomBytes(24).toString('base64url')+'A!1', c=client(label);
  await c.ok('/auth/csrf');
  const u=await c.ok('/auth/register','POST',{fullName:'Fictional '+label,username,email,password,confirmPassword:password});
  people[label]={...c,username,email,password,id:u.id};
}
async function loginApi(label){
  const p=people[label];await p.ok('/auth/csrf');
  const s=await p.ok('/auth/login','POST',{email:p.email,password:p.password});p.token=s.accessToken;
}
const call=(label,route,method='GET',body,extra)=>people[label].ok(route,method,body,people[label].token,extra);
try{
  await ready();
  for(const label of ['A','B','C'])await register(label);
  await stop();backend=start(people.A.username);await ready();
  for(const label of ['A','B','C'])await loginApi(label);
  const me=await call('A','/users/me');if(!me.roles.includes('ROLE_ADMIN'))throw Error('Bootstrap did not grant ADMIN.');
  if((await people.B.call('/admin/dashboard','GET',undefined,people.B.token)).status!==403)
    throw Error('Ordinary API access was not denied.');
  const catalog=(await call('B','/skills?size=100')).content;
  const skill=name=>{const x=catalog.find(s=>s.name===name);if(!x)throw Error('Missing skill '+name);return x.id;};
  const javaSkill=skill('Java'),python=skill('Python');
  for(const [p,teach,learn] of [['B',javaSkill,python],['C',python,javaSkill]]){
    await call(p,'/users/me/skills','POST',{skillId:teach,type:'TEACH',currentProficiency:'ADVANCED',experienceDescription:'Fictional practice'});
    await call(p,'/users/me/skills','POST',{skillId:learn,type:'LEARN',currentProficiency:'BEGINNER',desiredProficiency:'INTERMEDIATE',learningObjective:'Practice fundamentals'});
    await call(p,'/users/me/notification-preferences','PUT',{exchanges:true,sessions:true,reminders:true,reviews:true,announcements:true});
  }
  const exchange=await call('B','/exchanges','POST',{receiverId:people.C.id,offeredSkillId:javaSkill,requestedSkillId:python});
  await call('C','/exchanges/'+exchange.id+'/accept','PATCH');
  const base=Date.now(),localStart=new Date(base+2*3600000).toISOString().slice(0,19);
  const session=await call('B','/sessions','POST',{exchangeId:exchange.id,teacherId:people.B.id,learnerId:people.C.id,
    skillId:javaSkill,title:'Fictional Java lesson',objectives:'Practice fundamentals',localStart,offset:'Z',
    timezone:'UTC',durationMinutes:60,acknowledgeUnknownAvailability:true});
  await call('C','/sessions/'+session.id+'/confirm','PATCH',{acknowledgeUnknownAvailability:true});
  await call('B','/test-clock','POST',{instant:new Date(base+4*3600000).toISOString()},{'X-Scheduling-Test-Key':clockKey});
  await call('B','/sessions/'+session.id+'/complete','PATCH');
  await call('C','/sessions/'+session.id+'/complete','PATCH');
  const review=await call('C','/reviews','POST',{sessionId:session.id,overall:5,knowledge:5,communication:5,punctuality:5,
    teaching:5,feedback:['CLEAR_EXPLANATIONS']});
  await call('B','/test-clock','POST',{instant:new Date(base).toISOString()},{'X-Scheduling-Test-Key':clockKey});
  if((await call('C','/users/'+people.B.id+'/rating-summary')).averageOverall!==5)throw Error('Initial rating mismatch.');
  const pages=await until(async()=>{const r=await fetch(debug+'/json/list');return r.ok&&r.json();},'Chrome');
  socket=new WebSocket(pages.find(p=>p.type==='page').webSocketDebuggerUrl);
  await new Promise((resolve,reject)=>{socket.onopen=resolve;socket.onerror=reject;});
  let seq=0;const pending=new Map();
  socket.onmessage=({data})=>{
    const m=JSON.parse(data);
    if(m.id){const p=pending.get(m.id);if(!p)return;pending.delete(m.id);m.error?p.reject(Error(m.error.message)):p.resolve(m.result);}
    else if(m.method==='Runtime.exceptionThrown')exceptions.push(m.params.exceptionDetails.text);
    else if(m.method==='Runtime.consoleAPICalled'&&m.params.type==='error')consoleErrors.push(m.params.args.map(x=>x.value||x.description).join(' '));
    else if(m.method==='Network.responseReceived'){
      const r=m.params.response;if(r.url.startsWith(origin+'/api/'))responses.push([new URL(r.url).pathname,r.status]);
    }
  };
  function command(method,params={}){const id=++seq;return new Promise((resolve,reject)=>{pending.set(id,{resolve,reject});socket.send(JSON.stringify({id,method,params}));});}
  async function evaluate(expression){
    const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});
    if(r.exceptionDetails)throw Error('Browser evaluation failed');return r.result.value;
  }
  browserEvaluate=evaluate;
  const has=t=>'document.body.innerText.includes('+JSON.stringify(t)+')';
  async function wait(expr,label){return until(()=>evaluate(expr),label,25000);}
  async function go(route){
    await evaluate('history.pushState({},"",'+JSON.stringify(route)+');window.dispatchEvent(new PopStateEvent("popstate"));true');
  }
  async function visit(route,title){
    await go(route);await wait('location.pathname==='+JSON.stringify(route)+' && '+has(title),'visit '+route);
    await wait('!document.querySelector("div[aria-label=Loading]")','load '+route);
  }
  async function click(text,selector='body'){
    const scope='document.querySelector('+JSON.stringify(selector)+')';
    await wait('(()=>{const s='+scope+';if(!s)return false;const e=[...s.querySelectorAll("a,button")].find(x=>x.textContent.trim()==='+JSON.stringify(text)+');if(!e)return false;e.click();return true;})()','click '+text);
  }
  async function rowClick(match,text){
    const predicate=typeof match==='number'?'x.cells[0]?.textContent.trim()==='+JSON.stringify(String(match)):
      '[...x.cells].some(c=>c.textContent.trim()==='+JSON.stringify(String(match))+')';
    await wait('(()=>{const r=[...document.querySelectorAll("tbody tr")].find(x=>'+predicate+');const b=r&&[...r.querySelectorAll("button")].find(x=>x.textContent.trim()==='+JSON.stringify(text)+');if(!b)return false;b.click();return true;})()','row '+match+' '+text);
  }
  async function search(value){
    await wait('!!document.querySelector("main input[type=search]")','search field');
    await evaluate('(()=>{const e=document.querySelector("main input[type=search]");Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,"value").set.call(e,'+
      JSON.stringify(value)+');e.dispatchEvent(new Event("input",{bubbles:true}));e.dispatchEvent(new Event("change",{bubbles:true}));return true;})()');
    await wait(has(value),'search result');
  }
  async function fillFields(values,selector='[role=dialog]'){
    await wait('(()=>{const s=document.querySelector('+JSON.stringify(selector)+');if(!s)return false;const f=[...s.querySelectorAll("input,textarea,select")];const v='+JSON.stringify(values)+';return f.length>=v.length&&v.every((x,i)=>!(f[i] instanceof HTMLSelectElement)||[...f[i].options].some(o=>o.value===String(x)));})()','form options');
    const expr='(()=>{const s=document.querySelector('+JSON.stringify(selector)+');if(!s)return false;const f=[...s.querySelectorAll("input,textarea,select")],v='+JSON.stringify(values)+';if(f.length<v.length)return false;v.forEach((x,i)=>{const e=f[i],p=e instanceof HTMLSelectElement?HTMLSelectElement.prototype:e instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;Object.getOwnPropertyDescriptor(p,"value").set.call(e,String(x));e.dispatchEvent(new Event("input",{bubbles:true}));e.dispatchEvent(new Event("change",{bubbles:true}));});return true;})()';
    await wait(expr,'fill form');
  }
  async function login(label){
    await wait('location.pathname==="/login"','login page');
    await fillFields([people[label].email,people[label].password],'main form');await click('Sign in');
    await wait('location.pathname==="/dashboard"','login '+label);
  }
  async function logout(){
    await wait('!!document.querySelector("summary[aria-label]")','account menu');
    await evaluate('document.querySelector("summary[aria-label]").click()');await click('Log out');
    await wait('location.pathname==="/login"','logout');
  }
  async function viewport(width,height=900){
    await command('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile:false});await sleep(250);
  }
  async function theme(value){
    await wait('!!document.querySelector("select[aria-label=Appearance]")','theme selector');
    await evaluate('(()=>{const e=document.querySelector("select[aria-label=Appearance]");Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype,"value").set.call(e,'+
      JSON.stringify(value)+');e.dispatchEvent(new Event("change",{bubbles:true}));return true;})()');
    await wait('document.documentElement.dataset.theme==='+JSON.stringify(value),'theme '+value);
  }
  async function shot(name,mask=false){
    await sleep(600);
    if(mask)await evaluate('(()=>{const s=document.createElement("style");s.id="capture-privacy";s.textContent="[data-confidential]{color:transparent!important;background:#64748b!important;border-radius:4px!important;text-shadow:none!important}";document.head.append(s);return true;})()');
    const r=await command('Page.captureScreenshot',{format:'png',fromSurface:true,captureBeyondViewport:false});
    await writeFile(path.join(shots,name+'.png'),Buffer.from(r.data,'base64'));
    if(mask)await evaluate('document.getElementById("capture-privacy")?.remove();true');
  }
  await command('Page.enable');await command('Runtime.enable');await command('Network.enable');
  await command('Emulation.setEmulatedMedia',{features:[{name:'prefers-color-scheme',value:'light'}]});
  await viewport(1440);await until(async()=>(await fetch(origin)).ok,'Vite startup',30000);
  await command('Page.navigate',{url:origin+'/login'});await login('B');
  await go('/admin');await wait(has('Administrator access is required.'),'ordinary route denied');
  await go('/reviews/received');await wait('!document.querySelector("div[aria-label=Loading]") && '+has('Report review'),'received review');
  await click('Report review');await fillFields(['INAPPROPRIATE_REVIEW']);await click('Submit report','[role=dialog]');
  await wait(has('Your confidential report has been recorded.'),'report submitted');await click('Done','[role=dialog]');
  await logout();await login('A');await visit('/admin','Admin overview');
  await wait('!!document.querySelector("main h2") && !document.querySelector("div[aria-label=Loading]")','dashboard data');
  await wait('document.querySelectorAll("main canvas[role=img]").length>=5','analytics charts');
  await shot('01-dashboard');
  await evaluate('[...document.querySelectorAll("h2")].find(x=>x.textContent==="Platform analytics").scrollIntoView();true');
  await shot('02-analytics');
  await visit('/admin/users','User management');await shot('03-users');
  await visit('/admin/users/'+people.C.id,'Account details');await shot('04-user-details');
  await visit('/admin/categories','Category management');await click('Create category');
  const categoryName='Fictional category '+tag;
  await fillFields([categoryName,'Fictional category for local verification.']);await click('Save','[role=dialog]');
  await search(categoryName);await shot('05-categories');
  const cats=await call('A','/admin/categories?q='+encodeURIComponent(categoryName));
  const categoryId=cats.content[0].id;
  await visit('/admin/skills','Skill management');await click('Create skill');
  const skillName='Fictional skill '+tag;
  await fillFields([skillName,'Fictional practice skill.',categoryId]);await click('Save','[role=dialog]');
  await search(skillName);await shot('06-skills');
  const found=await call('B','/skills?q='+encodeURIComponent(skillName));
  const custom=found.content[0].id;
  await call('B','/users/me/skills','POST',{skillId:custom,type:'TEACH',currentProficiency:'INTERMEDIATE',experienceDescription:'Fictional practice'});
  await rowClick(skillName,'Deactivate');await click('Confirm','[role=dialog]');
  await until(async()=>!(await call('B','/skills?q='+encodeURIComponent(skillName))).content.length,'skill hidden');
  await visit('/admin/exchanges','Exchange monitoring');await shot('07-exchanges');
  await visit('/admin/sessions','Learning session monitoring');await shot('08-sessions');
  await visit('/admin/reviews','Review moderation');await shot('09-reviews');
  const queue=await call('A','/admin/reports?type=REVIEW&size=100');
  const report=queue.content.find(r=>r.targetId===review.id);if(!report)throw Error('Report missing.');
  const detail=await call('A','/admin/reports/'+report.id);
  if([report,detail].some(r=>Object.keys(r).some(k=>/reporter|email|password|token/i.test(k))))
    throw Error('Confidential report identity or credentials exposed.');
  await visit('/admin/reports','Confidential reports');await shot('10-reports',true);
  await visit('/admin/reports/'+report.id,'Report #');await shot('11-report-details',true);
  await click('Assign');await fillFields([people.A.id]);await click('Assign','[role=dialog]');
  await wait(has('Start investigation'),'assigned');await click('Start investigation');
  await wait(has('Resolve'),'investigation started');await click('Resolve');
  await fillFields(['NO_ACTION','Fictional decision for verification.']);await click('Confirm','[role=dialog]');
  await wait(has('RESOLVED'),'report resolved');
  await visit('/admin/reviews','Review moderation');await rowClick(review.id,'Inspect');
  await click('Hide','[role=dialog]');await fillFields(['Fictional moderation decision.']);await click('Confirm','[role=dialog]');
  await wait('!document.querySelector("[role=dialog]")','review hidden');
  if((await call('C','/users/'+people.B.id+'/rating-summary')).averageOverall!=null)throw Error('Hidden review still counted.');
  await visit('/admin/users/'+people.C.id,'Account details');await click('Suspend account');
  await fillFields(['Fictional suspension reason.']);await click('Confirm','[role=dialog]');
  await wait(has('Reactivate account'),'account suspended');
  if((await people.C.call('/users/me','GET',undefined,people.C.token)).status!==401)throw Error('Suspended access still works.');
  await click('Reactivate account');await click('Confirm','[role=dialog]');
  await wait(has('Suspend account'),'account reactivated');
  if((await people.C.call('/users/me','GET',undefined,people.C.token)).status!==401)throw Error('Old token reactivated.');
  await visit('/admin/announcements','System announcements');await click('Create draft');
  const announcementTitle='Fictional announcement '+tag;
  await fillFields([announcementTitle,'A local platform update.','USERS']);await click('Save draft','[role=dialog]');
  await wait(has(announcementTitle),'draft created');await rowClick(announcementTitle,'Publish');
  await click('Confirm','[role=dialog]');
  await wait('[...document.querySelectorAll("tbody tr")].some(r=>r.innerText.includes('+JSON.stringify(announcementTitle)+') && r.innerText.includes("PUBLISHED"))','announcement published');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
    await until(async()=>{
      const inbox=await call('B','/notifications?size=100&type=SYSTEM_ANNOUNCEMENT');
      return inbox.content.some(n=>n.type==='SYSTEM_ANNOUNCEMENT' && n.title===announcementTitle);
    },'announcement delivered to opted-in user');
  }
  await shot('12-announcements');
  await visit('/admin/audit-logs','Administrative audit logs');await shot('13-audit-logs');
  const attempt=await people.A.call('/admin/audit-logs','DELETE',undefined,people.A.token);
  if(attempt.ok)throw Error('Audit deletion unexpectedly succeeded.');
  await visit('/admin','Admin overview');await theme('dark');await shot('14-dark-theme');await theme('light');
  if(process.env.SKILLSWAP_PHASE11_MYSQL==='1') {
    const accessibility=[];
    for(const appearance of ['light','dark']) {
      await theme(appearance);
      for(const [route,title] of [['/admin','Admin overview'],['/admin/users','User management'],
          ['/admin/reports','Confidential reports'],['/admin/audit-logs','Administrative audit logs']]) {
        await go(route);await wait(has(title)+' && !document.querySelector("[aria-label=Loading]")','accessibility '+route);
        await sleep(300);await auditPage(evaluate,route+' '+appearance,accessibility);
      }
    }
    await saveAccessibility(accessibility,'admin');await theme('light');
  }
  await viewport(390,844);await wait('!!document.querySelector("button[aria-label=\\"Open admin navigation\\"]")','mobile navigation');
  await evaluate('document.querySelector("button[aria-label=\\"Open admin navigation\\"]").click();true');
  await wait('!!document.querySelector("[role=dialog]")','mobile menu');await click('Users','[role=dialog]');
  await wait(has('User management'),'mobile navigation destination');await go('/admin');await wait(has('Admin overview'),'mobile overview');
  await wait('!document.querySelector("div[aria-label=Loading]")','mobile data');await shot('15-mobile-dashboard');
  const widths=[390,768,1024,1440];let checks=0;
  for(const width of widths){await viewport(width);for(const route of ['/admin','/admin/users','/admin/categories','/admin/skills','/admin/reports','/admin/audit-logs']){
    await go(route);await wait('location.pathname==='+JSON.stringify(route)+' && !document.querySelector("div[aria-label=Loading]")','responsive '+route);
    const dimensions=await evaluate('({client:document.documentElement.clientWidth,scroll:document.documentElement.scrollWidth})');
    if(dimensions.scroll>dimensions.client+1)throw Error('Horizontal overflow '+width+' '+route);checks++;
  }}
  await command('Page.navigate',{url:'about:blank'});await stop();backend=start();await ready();
  if((await call('A','/admin/users/'+people.C.id)).active!==true)throw Error('Persistence failed.');
  const probe=spawnSync(java,['@'+probeArgs],{...opts,env:{...env,PHASE10_ADMIN_ID:String(people.A.id),
    PHASE10_USER_B:String(people.B.id),PHASE10_USER_C:String(people.C.id)},encoding:'utf8',stdio:'pipe',timeout:30000});
  if(probe.status!==0)throw Error('Isolated database probe failed: '+(probe.stderr||'').slice(-600));
  const bad=responses.filter(([p,s])=>s>=400&&!((p==='/api/auth/refresh'||p==='/api/auth/login')&&s===401));
  if(exceptions.length||consoleErrors.length||bad.length)throw Error('Browser errors '+JSON.stringify({exceptions,consoleErrors,bad}));
  console.log('PASS: Phase 10 Chrome workflows, 15 screenshots, '+checks+' responsive checks, MySQL persistence and audit probe.');
  console.log('Browser API responses '+responses.length+'; runtime exceptions '+exceptions.length+'; console errors '+consoleErrors.length+'.');
}catch(error){
  if(socket?.readyState===WebSocket.OPEN){
    try{
      const detail=await browserEvaluate('JSON.stringify({alerts:[...document.querySelectorAll("[role=alert]")].map(e=>e.innerText),dialog:!!document.querySelector("[role=dialog]"),fields:[...document.querySelectorAll("[role=dialog] input,[role=dialog] textarea,[role=dialog] select")].map(e=>({tag:e.tagName,valid:e.validity.valid,options:e.options?.length,value:e.type==="password"?"[redacted]":e.value}))})');
      console.error('Browser diagnostics '+detail+'; recent responses '+JSON.stringify(responses.slice(-12)));
    }catch{}
  }
  throw error;
}finally{
  if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
  chrome.kill();vite.kill();backend.kill();await sleep(700);log.end();
  await rm(args,{force:true}).catch(()=>{});await rm(probeArgs,{force:true}).catch(()=>{});
  if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase10-'))
    await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}

