import { execFileSync } from 'node:child_process';
import { readFile, writeFile, stat } from 'node:fs/promises';
import path from 'node:path';

const git=args=>execFileSync('git',args,{encoding:'utf8',stdio:['ignore','pipe','pipe']});
const tracked=git(['ls-files','-z']).split('\0').filter(Boolean);
const candidates=git(['ls-files','--others','--exclude-standard','-z']).split('\0').filter(Boolean);
const files=[...new Set([...tracked,...candidates])];
const rules={
  privateKey:/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/g,
  jwt:/\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b/g,
  githubToken:/\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})\b/g,
  cloudKey:/\b(?:AKIA|ASIA)[A-Z0-9]{16}\b/g,
  credentialUrl:/\b(?:mysql|postgres(?:ql)?):\/\/[^\s/:]+:[^\s/@]+@/gi,
};
const findings=[],forbidden=[];
let scanned=0,binary=0;
for(const file of files) {
  const normalized=file.replaceAll('\\','/');
  if(/(?:^|\/)(?:node_modules|target|dist|backups|\.local|\.tools)(?:\/|$)|(?:^|\/)\.env(?:\..*)?$|\.(?:dump|bak|db|log|pem|key|p12|jks)$/i.test(normalized)
    && !/\.env\.(?:production\.)?example$/i.test(normalized)) forbidden.push(normalized);
  if(!/\.(?:java|jsx?|mjs|css|html|ya?ml|xml|json|md|properties|conf|ps1|psm1|sh|sql|txt|example)$/i.test(file)) {
    binary++; continue;
  }
  const info=await stat(file);
  if(info.size>5_000_000) { findings.push({file:normalized,type:'large-text-review',count:1}); continue; }
  const text=await readFile(file,'utf8');scanned++;
  for(const [type,pattern] of Object.entries(rules)) {
    const matches=[...text.matchAll(pattern)].length;
    if(matches) findings.push({file:normalized,type,count:matches});
  }
}
const result={checkedAtUtc:new Date().toISOString(),tracked:tracked.length,untrackedCandidates:candidates.length,
  scannedText:scanned,otherFiles:binary,forbiddenCandidates:forbidden,patternFindings:findings,
  scope:'Git tracked and unignored candidate files. High-confidence patterns only. Values are omitted. Binary screenshots require visual review.'};
await writeFile('reports/phase13-evidence/repository-audit.json',JSON.stringify(result,null,2)+'\n');
console.log(JSON.stringify({tracked:tracked.length,candidates:candidates.length,scanned,forbidden:forbidden.length,findings:findings.length}));
