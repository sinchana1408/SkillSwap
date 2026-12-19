import { installBrowserClock, updateBrowserClock } from './browser-test-clock.mjs';
import { spawn, spawnSync } from 'node:child_process';
import { randomBytes, randomUUID } from 'node:crypto';
import { createWriteStream } from 'node:fs';
import { mkdir, mkdtemp, readFile, writeFile, rm } from 'node:fs/promises';
import path from 'node:path';

const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase8-'));
const db=path.join(temp,'phase8-e2e-'+tag), args=path.join(temp,'phase8-'+tag+'.args');
const origin='http://127.0.0.1:5178', api='http://127.0.0.1:18086/api', debug='http://127.0.0.1:19228';
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const clockKey=randomBytes(40).toString('hex');
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp,
  SPRING_PROFILES_ACTIVE:'local,scheduling-e2e',SKILLSWAP_TEST_CLOCK_KEY:clockKey,
  SPRING_DATASOURCE_URL:'jdbc:h2:file:'+db.replaceAll('\\','/')+';MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0',
  SERVER_ADDRESS:'127.0.0.1',SERVER_PORT:'18086',CORS_ALLOWED_ORIGINS:origin,
  JWT_SECRET:randomBytes(40).toString('hex'),API_PROXY_TARGET:'http://127.0.0.1:18086',
  AUTH_REQUESTS_PER_MINUTE:'300',EXCHANGE_REQUESTS_PER_MINUTE:'600',APP_REMINDERS_POLL_MS:'1000'};
const opts={cwd:root,env,windowsHide:true,stdio:'ignore'};
const log=createWriteStream(path.join(temp,'phase8-browser-backend-'+tag+'.log'));
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function until(fn,label,timeout=90000) {
  const end=Date.now()+timeout;let last;
  while(Date.now()<end){try{const v=await fn();if(v)return v;}catch(e){last=e;}await sleep(150);}
  throw Error('Timed out '+label+(last?' · '+last.message:''));
}
// Use the actual Maven test classpath so the clock endpoint is absent from the production jar.
const xml=await readFile('backend/target/surefire-reports/TEST-com.skillswap.SessionIntegrationTest.xml','utf8');
const cp=xml.match(/<property name="java.class.path" value="([^"]+)"/)?.[1]
  ?.replaceAll('&amp;','&').replaceAll('&quot;','"').replaceAll('&lt;','<').replaceAll('&gt;','>').replaceAll('\\','/');
if(!cp)throw Error('Run Maven tests first to generate the test classpath.');
await writeFile(args,'-cp\n"'+cp+'"\ncom.skillswap.SkillSwapApplication\n');
function startApi(){
  const p=spawn(java,['@'+args],{...opts,stdio:['ignore','pipe','pipe']});
  p.stdout.pipe(log,{end:false});p.stderr.pipe(log,{end:false});return p;
}
let backend=startApi();
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5178','--strictPort'],
  {...opts,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
  ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19228','--user-data-dir='+profile,
   '--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],opts);
let socket;
try {
  await until(async()=>(await fetch(api+'/v1/system/status')).ok,'API startup');
  await until(async()=>(await fetch(origin)).ok,'Vite startup');
  const openapi=await (await fetch(api.replace(/\/api$/,'')+'/v3/api-docs')).json();
  for(const [route,method] of [['/api/sessions','post'],['/api/sessions/{id}','get'],
    ['/api/exchanges/{id}/available-slots','get'],['/api/sessions/{id}/reschedule','patch'],
    ['/api/exchanges/{id}/complete','patch'],['/api/reviews','post'],['/api/reviews/eligible-sessions','get'],
    ['/api/reviews/{id}','put'],['/api/users/{id}/rating-summary','get'],['/api/notifications/unread-count','get'],
    ['/api/notifications/{id}/read','patch'],['/api/users/me/notification-preferences','put'],
    ['/api/users/{id}/block','post'],['/api/reports','post'],['/api/admin/announcements','post']])
    if(!openapi.paths?.[route]?.[method])throw Error('Missing OpenAPI operation '+method+' '+route);
  if(!openapi.paths['/api/sessions'].post.parameters?.some(p=>p.in==='header'&&p.name==='Idempotency-Key'))
    throw Error('Missing OpenAPI idempotency header');
  const people={};
  async function create(label) {
    const cookies=new Map();
    async function call(route,method='GET',body,token,extra={}) {
      const headers={...extra};
      if(cookies.size)headers.Cookie=[...cookies].map(([k,v])=>k+'='+v).join('; ');
      if(cookies.has('XSRF-TOKEN'))headers['X-XSRF-TOKEN']=cookies.get('XSRF-TOKEN');
      if(body!==undefined)headers['Content-Type']='application/json';
      if(token)headers.Authorization='Bearer '+token;
      const r=await fetch(api+route,{method,headers,body:body===undefined?undefined:JSON.stringify(body)});
      for(const cookie of r.headers.getSetCookie()){const pair=cookie.split(';',1)[0],i=pair.indexOf('=');if(i>0)cookies.set(pair.slice(0,i),pair.slice(i+1));}
      return r;
    }
    async function ok(route,method='GET',body,token) {
      const r=await call(route,method,body,token);
      if(!r.ok)throw Error(route+' HTTP '+r.status+' '+await r.text());
      return r.status===204?null:r.json();
    }
    await ok('/auth/csrf');
    const username='s8_'+label.toLowerCase()+'_'+tag,email=username+'@example.test',password=randomBytes(24).toString('base64url')+'A!1';
    await ok('/auth/register','POST',{fullName:'Fictional '+label,username,email,password,confirmPassword:password});
    const auth=await ok('/auth/login','POST',{email,password}),token=auth.accessToken;
    const catalog=await ok('/skills?size=100','GET',undefined,token);
    people[label]={id:auth.user.id,email,password,token,call,ok,ids:new Map(catalog.content.map(s=>[s.name,s.id]))};
  }
  for(const label of ['A','B','C'])await create(label);
  async function apiCall(label,route,method='GET',body,status=200,extra={}) {
    const p=people[label],r=await p.call(route,method,body,p.token,extra);
    if(r.status!==status)throw Error(route+' expected '+status+' got '+r.status+' '+await r.text());
    return r.status===204?null:r.json();
  }
  for(const [label,teach,learn,days,start,end] of [
    ['A','Java','Python',['MONDAY','WEDNESDAY'],'09:00','12:00'],
    ['B','Python','Java',['MONDAY','WEDNESDAY'],'10:00','13:00']]) {
    const p=people[label];
    for(const [name,type] of [[teach,'TEACH'],[learn,'LEARN']])
      await apiCall(label,'/users/me/skills','POST',{skillId:p.ids.get(name),type,
        currentProficiency:type==='TEACH'?'ADVANCED':'BEGINNER',
        ...(type==='TEACH'?{experienceDescription:'Fictional practice'}:{desiredProficiency:'INTERMEDIATE',learningObjective:'Practice fundamentals'})},201);
    for(const dayOfWeek of days)await apiCall(label,'/users/me/availability','POST',
      {dayOfWeek,startTime:start,endTime:end},201);
  }
  async function setClock(instant) {await apiCall('A','/test-clock','POST',{instant},200,{'X-Scheduling-Test-Key':clockKey});if(socket?.readyState===WebSocket.OPEN)await updateBrowserClock(evaluate,instant);}
  await setClock('2030-01-07T08:00:00Z');
  const pages=await until(async()=>{const r=await fetch(debug+'/json/list');return r.ok&&r.json();},'Chrome');
  socket=new WebSocket(pages.find(p=>p.type==='page').webSocketDebuggerUrl);
  await new Promise((a,b)=>{socket.onopen=a;socket.onerror=b;});
  let seq=0,proposalRequests=0;const pending=new Map(),responses=[],exceptions=[],consoleErrors=[];
  socket.onmessage=({data})=>{
    const m=JSON.parse(data);
    if(m.id){const p=pending.get(m.id);if(!p)return;pending.delete(m.id);m.error?p.reject(Error(m.error.message)):p.resolve(m.result);}
    else if(m.method==='Runtime.exceptionThrown')exceptions.push(m.params.exceptionDetails.text);
    else if(m.method==='Runtime.consoleAPICalled'&&m.params.type==='error')consoleErrors.push(m.params.args.map(x=>x.value||x.description).join(' '));
    else if(m.method==='Network.requestWillBeSent') {
      const r=m.params.request;
      if(r.url===origin+'/api/sessions'&&r.method==='POST') {
        const key=Object.entries(r.headers).find(([name])=>name.toLowerCase()==='idempotency-key')?.[1];
        if(typeof key==='string'&&/^[0-9a-f-]{36}$/i.test(key))proposalRequests++;
      }
    }
    else if(m.method==='Network.responseReceived'){const r=m.params.response;if(r.url.startsWith(origin+'/api/'))responses.push([new URL(r.url).pathname,r.status]);}
  };
  function command(method,params={}){const id=++seq;return new Promise((resolve,reject)=>{pending.set(id,{resolve,reject});socket.send(JSON.stringify({id,method,params}));});}
  async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});
    if(r.exceptionDetails)throw Error('Browser evaluation failed');return r.result.value;}
  async function wait(expr,label) {
    try{return await until(()=>evaluate(expr),label,20000);}
    catch(e){console.error('Browser state · '+await evaluate('document.body.innerText').catch(()=>'<unavailable>'));
      console.error('Recent network · '+JSON.stringify(responses.slice(-15)));throw e;}
  }
  const has=t=>'document.body.innerText.includes('+JSON.stringify(t)+')';
  async function click(t,within='document') {
    const find='Array.from('+within+'.querySelectorAll("a,button")).find(e=>e.textContent.trim()==='+JSON.stringify(t)+')';
    await wait('(()=>{const e='+find+';if(!e)return false;e.click();return true;})()','button '+t);
  }
  async function fill(values) {
    const expr='(()=>{const v='+JSON.stringify(values)+';for(const [n,x] of Object.entries(v)){const e=document.querySelector("[name="+CSS.escape(n)+"]");if(!e)return false;const p=e instanceof HTMLSelectElement?HTMLSelectElement.prototype:e instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;Object.getOwnPropertyDescriptor(p,"value").set.call(e,x);e.dispatchEvent(new Event("input",{bubbles:true}));e.dispatchEvent(new Event("change",{bubbles:true}));}return true;})()';
    await wait(expr,'fill '+Object.keys(values));
  }
  async function login(label) {
    await wait('location.pathname==="/login"','login page');
    await fill({email:people[label].email,password:people[label].password});await click('Sign in');
    await wait('location.pathname==="/dashboard"','login '+label);
  }
  async function go(route) {await command('Page.navigate',{url:origin+route});}
  async function switchUser(label){await click('Log out');await login(label);}
  async function pickSlot(index=1) {
    await fill({timezone:'UTC'});
    await wait('document.querySelector("[name=slot]")?.options.length > '+index,'shared slots');
    const value=await evaluate('document.querySelector("[name=slot]").options['+index+'].value');
    await fill({slot:value});
    return value;
  }
  await command('Page.enable');await installBrowserClock(command);await command('Runtime.enable');await command('Network.enable');
  await go('/login');await login('A');
  await click('Recommended Matches');await wait(has('Fictional B'),'mutual match');
  const cardB='Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Fictional B"))';
  await click('Send Exchange Request',cardB);await click('Send exchange request');await wait(has('Request Pending'),'request sent');
  const exchange=(await apiCall('A','/exchanges/outgoing')).content[0].id;
  await switchUser('B');await click('Exchange Requests');await click('Incoming');await wait(has('PENDING'),'incoming request');
  await click('Accept');await until(async()=>(await apiCall('B','/exchanges/'+exchange)).status==='ACCEPTED','accepted exchange');
  const proposal={exchangeId:exchange,teacherId:people.A.id,learnerId:people.B.id,skillId:people.A.ids.get('Java'),
    title:'Fictional review lesson',objectives:'Practice Java fundamentals',localStart:'2030-01-07T10:00:00',
    offset:'Z',timezone:'UTC',durationMinutes:60,acknowledgeUnknownAvailability:false};
  const session=await apiCall('A','/sessions','POST',proposal,201,{'Idempotency-Key':randomUUID()});
  await go('/sessions/'+session.id);await wait(has('Fictional review lesson'),'session proposal');
  await click('Confirm');await click('Confirm confirm');await wait(has('CONFIRMED'),'confirmed session');
  const reminderCount=async (who,type)=>(await apiCall(who,'/notifications?size=100&type='+type)).totalElements;
  await until(async()=>await reminderCount('B','SESSION_REMINDER_24H')===1,'24-hour reminder',30000);
  await setClock('2030-01-07T09:15:00Z');
  await until(async()=>await reminderCount('B','SESSION_REMINDER_1H')===1,'one-hour reminder',30000);
  await sleep(2200);
  if(await reminderCount('B','SESSION_REMINDER_24H')!==1 || await reminderCount('B','SESSION_REMINDER_1H')!==1)
    throw Error('Duplicate reminder');
  await setClock('2030-01-07T11:01:00Z');
  async function complete() {
    await go('/sessions/'+session.id);await wait(has('Fictional review lesson'),'session completion');
    await click('Confirm completion');await click('Confirm completion','document.querySelector("[role=dialog]")');
    await wait('!document.querySelector("[role=dialog]")','completion submitted');
  }
  await complete();await switchUser('A');await complete();
  await until(async()=>(await apiCall('A','/sessions/'+session.id)).status==='COMPLETED','dual completion');
  const qualityBefore=(await apiCall('B','/matches/'+people.A.id)).breakdown.quality;
  async function selectStars(n) {
    await wait('!!document.querySelector("[role=dialog] input[type=radio]")','rating fields');
    await wait('(()=>{const d=document.querySelector("[role=dialog]");for(const f of d.querySelectorAll("fieldset")){const r=f.querySelector("input[type=radio][value=\\"'+n+'\\"]");if(r)r.click();}return true;})()','select stars');
  }
  await go('/sessions/'+session.id);await wait(has('Rate session'),'rate action');
  await click('Rate session');await selectStars(5);await click('Submit review');
  await wait('!document.querySelector("[role=dialog]")','review submitted');
  const submitted=(await apiCall('A','/reviews/me/submitted')).content[0];
  if(submitted.overall!==5 || submitted.teaching!==null)throw Error('Teacher review role mismatch');
  await apiCall('A','/reviews','POST',{sessionId:session.id,overall:5,knowledge:5,communication:5,punctuality:5,teaching:null,feedback:[]},409);
  await apiCall('C','/reviews','POST',{sessionId:session.id,overall:5,knowledge:5,communication:5,punctuality:5,teaching:5,feedback:[]},404);
  await switchUser('B');
  await go('/notifications');await wait(has('Review received'),'review notification');
  const inbox=await apiCall('B','/notifications?type=REVIEW_RECEIVED&size=10');
  if(inbox.totalElements!==1)throw Error('Missing review notification');
  const unreadBefore=(await apiCall('B','/notifications/unread-count')).count;
  await click('Mark read','Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Review received"))');
  await until(async()=>(await apiCall('B','/notifications/unread-count')).count===unreadBefore-1,'mark read');
  await click('Mark all read');await until(async()=>(await apiCall('B','/notifications/unread-count')).count===0,'mark all read');
  await go('/sessions/'+session.id);await wait(has('Rate session'),'B rate action');await click('Rate session');
  await selectStars(4);await click('Submit review');await wait('!document.querySelector("[role=dialog]")','B review submitted');
  const aSummary=await apiCall('B','/users/'+people.A.id+'/rating-summary');
  const bSummary=await apiCall('A','/users/'+people.B.id+'/rating-summary');
  if(aSummary.averageOverall!==4 || bSummary.averageOverall!==5)throw Error('Incorrect rating averages');
  if((await apiCall('B','/matches/'+people.A.id)).breakdown.quality===qualityBefore)throw Error('Match reputation did not update');
  await go('/users/'+people.A.id);await wait(has('Published reviews'),'public profile');
  const pub=await apiCall('B','/users/'+people.A.id);
  if('email' in pub || 'passwordHash' in pub || 'timezone' in pub || 'availability' in pub)throw Error('Private profile data exposed');
  await go('/reviews');await wait(has('My reviews'),'reviews page');await click('Received');await wait(has('Fictional A'),'received review');
  await switchUser('A');await go('/users/'+people.A.id);await wait(has('Report review'),'received public review');
  await click('Report review');await fill({reportReason:'INAPPROPRIATE_CONTENT'});await click('Submit report');
  await wait(has('confidential report'),'review report confirmation');await click('Done');
  await go('/reviews');await wait(has('My reviews'),'A reviews');await click('Submitted');await wait(has('Edit'),'submitted review');
  await click('Edit');await selectStars(2);await click('Save review');await wait('!document.querySelector("[role=dialog]")','edit saved');
  if((await apiCall('A','/users/'+people.B.id+'/rating-summary')).averageOverall!==2)throw Error('Edit did not update aggregate');
  await click('Withdraw');await click('Confirm withdrawal');await wait('!document.querySelector("[role=dialog]")','withdrawn');
  if((await apiCall('A','/users/'+people.B.id+'/rating-summary')).averageOverall!==null)throw Error('Withdrawn rating remains');
  await go('/notifications/preferences');await wait(has('Notification preferences'),'preferences');
  await wait('!!document.querySelector("input[type=checkbox]")','preference controls');
  await wait('(()=>{const e=Array.from(document.querySelectorAll("label")).find(x=>x.textContent.includes("Review notifications"))?.querySelector("input");if(!e)return false;e.click();return true;})()','change preference');
  await click('Save preferences');await wait(has('Preferences saved'),'preferences saved');
  if((await apiCall('A','/users/me/notification-preferences')).reviews!==false)throw Error('Preferences not stored');
  await go('/users/'+people.B.id);await wait(has('Report user'),'safety actions');await click('Report user');
  await fill({reportReason:'SPAM'});await click('Submit report');await wait(has('confidential report'),'report confirmation');await click('Done');
  const report=await people.A.call('/reports','POST',{target:'EXCHANGE',targetId:exchange,reason:'SPAM'},people.A.token);
  if(report.status!==202)throw Error('Exchange report failed '+report.status);
  await apiCall('C','/reports','POST',{target:'EXCHANGE',targetId:exchange,reason:'SPAM'},404);
  await click('Block user');await click('Confirm block');await wait('location.pathname==="/discover"','blocked');
  await apiCall('A','/matches/'+people.B.id,'GET',undefined,404);
  await apiCall('B','/users/'+people.A.id,'GET',undefined,404);
  await apiCall('A','/exchanges','POST',{receiverId:people.B.id,offeredSkillId:people.A.ids.get('Java'),requestedSkillId:people.A.ids.get('Python')},404);
  await go('/settings/blocked');await wait(has('Fictional B'),'blocked list');
  await command('Page.navigate',{url:'about:blank'});await wait('location.href==="about:blank"','pause browser polling');
  backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'backend stop',15000);
  const probeArgs=path.join(temp,'phase8-probe-'+tag+'.args');
  await writeFile(probeArgs,'-cp\n"'+cp+'"\ncom.skillswap.Phase8DatabaseProbe\n');
  const probe=spawnSync(java,['@'+probeArgs],{...opts,stdio:'pipe',encoding:'utf8',
    env:{...env,PHASE8_USER_A:String(people.A.id),PHASE8_USER_B:String(people.B.id)}});
  await rm(probeArgs,{force:true}).catch(()=>{});
  if(probe.status!==0)throw Error('Database probe failed: '+probe.stderr+' '+probe.stdout);
  console.log(probe.stdout.trim());
  backend=startApi();await until(async()=>(await fetch(api+'/v1/system/status')).ok,'backend restart');
  if((await apiCall('A','/users/me/notification-preferences')).reviews!==false)throw Error('Preferences did not persist');
  if(!(await apiCall('A','/users/me/blocked-users')).some(u=>u.id===people.B.id))throw Error('Block did not persist');
  if((await apiCall('C','/users/'+people.A.id+'/rating-summary')).averageOverall!==4)throw Error('Review did not persist');
  await go('/settings/blocked');await wait(has('Fictional B'),'persisted blocked list');await click('Unblock');
  await wait(has('No blocked users.'),'unblocked');
  const bad=responses.filter(([p,s])=>s>=400 && !(p==='/api/auth/refresh'&&s===401));
  if(exceptions.length||consoleErrors.length||bad.length)
    throw Error('Browser verification failed '+JSON.stringify({exceptions,consoleErrors,bad}));
  console.log('PASS: exchange, session, reminders, dual completion, role-based reviews, editing, withdrawal, reputation, notifications, preferences, safety and restart persistence.');
  console.log('Browser API responses: '+responses.length+'; runtime exceptions: '+exceptions.length+'; console errors: '+consoleErrors.length);
  console.log('Isolated H2 database: '+db+'.mv.db');
} finally {
  if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
  chrome.kill();vite.kill();backend.kill();await sleep(700);log.end();
  await rm(args,{force:true}).catch(()=>{});
  if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase8-'))
    await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}

