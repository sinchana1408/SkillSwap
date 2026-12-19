import { readFile, readdir, mkdir, writeFile } from 'node:fs/promises';
import { execFileSync } from 'node:child_process';
import path from 'node:path';

const out='reports/phase13-evidence';
await mkdir(out,{recursive:true});
async function files(dir) {
  const result=[];
  for(const entry of await readdir(dir,{withFileTypes:true})) {
    const file=path.join(dir,entry.name);
    if(entry.isDirectory()) result.push(...await files(file));
    else if(entry.isFile()) result.push(file);
  }
  return result;
}
const read=file=>readFile(file,'utf8');
const write=(name,value)=>writeFile(path.join(out,name),JSON.stringify(value,null,2)+'\n');
if(process.argv.includes('--mysql-tests')) {
  const reports=(await files('backend/target/surefire-reports')).filter(f=>/TEST-.*\.xml$/.test(f));
  const suites=[];
  for(const file of reports) {
    const tag=(await read(file)).match(/<testsuite\s[^>]*>/)?.[0];
    if(!tag) continue;
    const a=Object.fromEntries([...tag.matchAll(/([\w]+)="([^"]*)"/g)].map(m=>[m[1],m[2]]));
    suites.push({name:a.name,tests:+a.tests,failures:+a.failures,errors:+a.errors,skipped:+a.skipped,seconds:+a.time});
  }
  const totals=suites.reduce((a,s)=>({tests:a.tests+s.tests,failures:a.failures+s.failures,
    errors:a.errors+s.errors,skipped:a.skipped+s.skipped,suiteSeconds:a.suiteSeconds+s.seconds}),
    {tests:0,failures:0,errors:0,skipped:0,suiteSeconds:0});
  await write('mysql-test-summary.json',{source:'Surefire XML after isolated MySQL test run',totals,suites});
  console.log(JSON.stringify(totals));
  process.exit(0);
}
const scopes={
  backendMain:['backend/src/main/java','.java'],
  backendTests:['backend/src/test/java','.java'],
  frontendSource:['frontend/src','.jsx','.js','.css'],
  frontendTests:['frontend/test','.mjs','.js','.jsx'],
  migrations:['backend/src/main/resources/db','.sql','.java'],
  scripts:['scripts','.mjs','.ps1','.psm1','.sh'],
};
const source={};
for(const [name,[dir,...extensions]] of Object.entries(scopes)) {
  const selected=(await files(dir)).filter(f=>extensions.includes(path.extname(f)));
  let lines=0,nonblank=0,bytes=0;
  for(const file of selected) {
    const text=await read(file),ls=text.split(/\r?\n/);
    if(ls.at(-1)==='')ls.pop();
    lines+=ls.length; nonblank+=ls.filter(l=>l.trim()).length; bytes+=Buffer.byteLength(text);
  }
  source[name]={files:selected.length,lines,nonblank,bytes};
}
const java=await files('backend/src/main/java');
const documentation=[...(await readdir('.')).filter(f=>f.endsWith('.md')),
  ...(await files('docs')).filter(f=>f.endsWith('.md')),
  ...(await files('reports')).filter(f=>f.endsWith('.md'))].map(f=>f.replaceAll('\\','/')).sort();
const entities=[];
for(const f of java.filter(f=>f.endsWith('.java'))) if(/@Entity\b/.test(await read(f))) entities.push(path.basename(f,'.java'));
const main=await read('frontend/src/main.jsx'),admin=await read('frontend/src/admin/AdminArea.jsx');
const quotedRoutes=s=>[...s.matchAll(/'(\/[^']+)'\s*:\s*</g)].map(m=>m[1]);
const routes=[...new Set(['/', '/login','/register',...quotedRoutes(main),...quotedRoutes(admin),
  ...[...main.matchAll(/if \(\[([^\]]+)\]\.includes\(path\)\)/g)].flatMap(m=>[...m[1].matchAll(/'(\/[^']+)'/g)].map(x=>x[1])),
  '/sessions/{id}','/exchanges/{id}','/users/{id}','/admin/users/{id}','/admin/reports/{id}'])].sort();
const workspace=main.slice(main.indexOf('function workspace('),main.indexOf('class ErrorBoundary'));
const routedComponents=[...new Set([...workspace.matchAll(/<([A-Z][A-Za-z]+)\b/g)].map(m=>m[1])
  .concat(['Landing','AuthPage'],[...admin.matchAll(/<(Admin[A-Za-z]+Page)\b/g)].map(m=>m[1])))].sort();
const xml=await read('backend/target/site/jacoco/jacoco.xml');
const tail=xml.slice(xml.lastIndexOf('</package>')+'</package>'.length);
const coverage=Object.fromEntries([...tail.matchAll(/<counter type="([^"]+)" missed="(\d+)" covered="(\d+)"\/>/g)]
  .map(m=>[m[1],{missed:+m[2],covered:+m[3],percent:+(100*Number(m[3])/(+m[2]+ +m[3])).toFixed(2)}]));
const h2=await read('.tools/verification/phase13-h2.log');
const frontend=await read('.tools/verification/phase13-frontend-test.log');
const h2match=[...h2.matchAll(/Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)/g)].at(-1);
const h2duration=h2.match(/Total time:\s*([\d.]+) s/)?.[1];
const frontendValue=key=>Number(frontend.match(new RegExp('ℹ '+key+' ([\\d.]+)'))?.[1]||0);
let git={};
try {
  const run=args=>execFileSync('git',args,{encoding:'utf8',stdio:['ignore','pipe','ignore']}).trim();
  git={commits:+run(['rev-list','--all','--count']),tracked:run(['ls-files']).split(/\r?\n/).filter(Boolean).length,
    untrackedCandidates:run(['ls-files','--others','--exclude-standard']).split(/\r?\n/).filter(Boolean).length};
} catch {}
const result={generatedAtUtc:new Date().toISOString(),source,documentation:{count:documentation.length,files:documentation},
  entityCount:entities.length,entities:entities.sort(),
  frontendRouteTemplateCount:routes.length,frontendRouteTemplates:routes,
  routedPageComponents:{count:routedComponents.length,components:routedComponents},
  pageCounting:'Each static route and each parameterized route template counts once, including scoped views.',
  h2:{tests:+h2match?.[1],failures:+h2match?.[2],errors:+h2match?.[3],skipped:+h2match?.[4],mavenSeconds:+h2duration},
  frontend:{tests:frontendValue('tests'),passed:frontendValue('pass'),failed:frontendValue('fail'),skipped:frontendValue('skipped'),
    durationMs:frontendValue('duration_ms')},h2JaCoCo:coverage,git};
await write('project-statistics.json',result);
console.log('Entities '+entities.length+'; frontend route templates '+routes.length+'; statistics written.');
