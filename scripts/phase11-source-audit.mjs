import { readdir, readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const patterns = {
  privateKey:/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/g,
  jwt:/\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b/g,
  cloudKey:/\b(?:AKIA|ASIA)[A-Z0-9]{16}\b/g,
  githubToken:/\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})\b/g,
};
const findings=[];
let files=0;
async function scan(dir) {
  for(const entry of await readdir(dir,{withFileTypes:true})) {
    const file=path.join(dir,entry.name);
    if(entry.isDirectory()) {await scan(file);continue;}
    if(!/\.(java|jsx?|mjs|css|html|ya?ml|xml|json|md|properties|conf)$/i.test(file))continue;
    const data=await readFile(file,'utf8');files++;
    for(const [type,pattern] of Object.entries(patterns)) {
      const count=[...data.matchAll(pattern)].length;
      if(count)findings.push({file,type,count});
    }
  }
}
for(const dir of ['backend/src','frontend/src','frontend/dist','docs','reports','scripts'])await scan(dir);
let commits=null;
try{commits=Number(execFileSync('git',['rev-list','--all','--count'],{encoding:'utf8',stdio:['ignore','pipe','ignore']}).trim());}catch{}
await writeFile('reports/benchmarks/phase11/source-scan.json',JSON.stringify({
  files,gitCommitCount:commits,findings,scope:'Pattern scan only. Values are deliberately omitted.',
},null,2)+'\n');
console.log('Scanned '+files+' files; '+findings.length+' pattern matches by file. Git commits: '+commits+'.');
