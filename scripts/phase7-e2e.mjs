import { installBrowserClock, updateBrowserClock } from './browser-test-clock.mjs';
import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { createWriteStream } from 'node:fs';
import { mkdir, mkdtemp, readFile, writeFile, rm } from 'node:fs/promises';
import path from 'node:path';

const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase7-'));
const db=path.join(temp,'phase7-e2e-'+tag), args=path.join(temp,'phase7-'+tag+'.args');
const origin='http://127.0.0.1:5177', api='http://127.0.0.1:18085/api', debug='http://127.0.0.1:19227';
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const clockKey=randomBytes(40).toString('hex');
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp,
  SPRING_PROFILES_ACTIVE:'local,scheduling-e2e',SKILLSWAP_TEST_CLOCK_KEY:clockKey,
  SPRING_DATASOURCE_URL:'jdbc:h2:file:'+db.replaceAll('\\','/')+';MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0',
  SERVER_ADDRESS:'127.0.0.1',SERVER_PORT:'18085',CORS_ALLOWED_ORIGINS:origin,
  JWT_SECRET:randomBytes(40).toString('hex'),API_PROXY_TARGET:'http://127.0.0.1:18085',
  AUTH_REQUESTS_PER_MINUTE:'300',EXCHANGE_REQUESTS_PER_MINUTE:'600'};
const opts={cwd:root,env,windowsHide:true,stdio:'ignore'};
const log=createWriteStream(path.join(temp,'phase7-browser-backend-'+tag+'.log'));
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
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5177','--strictPort'],
  {...opts,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
  ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19227','--user-data-dir='+profile,
   '--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],opts);
let socket;
try {
  await until(async()=>(await fetch(api+'/v1/system/status')).ok,'API startup');
  await until(async()=>(await fetch(origin)).ok,'Vite startup');
  const openapi=await (await fetch(api.replace(/\/api$/,'')+'/v3/api-docs')).json();
  for(const [route,method] of [['/api/sessions','post'],['/api/sessions/{id}','get'],
    ['/api/exchanges/{id}/available-slots','get'],['/api/sessions/{id}/reschedule','patch'],
    ['/api/exchanges/{id}/complete','patch']])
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
    const username='s7_'+label.toLowerCase()+'_'+tag,email=username+'@example.test',password=randomBytes(24).toString('base64url')+'A!1';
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
  await click('Recommended Matches');await wait(has('Fictional B')+' && '+has('Mutual match'),'mutual match');
  const cardB='Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Fictional B"))';
  await click('Send Exchange Request',cardB);await click('Send exchange request');
  await wait(has('Request Pending'),'request sent');
  const exchange=(await apiCall('A','/exchanges/outgoing')).content[0].id;
  await switchUser('B');await click('Exchange Requests');await click('Incoming');await wait(has('PENDING'),'incoming exchange');
  await click('Accept');await wait(has('ACCEPTED'),'accepted exchange');
  await switchUser('A');await go('/exchanges/'+exchange);await wait(has('Exchange sessions'),'exchange detail');
  await click('Schedule Session');await pickSlot();
  await fill({sessionTitle:'Fictional Java session',objectives:'Practice Java fundamentals'});
  await click('Propose session');await wait(has('Fictional Java session'),'proposal created');
  const first=(await apiCall('A','/exchanges/'+exchange+'/sessions')).content[0];
  const slot={localStart:'2030-01-07T10:00:00',offset:'Z',timezone:'UTC',durationMinutes:60,acknowledgeUnknownAvailability:false};
  const proposal={...slot,exchangeId:exchange,teacherId:people.A.id,learnerId:people.B.id,
    skillId:people.A.ids.get('Java'),title:'Fictional conflicting session',objectives:'Practice concepts'};
  const conflict=await apiCall('A','/sessions','POST',proposal,201);
  await apiCall('C','/sessions/'+first.id,'GET',undefined,404);
  await apiCall('C','/sessions/'+first.id+'/cancel','PATCH',null,404);
  await switchUser('C');await go('/sessions/'+first.id);
  await wait('!!document.querySelector("[role=alert]")','private session hidden from unrelated user');
  if(await evaluate(has('Fictional Java session')))throw Error('Private session leaked to unrelated user');
  await switchUser('B');await go('/sessions/'+first.id);await wait(has('Fictional Java session'),'received proposal');
  await click('Confirm');await click('Confirm confirm');await wait(has('CONFIRMED'),'confirmed Java');
  await apiCall('B','/sessions/'+conflict.id+'/confirm','PATCH',{},409);
  await apiCall('B','/sessions/'+first.id+'/complete','PATCH',null,409);
  async function calendar() {
    await go('/sessions/calendar');await wait(has('Session calendar'),'calendar');
    await fill({timezone:'UTC',calendarDate:'2030-01-07'});
    await wait(has('Fictional Java session'),'weekly calendar entry');
    await fill({calendarMode:'month'});await wait(has('Fictional Java session'),'monthly calendar entry');
  }
  await calendar();
  await switchUser('A');await calendar();await go('/sessions/'+first.id);
  await wait(has('Fictional Java session'),'session detail');await click('Reschedule');await pickSlot(2);
  await click('Propose replacement');await wait(has('Proposed replacement'),'replacement pending');
  const pendingTime=await apiCall('A','/sessions/'+first.id);
  if(pendingTime.startsAt!==first.startsAt || !pendingTime.pendingReschedule)throw Error('Original reservation was not retained');
  await apiCall('A','/sessions/'+first.id+'/confirm','PATCH',{},403);
  await switchUser('B');await go('/sessions/'+first.id);await wait(has('Proposed replacement'),'replacement received');
  await click('Confirm');await click('Confirm confirm');await wait(has('CONFIRMED'),'replacement approved');
  const replacement=await apiCall('B','/sessions/'+first.id);
  if(replacement.startsAt===first.startsAt || replacement.rescheduleHistory[0].status!=='ACCEPTED')throw Error('Replacement history missing');
  await switchUser('A');await go('/sessions/'+conflict.id);await wait(has('Fictional conflicting session'),'cancel detail');
  await click('Cancel');await click('Confirm cancel');await wait(has('CANCELLED'),'cancelled conflict');
  // Propose and confirm the reverse direction through the actual UI.
  await go('/exchanges/'+exchange);await wait(has('Exchange sessions'),'exchange sessions');
  await click('Schedule Session');await fill({direction:'requested'});await pickSlot(4);
  await fill({sessionTitle:'Fictional Python session',objectives:'Practice Python fundamentals'});
  await click('Propose session');await wait(has('Fictional Python session'),'reverse proposal');
  const rows=(await apiCall('A','/exchanges/'+exchange+'/sessions')).content;
  const reverse=rows.find(s=>s.title==='Fictional Python session');
  await switchUser('B');await go('/sessions/'+reverse.id);await wait(has('Fictional Python session'),'reverse detail');
  await click('Confirm');await click('Confirm confirm');await wait(has('CONFIRMED'),'reverse confirmed');
  await apiCall('A','/exchanges/'+exchange+'/complete','PATCH',null,409);
  await setClock('2030-01-09T18:00:00Z');
  async function finish(id,title,who,field) {
    await go('/sessions/'+id);await wait(has(title),'completion detail');
    await click('Confirm completion');await click('Confirm completion','document.querySelector("[role=dialog]")');
    await wait('!document.querySelector("[role=dialog]")','completion dialog closed');
    await until(async()=>!!(await apiCall(who,'/sessions/'+id))[field],'participant completion');
  }
  await finish(first.id,'Fictional Java session','B','learnerCompletedAt');
  let one=await apiCall('B','/sessions/'+first.id);
  if(one.status!=='CONFIRMED'||!one.learnerCompletedAt||one.teacherCompletedAt)throw Error('First completion was not independent');
  await switchUser('A');await finish(first.id,'Fictional Java session','A','teacherCompletedAt');
  await finish(reverse.id,'Fictional Python session','A','learnerCompletedAt');
  await switchUser('B');await finish(reverse.id,'Fictional Python session','B','teacherCompletedAt');
  const stats=await apiCall('B','/sessions/statistics');
  if(stats.completed!==2)throw Error('Incorrect completed count '+stats.completed);
  await go('/exchanges/'+exchange);await wait(has('Confirm exchange completion'),'exchange completion eligible');
  await click('Confirm exchange completion');await click('Confirm completion','document.querySelector("[role=dialog]")');
  await wait(has('Completion confirmed'),'B exchange confirmation');
  await switchUser('A');await go('/exchanges/'+exchange);await wait(has('Confirm exchange completion'),'A exchange completion');
  await click('Confirm exchange completion');await click('Confirm completion','document.querySelector("[role=dialog]")');
  await wait('!document.querySelector("[role=dialog]")','exchange completion dialog closed');
  await until(async()=>(await apiCall('A','/exchanges/'+exchange)).status==='COMPLETED','exchange completed');
  const notices=await apiCall('B','/notifications?size=100');
  for(const type of ['SESSION_PROPOSED','SESSION_CONFIRMED','SESSION_RESCHEDULE_PROPOSED','SESSION_RESCHEDULE_CONFIRMED','SESSION_CANCELLED','SESSION_COMPLETED','EXCHANGE_COMPLETED']) {
    // Some events are delivered to A, depending on the actor.
    const a=await apiCall('A','/notifications?size=100');
    if(![...notices.content,...a.content].some(n=>n.type===type))throw Error('Missing notification '+type);
  }
  await apiCall('C','/sessions/'+first.id,'GET',undefined,404);
  const before=await apiCall('A','/sessions/'+first.id);
  backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'backend stop',15000);
  backend=startApi();await until(async()=>(await fetch(api+'/v1/system/status')).ok,'backend restart');
  const after=await apiCall('A','/sessions/'+first.id);
  if(JSON.stringify(before)!==JSON.stringify(after)||after.status!=='COMPLETED')throw Error('Session persistence failed');
  if((await apiCall('A','/exchanges/'+exchange)).status!=='COMPLETED')throw Error('Exchange persistence failed');
  const bad=responses.filter(([p,s])=>s>=400&&!(p==='/api/auth/refresh'&&s===401)
    &&!(p==='/api/sessions/'+first.id&&s===404));
  if(exceptions.length||consoleErrors.length||bad.length||proposalRequests!==2)
    throw Error('Browser verification failed '+JSON.stringify({exceptions,consoleErrors,bad,proposalRequests}));
  console.log('PASS: mutual exchange, shared slots, proposal, confirmation, both calendars, conflict and privacy checks, rescheduling, cancellation, dual completion, exchange completion, notifications and restart persistence.');
  console.log('Browser API responses: '+responses.length+'; runtime exceptions: '+exceptions.length+'; console errors: '+consoleErrors.length);
  console.log('Isolated H2 database: '+db+'.mv.db');
} finally {
  if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
  chrome.kill();vite.kill();backend.kill();await sleep(700);log.end();
  await rm(args,{force:true}).catch(()=>{});
  if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase7-'))
    await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}
