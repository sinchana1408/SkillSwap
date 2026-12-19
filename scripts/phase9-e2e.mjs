import { installBrowserClock, updateBrowserClock } from './browser-test-clock.mjs';
import { auditPage, saveAccessibility } from './phase11-accessibility.mjs';
import { spawn, spawnSync } from 'node:child_process';
import { randomBytes, randomUUID } from 'node:crypto';
import { createWriteStream } from 'node:fs';
import { mkdir, mkdtemp, readFile, writeFile, rm } from 'node:fs/promises';
import path from 'node:path';

const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase9-'));
const db=path.join(temp,'phase9-e2e-'+tag), args=path.join(temp,'phase9-'+tag+'.args');
const origin='http://127.0.0.1:5179', api='http://127.0.0.1:18087/api', debug='http://127.0.0.1:19229';
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const clockKey=randomBytes(40).toString('hex');
const phase11=process.env.SKILLSWAP_PHASE11_MYSQL==='1';
if(phase11 && (!process.env.SPRING_DATASOURCE_URL?.startsWith('jdbc:mysql://127.0.0.1:') || process.env.SKILLSWAP_ISOLATED_E2E!=='1'))
  throw Error('Phase 11 browser verification requires the isolated MySQL instance.');
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp+(phase11?' -Xmx448m':''),
  SPRING_PROFILES_ACTIVE:'local,scheduling-e2e',SKILLSWAP_TEST_CLOCK_KEY:clockKey,
  SPRING_DATASOURCE_URL:phase11?process.env.SPRING_DATASOURCE_URL:'jdbc:h2:file:'+db.replaceAll('\\','/')+';MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0',
  SERVER_ADDRESS:'127.0.0.1',SERVER_PORT:'18087',CORS_ALLOWED_ORIGINS:origin,
  JWT_SECRET:randomBytes(40).toString('hex'),API_PROXY_TARGET:'http://127.0.0.1:18087',
  AUTH_REQUESTS_PER_MINUTE:'300',EXCHANGE_REQUESTS_PER_MINUTE:'600',APP_REMINDERS_POLL_MS:'1000'};
const opts={cwd:root,env,windowsHide:true,stdio:'ignore'};
const log=createWriteStream(path.join(temp,'phase9-browser-backend-'+tag+'.log'));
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
const startupBegan=performance.now();
let backend=startApi();
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js',...(phase11?['preview']:[]),'--host','127.0.0.1','--port','5179','--strictPort'],
  {...opts,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
  ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19229','--user-data-dir='+profile,
   '--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],opts);
let socket;
try {
  await until(async()=>(await fetch(api+'/v1/system/status')).ok,'API startup');
  const startupMs=performance.now()-startupBegan;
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
    const username='s9_'+label.toLowerCase()+'_'+tag,email=username+'@example.test',password=randomBytes(24).toString('base64url')+'A!1';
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
  let seq=0,proposalRequests=0;const pending=new Map(),responses=[],exceptions=[],consoleErrors=[],authDiagnostics=[];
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
    else if(m.method==='Network.requestWillBeSentExtraInfo' && process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
      const headers=Object.fromEntries(Object.entries(m.params.headers).map(([k,v])=>[k.toLowerCase(),String(v)]));
      const cookie=headers.cookie?.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)?.[1];
      const csrf=headers['x-xsrf-token'];
      authDiagnostics.push({requestId:m.params.requestId,hasCookie:!!cookie,hasHeader:!!csrf,matching:!!cookie&&cookie===csrf,
        origin:headers.origin==='null'?'null':headers.origin?'present':'absent'});
    }
    else if(m.method==='Network.responseReceived'){const r=m.params.response;if(r.url.startsWith(origin+'/api/'))responses.push([new URL(r.url).pathname,r.status]);}
  };
  function command(method,params={}){const id=++seq;return new Promise((resolve,reject)=>{pending.set(id,{resolve,reject});socket.send(JSON.stringify({id,method,params}));});}
  async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});
    if(r.exceptionDetails)throw Error('Browser evaluation failed');return r.result.value;}
  async function wait(expr,label) {
    try{return await until(()=>evaluate(expr),label,20000);}
    catch(e){console.error('Browser state · '+await evaluate('document.body.innerText').catch(()=>'<unavailable>'));
      console.error('Recent network · '+JSON.stringify(responses.slice(-15)));
      if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') console.error('CSRF request diagnostics · '+JSON.stringify(authDiagnostics.slice(-12)));
      throw e;}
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
  async function switchAccount(label) {
    await wait('!!document.querySelector("summary[aria-label]")','profile menu');
    await evaluate('document.querySelector("summary[aria-label]").click()');
    await click('Log out');await login(label);
  }
  const shots=path.resolve(process.env.SKILLSWAP_SCREENSHOT_DIR || 'docs/screenshots/phase09');
  await mkdir(shots,{recursive:true});
  async function viewport(width,height=900) {
    await command('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile:false});
    await sleep(250);
  }
  async function shot(name) {
    await evaluate('document.querySelectorAll("button").forEach(b=>{if(b.getAttribute("aria-label")==="Dismiss message")b.click();});true');
    await evaluate('document.fonts.ready.then(()=>true)');
    await sleep(400);
    const result=await command('Page.captureScreenshot',{format:'png',fromSurface:true,captureBeyondViewport:false});
    await writeFile(path.join(shots,name+'.png'),Buffer.from(result.data,'base64'));
  }
  async function visit(route,text) {
    await go(route);
    await wait('location.pathname==='+JSON.stringify(route)+' && '+has(text),route);
  }
  async function theme(value) {
    await wait('!!document.querySelector("select[aria-label=Appearance]")','theme control');
    await evaluate('(()=>{const e=document.querySelector("select[aria-label=Appearance]");Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype,"value").set.call(e,'+
      JSON.stringify(value)+');e.dispatchEvent(new Event("change",{bubbles:true}));return true;})()');
    await wait('document.documentElement.dataset.theme==='+JSON.stringify(value==='system'?'light':value),'theme '+value);
  }
  async function stars(n) {
    await wait('!!document.querySelector("[role=dialog] input[type=radio]")','rating fields');
    await evaluate('(()=>{const d=document.querySelector("[role=dialog]");for(const f of d.querySelectorAll("fieldset")){const r=Array.from(f.querySelectorAll("input[type=radio]")).find(x=>x.value===String('+n+'));if(r)r.click();}return true;})()');
  }
  await command('Page.enable');await installBrowserClock(command);await command('Runtime.enable');await command('Network.enable');await command('Performance.enable');
  if(phase11) {
    await command('Network.setCacheDisabled',{cacheDisabled:true});
    await command('Page.addScriptToEvaluateOnNewDocument',{source:`window.__skillSwapLcp=0; try { new PerformanceObserver(list=>{for(const e of list.getEntries()) window.__skillSwapLcp=e.startTime;}).observe({type:'largest-contentful-paint',buffered:true}); } catch {}`});
  }
  await command('Emulation.setEmulatedMedia',{features:[{name:'prefers-color-scheme',value:'light'}]});
  await viewport(1440);
  await visit('/','Exchange Skills.');await shot('01-landing');
  const perf=await command('Performance.getMetrics');
  const navigation=await evaluate('JSON.stringify(performance.getEntriesByType("navigation").map(x=>({duration:x.duration,domContentLoaded:x.domContentLoadedEventEnd})))');
  if(phase11) {
    const samples=[];
    for(let i=0;i<5;i++) {
      if(i) {await command('Page.navigate',{url:'about:blank'});await visit('/','Exchange Skills.');await sleep(500);}
      samples.push(await evaluate(`(()=>{const n=performance.getEntriesByType('navigation')[0];return {loadMs:n?.loadEventEnd,domContentLoadedMs:n?.domContentLoadedEventEnd,firstContentfulPaintMs:performance.getEntriesByName('first-contentful-paint')[0]?.startTime,largestContentfulPaintMs:window.__skillSwapLcp};})()`));
    }
    const evidence=path.resolve(process.env.SKILLSWAP_EVIDENCE_DIR || 'reports/benchmarks/phase11');
    await mkdir(evidence,{recursive:true});
    await writeFile(path.join(evidence,'browser-performance.json'),JSON.stringify({browser:'Chrome headless',mode:'Vite production preview, cache disabled, local MySQL, 5 navigations',backendTestClasspathStartupMs:startupMs,samples},null,2)+'\n');
    await command('Network.setCacheDisabled',{cacheDisabled:false});
  }
  await visit('/login','Sign in');await shot('02-login');
  await visit('/register','Create an account');await shot('03-registration');
  await click('Show');await wait('document.querySelector("[name=password]").type==="text"','password visibility');
  await click('Hide');
  const demoEmail='s9_ui_'+tag+'@example.test',demoPassword=randomBytes(24).toString('base64url')+'A!1';
  await fill({fullName:'Fictional Browser Learner',username:'s9_ui_'+tag,email:demoEmail,password:demoPassword,confirmPassword:demoPassword});
  await click('Register');await wait('location.pathname==="/login" && '+has('Account created'),'browser registration');
  await fill({email:demoEmail,password:'incorrect'});await click('Sign in');
  await wait(has('Email or password is incorrect.'),'invalid login feedback');
  await fill({password:demoPassword});await click('Sign in');
  await wait('location.pathname==="/dashboard" && '+has('Welcome,'),'browser login');
  await wait('!!document.querySelector("summary[aria-label]")','profile menu');
  await evaluate('document.querySelector("summary[aria-label]").click()');await click('Log out');await login('A');
  await visit('/profile/edit','Edit Profile');
  await fill({displayName:'Fictional A',bio:'Fictional learning profile',languages:'en, kn',timezone:'UTC',preferredLearningMode:'ONLINE'});
  await click('Save profile');await wait('location.pathname==="/profile" && '+has('Fictional A'),'profile saved');await shot('05-profile');
  await visit('/dashboard','Welcome,');await wait(has('Teaching skills'),'dashboard statistics');await sleep(1200);await shot('04-dashboard');
  await visit('/skills/teach','My Teaching Skills');await click('Add skill');
  await wait('!!document.querySelector("[role=dialog]")','skill dialog');
  const spring=people.A.ids.get('Spring Boot');
  await wait('Array.from(document.querySelectorAll("[name=skillId] option")).some(o=>o.value===String('+spring+'))','skill catalog');
  await fill({skillId:String(spring),currentProficiency:'INTERMEDIATE',experienceDescription:'Fictional project practice',yearsExperience:'2'});
  await click('Save skill');await wait('!document.querySelector("[role=dialog]") && '+has('Spring Boot'),'skill saved');
  await wait(has('Skill added.'),'success notification');await shot('06-skill-management');
  const springCard='Array.from(document.querySelectorAll("li")).find(e=>e.innerText.includes("Spring Boot"))';
  await click('Edit',springCard);await fill({currentProficiency:'ADVANCED'});await click('Save skill');
  await wait('!document.querySelector("[role=dialog]")','skill edited');
  await click('Delete',springCard);await click('Confirm','document.querySelector("[role=dialog]")');
  await wait('!document.querySelector("[role=dialog]") && !'+has('Spring Boot'),'skill removed');
  await visit('/skills/learn','My Learning Skills');await click('Add skill');
  const sql=people.A.ids.get('SQL');
  await wait('Array.from(document.querySelectorAll("[name=skillId] option")).some(o=>o.value===String('+sql+'))','SQL catalog');
  await fill({skillId:String(sql),currentProficiency:'BEGINNER',desiredProficiency:'INTERMEDIATE',learningObjective:'Practice queries'});
  await click('Save skill');await wait('!document.querySelector("[role=dialog]") && '+has('SQL'),'learning skill saved');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') await shot('18-learning-skills');
  await visit('/availability','Availability Settings');await click('Add availability');
  await fill({dayOfWeek:'FRIDAY',startTime:'09:00',endTime:'10:00'});await click('Save availability');
  await wait('!document.querySelector("[role=dialog]") && '+has('09:00'),'availability saved');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') await shot('19-availability');
  await visit('/skills','Discover Skills');await fill({skillSearch:'Java'});await wait(has('Java'),'catalog search');await sleep(700);await shot('07-skill-discovery');
  await visit('/discover','User Discovery');await fill({teachingSkill:'Python'});await wait(has('Fictional B'),'discovery filter');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') await shot('20-user-discovery');
  await command('Network.emulateNetworkConditions',{offline:true,latency:0,downloadThroughput:0,uploadThroughput:0});
  await fill({q:'Fictional'});await wait(has('Unable to reach the server'),'network error state');
  await command('Network.emulateNetworkConditions',{offline:false,latency:0,downloadThroughput:-1,uploadThroughput:-1});
  await click('Try again');await wait(has('Fictional B'),'retry discovery');
  await visit('/matches','Recommended Matches');await wait(has('Fictional B'),'recommendation');await sleep(500);await shot('08-recommended-matches');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
    await evaluate('Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Fictional B")).querySelector("details summary").click()');
    await wait(has('Weighted components sum'),'match score explanation');
  }
  await evaluate('Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Fictional B")).querySelector("summary").click()');
  await click('Send Exchange Request','Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Fictional B"))');
  await click('Send exchange request');await wait(has('Request Pending'),'exchange sent');
  const exchange=(await apiCall('A','/exchanges/outgoing')).content[0].id;
  await switchAccount('B');await visit('/exchanges/incoming','Incoming');
  await wait(has('Fictional A'),'incoming request');await shot('09-exchange-requests');await click('Accept');
  await until(async()=>(await apiCall('B','/exchanges/'+exchange)).status==='ACCEPTED','exchange accepted');
  await visit('/exchanges/'+exchange,'Exchange details');await click('Schedule Session');
  await fill({sessionTitle:'Fictional Java lesson',objectives:'Practice Java fundamentals',timezone:'UTC'});
  await wait('document.querySelector("[name=slot]")?.options.length > 1','shared slots');
  await fill({slot:await evaluate('document.querySelector("[name=slot]").options[1].value')});
  await click('Propose session');await wait('!document.querySelector("[role=dialog]")','session proposed');
  const session=(await apiCall('B','/exchanges/'+exchange+'/sessions')).content[0];
  await switchAccount('A');await visit('/sessions/'+session.id,'Fictional Java lesson');
  await click('Confirm');await click('Confirm confirm');await wait(has('CONFIRMED'),'session confirmed');
  await shot('11-session-details');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
    const collision=await people.B.call('/sessions','POST',{exchangeId:exchange,teacherId:people.A.id,learnerId:people.B.id,
      skillId:people.A.ids.get('Java'),title:'Fictional conflict check',objectives:'Practice fundamentals',
      localStart:new Date(session.startsAt).toISOString().slice(0,19),offset:'Z',timezone:'UTC',
      durationMinutes:session.durationMinutes,acknowledgeUnknownAvailability:true},people.B.token);
    if(collision.status!==409)throw Error('Overlapping session was not rejected: '+collision.status);
    await visit('/sessions/'+session.id,'Fictional Java lesson');await click('Reschedule');
    await wait('document.querySelector("[name=slot]")?.options.length > 2','replacement slots');
    await fill({slot:await evaluate('document.querySelector("[name=slot]").options[2].value')});
    await click('Propose replacement');await wait('!document.querySelector("[role=dialog]")','replacement proposed');
    await switchAccount('B');await visit('/sessions/'+session.id,'Fictional Java lesson');
    await click('Confirm');await click('Confirm confirm');await wait(has('CONFIRMED'),'replacement confirmed');
    const replacement=await apiCall('B','/sessions/'+session.id);
    if(!replacement.rescheduleHistory?.length)throw Error('Rescheduling history missing.');
    await switchAccount('A');
  }
  await visit('/sessions/calendar','Session calendar');await fill({timezone:'UTC',calendarDate:'2030-01-07'});
  await wait(has('Fictional Java lesson'),'calendar session');await sleep(500);await shot('10-learning-calendar');
  await fill({calendarMode:'month'});await wait(has('Fictional Java lesson'),'monthly calendar');
  await fill({calendarMode:'list'});await wait(has('Fictional Java lesson'),'list calendar');
  await setClock('2030-01-07T13:01:00Z');
  async function complete() {
    await visit('/sessions/'+session.id,'Fictional Java lesson');await click('Confirm completion');
    await click('Confirm completion','document.querySelector("[role=dialog]")');
    await wait('!document.querySelector("[role=dialog]")','completion');
  }
  await complete();await switchAccount('B');await complete();
  await until(async()=>(await apiCall('A','/sessions/'+session.id)).status==='COMPLETED','dual completion');
  await visit('/sessions/'+session.id,'Rate session');await click('Rate session');await stars(5);await click('Submit review');
  await wait('!document.querySelector("[role=dialog]")','review submitted');
  await switchAccount('A');await visit('/sessions/'+session.id,'Rate session');await click('Rate session');await stars(4);await click('Submit review');
  await wait('!document.querySelector("[role=dialog]")','second review');
  if((await apiCall('A','/users/'+people.B.id+'/rating-summary')).averageOverall!==4)throw Error('Rating aggregate mismatch');
  await visit('/reviews','My reviews');await click('Received');await wait(has('Fictional B'),'received review');await sleep(500);await shot('12-reviews');
  await visit('/notifications','Notifications');await wait(has('Mark all read'),'notification controls');await sleep(500);await shot('13-notifications');
  await click('Mark all read');await until(async()=>(await apiCall('A','/notifications/unread-count')).count===0,'read notifications');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
    await visit('/notifications/preferences','Notification preferences');
    await wait('!!document.querySelector("main input[type=checkbox]")','preference controls');
    await evaluate('document.querySelector("main input[type=checkbox]").click();true');
    await click('Save preferences');await wait(has('Preferences saved.'),'preferences saved');
  }
  await visit('/settings','Settings');await sleep(500);await shot('14-settings');
  await visit('/users/'+people.B.id,'Fictional B');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
    const profile=await apiCall('A','/users/'+people.B.id);
    if(['email','passwordHash','refreshToken','availability','weeklyAvailability','timezone'].some(k=>k in profile) ||
      JSON.stringify(profile).includes(people.B.email)) throw Error('Private profile data exposed.');
    await shot('21-public-profile');
  }
  await click('Report user');
  await fill({reportReason:'SPAM'});await click('Submit report');await wait(has('confidential report'),'report saved');await click('Done');
  await click('Block user');await click('Confirm block');await wait('location.pathname==="/discover"','blocked');
  const blocked=await people.A.call('/matches/'+people.B.id,'GET',undefined,people.A.token);
  if(blocked.status!==404)throw Error('Blocked match accessible');
  await visit('/dashboard','Welcome,');await theme('dark');await sleep(500);await shot('15-dark-theme');
  await go('/dashboard');await wait('location.pathname==="/dashboard" && document.documentElement.dataset.theme==="dark" && '+has('Welcome,'),'theme persisted');
  await theme('system');
  await command('Emulation.setEmulatedMedia',{features:[{name:'prefers-color-scheme',value:'dark'}]});
  await wait('document.documentElement.dataset.theme==="dark"','system dark');
  await command('Emulation.setEmulatedMedia',{features:[{name:'prefers-color-scheme',value:'light'}]});
  await wait('document.documentElement.dataset.theme==="light"','system light');await theme('light');
  if(phase11) {
    const accessibility=[];
    for(const appearance of ['light','dark']) {
      await theme(appearance);
      for(const [route,title] of [['/dashboard','Welcome,'],['/profile','My Profile'],['/skills/teach','My Teaching Skills'],
          ['/sessions/calendar','Session calendar'],['/notifications','Notifications'],['/matches','Recommended Matches']]) {
        await evaluate('history.pushState({},"",'+JSON.stringify(route)+');window.dispatchEvent(new PopStateEvent("popstate"));true');
        await wait(has(title)+' && !document.querySelector("[aria-label=Loading]")','accessibility '+route);
        await sleep(300);await auditPage(evaluate,route+' '+appearance,accessibility);
      }
    }
    await saveAccessibility(accessibility,'user');
    await theme('light');await visit('/dashboard','Welcome,');
  }
  const responsive=[];
  for(const width of [320,375,768,1024,1440,1920]) {
    await viewport(width);await wait(has('Welcome,'),'dashboard '+width);
    const dimensions=JSON.parse(await evaluate('JSON.stringify({width:innerWidth,client:document.documentElement.clientWidth,scroll:document.documentElement.scrollWidth})'));
    if(dimensions.scroll>dimensions.client+1)throw Error('Horizontal overflow '+JSON.stringify(dimensions));
    responsive.push(dimensions);
    if(width===375) {
      await shot('16-mobile-dashboard');await wait('!!document.querySelector("button[aria-expanded]")','mobile navigation');
      await evaluate('document.querySelector("button[aria-expanded]").click()');await wait('!!document.querySelector("[role=dialog]")','navigation dialog');
      await command('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape'});await command('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape'});
      await wait('!document.querySelector("[role=dialog]")','escape closes navigation');
    }
  }
  let layoutChecks=0;
  const layouts=['/','/login','/register','/profile','/profile/edit','/skills/teach','/skills/learn','/skills',
    '/discover','/matches','/exchanges','/exchanges/'+exchange,'/sessions/calendar','/sessions/'+session.id,
    '/reviews','/notifications','/settings','/availability','/users/'+people.C.id];
  for(const width of [320,375,768,1024,1440,1920]) {
    await viewport(width);
    const routes=width===320 || width===768 || width===1024 ? layouts : ['/','/profile','/skills','/sessions/calendar'];
    for(const route of routes) {
      await evaluate('history.pushState({}, "", '+JSON.stringify(route)+');window.dispatchEvent(new PopStateEvent("popstate"));true');
      await wait('location.pathname==='+JSON.stringify(route)+' && !!document.querySelector("main h1") && !document.querySelector("[aria-label=Loading]")','layout '+route);
      await sleep(300);
      const sizes=JSON.parse(await evaluate('JSON.stringify({client:document.documentElement.clientWidth,scroll:document.documentElement.scrollWidth})'));
      if(sizes.scroll>sizes.client+1)throw Error('Layout overflow '+width+' '+route+' '+JSON.stringify(sizes));
      layoutChecks++;
    }
  }
  console.log('Responsive page/width combinations checked: '+layoutChecks);
  await viewport(1440);await visit('/skills/teach','My Teaching Skills');await click('Add skill');
  await wait('!!document.querySelector("[role=dialog]") && !!document.activeElement.closest("[role=dialog]")','modal focus');
  await command('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape'});await command('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape'});
  await wait('!document.querySelector("[role=dialog]")','keyboard dismissal');
  await visit('/not-a-route','Page not found');
  await visit('/dashboard','Welcome,');
  await evaluate('document.querySelector("summary[aria-label]").click()');await click('Log out');
  await wait('location.pathname==="/login"','logout');await go('/dashboard');await wait('location.pathname==="/login"','protected route');
  await login('A');await command('Page.navigate',{url:origin+'/dashboard'});
  await wait('location.pathname==="/dashboard" && '+has('Welcome,'),'session restoration');
  await command('Page.navigate',{url:'about:blank'});backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'backend stop',15000);
  backend=startApi();await until(async()=>(await fetch(api+'/v1/system/status')).ok,'backend restart');
  await visit('/dashboard','Welcome,');
  if((await apiCall('A','/users/me')).displayName!=='Fictional A' || (await apiCall('A','/users/'+people.B.id+'/rating-summary').catch(()=>null))!==null)
    throw Error('Persistence or blocking check failed');
  if(process.env.SKILLSWAP_PHASE12_BROWSER==='1') await shot('17-after-restart');
  if(process.env.SKILLSWAP_PHASE13_BROWSER==='1') {
    await visit('/settings/password','Change password');
    const nextPassword=randomBytes(24).toString('base64url')+'A!1';
    await fill({currentPassword:people.A.password,newPassword:nextPassword,confirmPassword:nextPassword});
    await click('Change password');await wait('location.pathname==="/login"','password change logout');
    people.A.password=nextPassword;await login('A');
    await wait('location.pathname==="/dashboard" && '+has('Welcome,'),'login after password change');
  }
  const bad=responses.filter(([p,s])=>s>=400 && !((p==='/api/auth/refresh'||p==='/api/auth/login')&&s===401));
  if(exceptions.length||consoleErrors.length||bad.length)throw Error('Browser errors '+JSON.stringify({exceptions,consoleErrors,bad}));
  console.log('PASS: Phase 9 browser workflows, '+(process.env.SKILLSWAP_PHASE12_BROWSER==='1'?17:16)+' screenshots, themes, keyboard, responsive widths, restart and authorization.');
  console.log('Browser API responses: '+responses.length+'; runtime exceptions: '+exceptions.length+'; console errors: '+consoleErrors.length);
  console.log('Responsive widths: '+JSON.stringify(responsive));
  console.log('Landing navigation timing (ms): '+navigation);
  console.log('Chrome metrics: '+JSON.stringify(perf.metrics.filter(m=>['JSHeapUsedSize','Nodes','TaskDuration'].includes(m.name))));
} finally {
  if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
  chrome.kill();vite.kill();backend.kill();await sleep(700);log.end();
  await rm(args,{force:true}).catch(()=>{});
  if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase9-'))
    await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}
