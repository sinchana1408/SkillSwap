import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { createWriteStream } from 'node:fs';
import { mkdir, mkdtemp, rm } from 'node:fs/promises';
import path from 'node:path';

const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase6-'));
const db=path.join(temp,'phase6-e2e-'+tag), origin='http://127.0.0.1:5176', api='http://127.0.0.1:18084/api';
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp,SPRING_PROFILES_ACTIVE:'local',
 SPRING_DATASOURCE_URL:'jdbc:h2:file:'+db.replaceAll('\\','/')+';MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0',
 SERVER_PORT:'18084',CORS_ALLOWED_ORIGINS:origin,JWT_SECRET:randomBytes(40).toString('hex'),API_PROXY_TARGET:'http://127.0.0.1:18084'};
const opts={cwd:root,env,windowsHide:true,stdio:'ignore'};
const log=createWriteStream(path.join(temp,'phase6-browser-backend.log'),{flags:'w'});
function startApi(){
 const child=spawn(java,['-jar',path.join(root,'backend/target/skillswap-backend-0.1.0.jar')],{...opts,stdio:['ignore','pipe','pipe']});
 child.stdout.pipe(log,{end:false});child.stderr.pipe(log,{end:false});return child;
}
let backend=startApi();
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5176','--strictPort'],{...opts,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
 ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19226','--user-data-dir='+profile,'--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],opts);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function until(fn,label,timeout=90000){const end=Date.now()+timeout;let last;while(Date.now()<end){try{const v=await fn();if(v)return v;}catch(e){last=e;}await sleep(150);}throw Error('Timed out '+label+(last?' '+last.message:''));}
let socket;
try {
 await until(async()=>(await fetch(api+'/v1/system/status')).ok,'API startup');
 await until(async()=>(await fetch(origin)).ok,'Vite startup');
 // Setup uses real APIs and randomly generated credentials in memory only.
 const people={};
 async function create(label) {
  const cookies=new Map();
  async function call(route,method='GET',body,token) {
   const headers={};if(cookies.size)headers.Cookie=[...cookies].map(([k,v])=>k+'='+v).join('; ');
   if(cookies.has('XSRF-TOKEN'))headers['X-XSRF-TOKEN']=cookies.get('XSRF-TOKEN');
   if(body!==undefined)headers['Content-Type']='application/json';
   if(token)headers.Authorization='Bearer '+token;
   const r=await fetch(api+route,{method,headers,body:body===undefined?undefined:JSON.stringify(body)});
   for(const cookie of r.headers.getSetCookie()){const pair=cookie.split(';',1)[0],i=pair.indexOf('=');if(i>0)cookies.set(pair.slice(0,i),pair.slice(i+1));}
   if(!r.ok)throw Error(route+' HTTP '+r.status);
   return r.status===204?null:await r.json();
  }
  await call('/auth/csrf');
  const username='m6_'+label.toLowerCase()+'_'+tag,email=username+'@example.test',password=randomBytes(24).toString('base64url')+'A!1';
  await call('/auth/register','POST',{fullName:'Fictional '+label,username,email,password,confirmPassword:password});
  const session=await call('/auth/login','POST',{email,password});
  const token=session.accessToken, catalog=await call('/skills?size=100','GET',undefined,token);
  const ids=new Map(catalog.content.map(s=>[s.name,s.id]));
  people[label]={email,password,id:session.user.id,call,token,ids};
 }


 for(const label of ['A','B','C','D']) await create(label);
 async function skill(label,name,type) {
  const p=people[label]; return p.call('/users/me/skills','POST',{skillId:p.ids.get(name),type,
   currentProficiency:type==='TEACH'?'ADVANCED':'BEGINNER',
   ...(type==='TEACH'?{experienceDescription:'Fictional experience'}:{desiredProficiency:'INTERMEDIATE',learningObjective:'Fictional objective'})},p.token);
 }
 await skill('A','Java','TEACH'); await skill('A','Python','LEARN');
 await skill('B','Python','TEACH'); await skill('B','Java','LEARN');
 await skill('C','Python','TEACH'); await skill('C','Graphic Design','LEARN');
 await skill('D','Music','TEACH'); await skill('D','Photography','LEARN');
 const input={receiverId:people.B.id,offeredSkillId:people.A.ids.get('Java'),requestedSkillId:people.A.ids.get('Python')};
 async function raw(label,route,method='GET',body) {
  const p=people[label], headers={Authorization:'Bearer '+p.token};
  const csrf=await fetch(api+'/auth/csrf');
  const cookie=csrf.headers.getSetCookie().find(c=>c.startsWith('XSRF-TOKEN='))?.split(';')[0];
  if(cookie){headers.Cookie=cookie;headers['X-XSRF-TOKEN']=cookie.slice('XSRF-TOKEN='.length);}
  if(body!==undefined)headers['Content-Type']='application/json';
  return fetch(api+route,{method,headers,body:body===undefined?undefined:JSON.stringify(body)});
 }
 async function expect(label,route,method,body,status) {
  const r=await raw(label,route,method,body); if(r.status!==status)throw Error(route+' expected '+status+' got '+r.status);
  return r.status===204?null:r.json();
 }
 const pages=await until(async()=>{const r=await fetch('http://127.0.0.1:19226/json/list');return r.ok&&await r.json();},'Chrome');
 socket=new WebSocket(pages.find(p=>p.type==='page').webSocketDebuggerUrl);
 await new Promise((a,b)=>{socket.onopen=a;socket.onerror=b;});
 let seq=0;const pending=new Map(),responses=[],exceptions=[],consoleErrors=[];
 socket.onmessage=({data})=>{
  const m=JSON.parse(data);
  if(m.id){const p=pending.get(m.id);if(!p)return;pending.delete(m.id);m.error?p.reject(Error(m.error.message)):p.resolve(m.result);}
  else if(m.method==='Runtime.exceptionThrown')exceptions.push(m.params.exceptionDetails.text);
  else if(m.method==='Runtime.consoleAPICalled'&&m.params.type==='error')consoleErrors.push(m.params.args.map(x=>x.value||x.description).join(' '));
  else if(m.method==='Network.responseReceived'){const r=m.params.response;if(r.url.startsWith(origin+'/api/'))responses.push([new URL(r.url).pathname,r.status]);}
 };
 function command(method,params={}){const id=++seq;return new Promise((resolve,reject)=>{pending.set(id,{resolve,reject});socket.send(JSON.stringify({id,method,params}));});}
 async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error('Browser evaluation failed');return r.result.value;}
 const wait=async(expr,label)=>{
  try{return await until(()=>evaluate(expr),label,20000);}
  catch(e){
   const state=await evaluate('document.body.innerText').catch(()=>'<unavailable>');
   const apiState=await evaluate('(async()=>{const {api}=await import("/src/api/client.js");const a=(await api.get("/exchanges/active")).data;return JSON.stringify({active:a,stats:(await api.get("/exchanges/statistics")).data});})()').catch(()=>'<unavailable>');
   console.error('Wait failed: '+label+'; page: '+state+'; API: '+apiState+'; network: '+JSON.stringify(responses.slice(-15)));
   throw e;
  }
 };
 const has=t=>'document.body.innerText.includes('+JSON.stringify(t)+')';
 const articleHas=t=>'Array.from(document.querySelectorAll("article")).some(e=>e.innerText.includes('+JSON.stringify(t)+'))';
 async function click(t,within='document'){
  const find='Array.from('+within+'.querySelectorAll("a,button")).find(e=>e.textContent.trim()==='+JSON.stringify(t)+')';
  await wait('!!('+find+')','button '+t);await evaluate('('+find+').click()');
 }
 async function fill(values){
  const expr='(()=>{const v='+JSON.stringify(values)+';for(const [n,x] of Object.entries(v)){const e=document.querySelector("[name="+CSS.escape(n)+"]");if(!e)return false;const p=e instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;Object.getOwnPropertyDescriptor(p,"value").set.call(e,x);e.dispatchEvent(new Event("input",{bubbles:true}));e.dispatchEvent(new Event("change",{bubbles:true}));}return true;})()';
  await wait(expr,'fill '+Object.keys(values));
 }
 async function login(label){
  await wait('location.pathname==="/login"','login page');
  await fill({email:people[label].email,password:people[label].password});await click('Sign in');
  await wait('location.pathname==="/dashboard"','login '+label);
 }
 await command('Page.enable');await command('Runtime.enable');await command('Network.enable');
 await command('Page.navigate',{url:origin+'/login'});await login('A');
 await click('Matches');await wait(has('Fictional B')+' && '+has('Mutual skill compatibility'),'recommendations');
 const cardB='Array.from(document.querySelectorAll("article")).find(e=>e.innerText.includes("Fictional B"))';
 await click('View profile',cardB);
 await wait('location.pathname.startsWith("/users/") && document.querySelector("h1")?.innerText==="Fictional B"','public profile');
 await click('My Profile');await wait(has('Profile completion'),'own profile');
 await click('Matches');await wait(articleHas('Fictional B'),'return to matches');
 await click('Send Exchange Request',cardB);
 await fill({introduction:'Fictional exchange introduction'});await click('Send exchange request');
 await wait(has('Request Pending'),'pending status');
 await click('Exchanges');await click('Outgoing');
 await wait(articleHas('Fictional B')+' && '+articleHas('PENDING'),'outgoing request');
 let list=await expect('A','/exchanges/outgoing','GET',undefined,200);
 const id=list.content[0].id;
 await expect('A','/exchanges','POST',input,409);
 await expect('B','/exchanges','POST',{receiverId:people.A.id,offeredSkillId:input.requestedSkillId,requestedSkillId:input.offeredSkillId},409);
 await expect('D','/exchanges/'+id,'GET',undefined,404);
 await expect('A','/exchanges','POST',{receiverId:people.C.id,offeredSkillId:input.offeredSkillId,requestedSkillId:input.requestedSkillId},400);
 await click('Log out');await login('B');
 await wait(has('Incoming pending'),'dashboard stats');
 const notices=await expect('B','/notifications','GET',undefined,200);
 if(!notices.content.some(n=>n.exchangeId===id&&n.type==='EXCHANGE_RECEIVED'))throw Error('Missing persistent notification');
 await click('Incoming pending');await wait(articleHas('Fictional A')+' && '+articleHas('PENDING'),'incoming');
 await click('Accept');await wait(articleHas('ACCEPTED'),'accepted');
 await click('Dashboard');await wait(has('Recent exchange activity')+' && '+has('Active exchanges'),'updated dashboard');
 await click('Active exchanges');await wait(articleHas('Fictional A')+' && '+articleHas('ACCEPTED'),'active');
 let aStats=await expect('A','/exchanges/statistics','GET',undefined,200);
 let bStats=await expect('B','/exchanges/statistics','GET',undefined,200);
 if(aStats.active!==1||bStats.active!==1||bStats.incomingPending!==0)throw Error('Incorrect accepted statistics');
 await expect('B','/exchanges/'+id+'/accept','PATCH',undefined,409);
 await click('Cancel exchange');await fill({reason:'Fictional cancellation'});
 await click('Confirm cancel');await wait(has('No requests found'),'accepted cancellation');
 const second=await expect('A','/exchanges','POST',input,201);
 await click('Incoming');await wait(articleHas('Fictional A')+' && '+articleHas('PENDING'),'second incoming');
 await click('Reject');await click('Confirm reject');await wait(articleHas('REJECTED'),'rejected');
 const third=await expect('A','/exchanges','POST',input,201);
 await click('Log out');await login('A');await click('Exchanges');await click('Outgoing');
 await wait(articleHas('PENDING'),'third outgoing');await click('Cancel request');await click('Confirm cancel');
 await wait('!document.querySelector("[role=dialog]") && '+articleHas('CANCELLED'),'pending cancellation');
 await expect('A','/exchanges/'+third.id+'/accept','PATCH',undefined,409);
 await expect('D','/exchanges/'+id+'/cancel','PATCH',undefined,404);
 await click('History');await wait(has('REJECTED')+' && '+has('CANCELLED'),'history');
 const before=await expect('A','/exchanges/'+id,'GET',undefined,200);
 await sleep(1200);backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'backend stop',15000);
 backend=startApi();await until(async()=>(await fetch(api+'/v1/system/status')).ok,'backend restart');
 const after=await expect('A','/exchanges/'+id,'GET',undefined,200);
 if(JSON.stringify(before)!==JSON.stringify(after)||after.status!=='CANCELLED')throw Error('Exchange did not persist');
 await command('Page.navigate',{url:origin+'/exchanges/'+second.id});await wait(has('REJECTED'),'restored detail');
 const bad=responses.filter(([p,s])=>s>=400&&!(p==='/api/auth/refresh'&&s===401));
 if(exceptions.length||consoleErrors.length||bad.length)throw Error('Browser errors '+JSON.stringify({exceptions,consoleErrors,bad}));
 console.log('PASS: A/B browser login, mutual request, outgoing/incoming, notification, acceptance, statistics, rejection, cancellation, authorization, duplicates and restart persistence.');
 console.log('Network API responses: '+JSON.stringify(responses));
 console.log('Runtime exceptions: '+exceptions.length+'; console errors: '+JSON.stringify(consoleErrors));
 console.log('Persistent isolated H2 database: '+db+'.mv.db');
}finally{
 if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
 chrome.kill();vite.kill();backend.kill();await sleep(700);log.end();
 if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase6-'))
  await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}

