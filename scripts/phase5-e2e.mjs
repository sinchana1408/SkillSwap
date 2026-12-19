import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { createWriteStream } from 'node:fs';
import { mkdir, mkdtemp, rm } from 'node:fs/promises';
import path from 'node:path';

const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase5-'));
const db=path.join(temp,'phase5-e2e-'+tag), origin='http://127.0.0.1:5175', api='http://127.0.0.1:18083/api';
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp,SPRING_PROFILES_ACTIVE:'local',
 SPRING_DATASOURCE_URL:'jdbc:h2:file:'+db.replaceAll('\\','/')+';MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0',
 SERVER_PORT:'18083',CORS_ALLOWED_ORIGINS:origin,JWT_SECRET:randomBytes(40).toString('hex'),API_PROXY_TARGET:'http://127.0.0.1:18083'};
const opts={cwd:root,env,windowsHide:true,stdio:'ignore'};
const log=createWriteStream(path.join(temp,'phase5-browser-backend.log'),{flags:'w'});
function startApi(){
 const child=spawn(java,['-jar',path.join(root,'backend/target/skillswap-backend-0.1.0.jar')],{...opts,stdio:['ignore','pipe','pipe']});
 child.stdout.pipe(log,{end:false});child.stderr.pipe(log,{end:false});return child;
}
let backend=startApi();
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5175','--strictPort'],{...opts,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
 ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19225','--user-data-dir='+profile,'--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],opts);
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
  const username='m5_'+label.toLowerCase()+'_'+tag,email=username+'@example.test',password=randomBytes(24).toString('base64url')+'A!1';
  await call('/auth/register','POST',{fullName:'Fictional '+label,username,email,password,confirmPassword:password});
  const session=await call('/auth/login','POST',{email,password});
  const token=session.accessToken, catalog=await call('/skills?size=100','GET',undefined,token);
  const ids=new Map(catalog.content.map(s=>[s.name,s.id]));
  people[label]={email,password,id:session.user.id,call,token,ids};
 }
 for(const label of ['A','B','C','D'])await create(label);
 async function skill(label,name,type) {
  const p=people[label],skillId=p.ids.get(name);if(!skillId)throw Error('Missing catalog skill '+name);
  const body={skillId,type,currentProficiency:type==='TEACH'?'ADVANCED':'BEGINNER',
   ...(type==='TEACH'?{experienceDescription:'Fictional teaching experience'}:{desiredProficiency:'INTERMEDIATE',learningObjective:'Fictional learning objective'})};
  return p.call('/users/me/skills','POST',body,p.token);
 }
 async function slot(label,start,end) {
  const p=people[label];return p.call('/users/me/availability','POST',{dayOfWeek:'MONDAY',startTime:start,endTime:end},p.token);
 }
 await skill('A','Java','TEACH');await skill('A','Spring Boot','TEACH');await skill('A','Python','LEARN');
 await skill('B','Python','TEACH');await skill('B','Machine Learning','TEACH');await skill('B','Java','LEARN');
 await skill('C','Python','TEACH');await skill('C','Graphic Design','LEARN');
 await skill('D','Music','TEACH');await skill('D','Photography','LEARN');
 const slotA=await slot('A','09:00','11:00');await slot('B','10:00','12:00');
 const pages=await until(async()=>{const r=await fetch('http://127.0.0.1:19225/json/list');return r.ok&&await r.json();},'Chrome');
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
 const wait=(expr,label)=>until(()=>evaluate(expr),label);
 const has=t=>'document.body.innerText.includes('+JSON.stringify(t)+')';
 async function click(t){
  const find='Array.from(document.querySelectorAll("a,button")).find(e=>e.textContent.trim()==='+JSON.stringify(t)+')';
  await wait('!!('+find+')','button '+t);await evaluate('('+find+').click()');
 }
 async function fill(values) {
  const expr='(()=>{const v='+JSON.stringify(values)+';for(const [n,x] of Object.entries(v)){const e=document.querySelector("[name="+CSS.escape(n)+"]");if(!e)return false;const p=e instanceof HTMLSelectElement?HTMLSelectElement.prototype:e instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;Object.getOwnPropertyDescriptor(p,"value").set.call(e,x);e.dispatchEvent(new Event("input",{bubbles:true}));e.dispatchEvent(new Event("change",{bubbles:true}));}return true;})()';
  await wait(expr,'fill '+Object.keys(values));
 }
 async function browserMatches(){return evaluate('(async()=>{const {api}=await import("/src/api/client.js");return (await api.get("/matches?size=20")).data;})()');}
 await command('Page.enable');await command('Runtime.enable');await command('Network.enable');
 await command('Page.navigate',{url:origin+'/login'});await fill({email:people.A.email,password:people.A.password});
 await click('Sign in');await wait('location.pathname==="/dashboard"','login A');
 await wait(has('Recommended Matches'),'dashboard preview');await click('View all matches');
 await wait(has('Fictional B')+' && '+has('Fictional C'),'recommendation cards');
 let data=await browserMatches(), rows=data.content;
 if(rows.length!==2||rows[0].userId!==people.B.id||rows[0].matchType!=='MUTUAL_MATCH'||
    rows[1].userId!==people.C.id||rows[1].matchType!=='ONE_WAY_MATCH'||
    rows.some(r=>r.userId===people.A.id||r.userId===people.D.id))throw Error('Incorrect ranking or exclusions');
 const b=rows[0], w=b.breakdown.weights, x=b.breakdown;
 const calculated=100*(w.forward*x.forward+w.reverse*x.reverse+w.availability*x.availability+w.proficiency*x.proficiency+w.quality*x.quality);
 if(Math.abs(Number(b.score)-calculated)>.0051||Number(b.score)!==88.33||Math.abs(x.availability-1/3)>1e-8)throw Error('Incorrect score');
 if(['email','timezone','passwordHash','refreshToken','availability'].some(k=>k in b)||'timezone' in b.commonAvailability)throw Error('Private fields exposed');
 await evaluate('Array.from(document.querySelectorAll("article")).find(e=>e.textContent.includes("Fictional B")).querySelector("summary").click()');
 await wait(has('Score breakdown'),'breakdown');
 await fill({matchType:'MUTUAL_MATCH',minScore:'80'});
 await wait('document.querySelectorAll("article").length===1 && '+has('Fictional B'),'filter');
 await evaluate('Array.from(document.querySelectorAll("article")).find(e=>e.textContent.includes("Fictional B")).querySelector("a").click()');
 await wait('location.pathname.startsWith("/users/") && '+has('Fictional B'),'public profile');
 await click('Learning Skills');await wait(has('Python'),'A learning skill');
 await evaluate('window.confirm=()=>true;Array.from(document.querySelectorAll("li")).find(e=>e.textContent.includes("Python")).querySelectorAll("button")[1].click()');
 await wait('!document.body.innerText.includes("Python")','remove learning skill');
 data=await browserMatches();
 if(data.content.length!==1||data.content[0].matchType!=='ONE_WAY_MATCH'||data.content[0].userId!==people.B.id)throw Error('Skill update did not change recommendations');
 await evaluate('(async()=>{const {api}=await import("/src/api/client.js");await api.post("/users/me/skills",'+JSON.stringify({skillId:people.A.ids.get('Python'),type:'LEARN',currentProficiency:'BEGINNER',desiredProficiency:'INTERMEDIATE',learningObjective:'Fictional learning objective'})+');})()');
 await click('Availability');await wait(has('MONDAY'),'availability');
 await evaluate('Array.from(document.querySelectorAll("li")).find(e=>e.textContent.includes("MONDAY")).querySelector("button").click()');
 await fill({startTime:'10:00',endTime:'11:00'});await click('Save availability');
 await wait('!document.querySelector("[role=dialog]")','availability updated');
 data=await browserMatches();
 if(Math.abs(data.content[0].breakdown.availability-.5)>1e-8||Number(data.content[0].score)!==90)throw Error('Availability update did not change score');
 await sleep(1200);backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'backend stop',15000);backend=startApi();
 await until(async()=>(await fetch(api+'/v1/system/status')).ok,'backend restart');
 await command('Page.navigate',{url:origin+'/matches'});await wait(has('Fictional B'),'restored recommendations');
 const restored=await browserMatches();
 if(JSON.stringify(restored)!==JSON.stringify(data)){console.error('Before/after scores: '+JSON.stringify([data.content,restored.content].map(rows=>rows.map(r=>({id:r.userId,score:r.score,availability:r.breakdown.availability})))));throw Error('Recommendations changed after restart');}
 if(exceptions.length)throw Error('Browser exceptions '+JSON.stringify(exceptions));
 const bad=responses.filter(([p,s])=>s>=400&&!(p==='/api/auth/refresh'&&s===401));
 if(bad.length)throw Error('Unexpected API responses '+JSON.stringify(bad));
 console.log('PASS: A login, B mutual, C one-way, D/self excluded, score, filters, profile, privacy, skill and availability updates, restart persistence.');
 console.log('Network API responses: '+JSON.stringify(responses));
 console.log('Runtime exceptions: '+exceptions.length+'; console errors: '+JSON.stringify(consoleErrors));
 console.log('Persistent isolated H2 database: '+db+'.mv.db');
}finally{
 if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
 chrome.kill();vite.kill();backend.kill();await sleep(700);log.end();
 if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase5-'))
  await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}


