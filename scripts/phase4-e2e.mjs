import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { mkdir, mkdtemp, rm } from 'node:fs/promises';
import path from 'node:path';
const root=process.cwd(), temp=path.resolve('.tools/temp');
await mkdir(temp,{recursive:true});
const tag=randomBytes(6).toString('hex'), profile=await mkdtemp(path.join(temp,'chrome-phase4-'));
const db=path.join(temp,'phase4-e2e-'+tag);
const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java';
const env={...process.env,TEMP:temp,TMP:temp,JAVA_TOOL_OPTIONS:'-Djava.io.tmpdir='+temp,SPRING_PROFILES_ACTIVE:'local',
 SPRING_DATASOURCE_URL:'jdbc:h2:file:'+db.replaceAll('\\','/')+';MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE',
 SERVER_PORT:'18082',JWT_SECRET:randomBytes(40).toString('hex'),API_PROXY_TARGET:'http://127.0.0.1:18082'};
const opts={cwd:root,env,windowsHide:true,stdio:'ignore'};
const start=()=>spawn(java,['-jar',path.join(root,'backend/target/skillswap-backend-0.1.0.jar')],opts);
let backend=start();
const vite=spawn(process.execPath,['node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5174','--strictPort'],{...opts,cwd:path.join(root,'frontend')});
const chrome=spawn(process.env.CHROME_EXE||'C:/Program Files/Google/Chrome/Application/chrome.exe',
 ['--headless=new','--disable-gpu','--no-first-run','--remote-debugging-port=19224','--user-data-dir='+profile,'--disk-cache-dir='+path.join(profile,'cache'),'about:blank'],opts);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function until(fn,label,timeout=60000){const stop=Date.now()+timeout;let last;while(Date.now()<stop){try{const v=await fn();if(v)return v;}catch(e){last=e;}await sleep(180);}throw Error('Timed out: '+label+(last?' '+last.message:''));}
let socket;
try {
 await until(async()=>(await fetch('http://127.0.0.1:18082/api/v1/system/status')).ok,'backend');
 await until(async()=>(await fetch('http://127.0.0.1:5174')).ok,'Vite');
 const pages=await until(async()=>{const r=await fetch('http://127.0.0.1:19224/json/list');return r.ok&&await r.json();},'Chrome');
 socket=new WebSocket(pages.find(p=>p.type==='page').webSocketDebuggerUrl);
 await new Promise((a,b)=>{socket.onopen=a;socket.onerror=b;});
 let seq=0,exceptions=0;const pending=new Map();
 socket.onmessage=({data})=>{const m=JSON.parse(data);if(m.id){const p=pending.get(m.id);if(!p)return;pending.delete(m.id);m.error?p.reject(Error(m.error.message)):p.resolve(m.result);}else if(m.method==='Runtime.exceptionThrown')exceptions++;};
 function command(method,params={}){const id=++seq;return new Promise((resolve,reject)=>{pending.set(id,{resolve,reject});socket.send(JSON.stringify({id,method,params}));});}
 async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error('Browser evaluation failed');return r.result.value;}
 const wait=(expr,label)=>until(()=>evaluate(expr),label);
 const has=t=>'document.body.innerText.includes('+JSON.stringify(t)+')';
 async function click(t){const find='Array.from(document.querySelectorAll("a,button")).find(e=>e.textContent.trim()==='+JSON.stringify(t)+')';await wait('!!('+find+')','button '+t);await evaluate('('+find+').click()');}
 async function fill(values){const expr='(()=>{const v='+JSON.stringify(values)+';for(const [n,x] of Object.entries(v)){const e=document.querySelector("[name="+CSS.escape(n)+"]");if(!e)return false;const p=e instanceof HTMLSelectElement?HTMLSelectElement.prototype:e instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;Object.getOwnPropertyDescriptor(p,"value").set.call(e,x);e.dispatchEvent(new Event("input",{bubbles:true}));e.dispatchEvent(new Event("change",{bubbles:true}));}return true;})()';await wait(expr,'fill '+Object.keys(values));}
 async function register(label){const username='p4_'+label.toLowerCase()+'_'+tag,email=username+'@example.test',password=randomBytes(24).toString('base64url')+'A!1';
  await command('Page.navigate',{url:'http://127.0.0.1:5174/register'});await fill({fullName:'Fictional '+label,username,email,password,confirmPassword:password});
  await click('Register');await wait('location.pathname==="/login"','register');await fill({email,password});await click('Sign in');await wait('location.pathname==="/dashboard"','login');return {email,password};}
 async function profileEdit(label){await click('My Profile');await click('Edit profile');await fill({displayName:'Fictional '+label,bio:'Fictional peer learner',languages:'en, kn',timezone:'Asia/Kolkata',preferredLearningMode:'ONLINE'});await click('Save profile');await wait('location.pathname==="/profile"','profile');}
 async function add(name,type){await click(type==='TEACH'?'Teaching Skills':'Learning Skills');await click('Add skill');
  const find='Array.from(document.querySelector("select[name=skillId]")?.options||[]).find(o=>o.textContent==='+JSON.stringify(name)+')';
  await wait('!!('+find+')','catalog '+name);const id=await evaluate('('+find+').value');
  await fill({skillId:id,currentProficiency:type==='TEACH'?(name==='Java'||name==='Python'?'ADVANCED':'INTERMEDIATE'):'BEGINNER',
   ...(type==='TEACH'?{experienceDescription:'Fictional project experience',yearsExperience:'3'}:{desiredProficiency:'INTERMEDIATE',learningObjective:'Build a practice project'})});
  await click('Save skill');await wait('!document.querySelector("[role=dialog]")','save '+name);return id;}
 async function interval(day){await click('Availability');await click('Add availability');await fill({dayOfWeek:day,startTime:'09:00',endTime:'10:00'});await click('Save availability');await wait('!document.querySelector("[role=dialog]")','availability');}
 await command('Page.enable');await command('Runtime.enable');
 const a=await register('A');await profileEdit('A');const javaId=await add('Java','TEACH');await add('Spring Boot','TEACH');await add('Python','LEARN');
 await click('Teaching Skills');await wait(has('Java'),'teaching list');
 await evaluate('Array.from(document.querySelectorAll("li")).find(e=>e.textContent.includes("Java")).querySelector("button").click()');
 await fill({currentProficiency:'EXPERT'});await click('Save skill');await wait('!document.querySelector("[role=dialog]")','edit');
 await evaluate('window.confirm=()=>true;Array.from(document.querySelectorAll("li")).find(e=>e.textContent.includes("Java")).querySelectorAll("button")[1].click()');
 await wait('!document.body.innerText.includes("Java")','delete');await add('Java','TEACH');await interval('MONDAY');await interval('WEDNESDAY');
 await click('Explore Skills');await fill({skillSearch:'Python'});await wait(has('Python'),'catalog search');await click('Log out');await wait('location.pathname==="/login"','logout');
 const b=await register('B');await profileEdit('B');await add('Python','TEACH');await add('Machine Learning','TEACH');await add('Java','LEARN');
 await interval('MONDAY');await interval('FRIDAY');await click('User Discovery');await fill({teachingSkill:'Java'});await wait(has('Fictional A'),'discovery');
 await evaluate('Array.from(document.querySelectorAll("article")).find(e=>e.textContent.includes("Fictional A")).querySelector("a").click()');await wait('location.pathname.startsWith("/users/") && '+has('Fictional A'),'public profile');
 const publicId=await evaluate('location.pathname.split("/").pop()');
 const privateSafe=await evaluate('(async()=>{const {api}=await import("/src/api/client.js");const p=(await api.get("/users/'+publicId+'")).data;return !["email","passwordHash","timezone","availability","refreshToken"].some(k=>k in p);})()');
 if(!privateSafe)throw Error('Private data exposed');
 const denied=await evaluate('(async()=>{const {api}=await import("/src/api/client.js");try{await api.delete("/users/me/skills/'+javaId+'-TEACH");return 204;}catch(e){return e.response?.status;}})()');
 if(denied!==404)throw Error('Unauthorized modification returned '+denied);
 backend.kill();await until(()=>backend.exitCode!==null||backend.signalCode!==null,'stop',15000);backend=start();
 await until(async()=>(await fetch('http://127.0.0.1:18082/api/v1/system/status')).ok,'restart');
 await command('Page.navigate',{url:'http://127.0.0.1:5174/login'});await fill({email:b.email,password:b.password});await click('Sign in');await wait('location.pathname==="/dashboard"','login after restart');
 await click('Teaching Skills');await wait(has('Machine Learning'),'persisted skills');await click('Availability');await wait(has('FRIDAY'),'persisted availability');
 if(exceptions)throw Error('Browser exceptions '+exceptions);
 console.log('PASS: Chrome registration/login, profiles, skills add/edit/delete, availability, catalog search, discovery, public privacy, ownership denial, restart persistence.');
 console.log('Persistent H2 test database: '+db+'.mv.db');
}finally{
 if(socket?.readyState===WebSocket.OPEN){try{socket.send(JSON.stringify({id:999999,method:'Browser.close'}));}catch{}socket.close();}
 chrome.kill();vite.kill();backend.kill();await sleep(700);
 if(path.dirname(profile)===temp&&path.basename(profile).startsWith('chrome-phase4-'))await rm(profile,{recursive:true,force:true,maxRetries:5,retryDelay:250}).catch(()=>{});
}

