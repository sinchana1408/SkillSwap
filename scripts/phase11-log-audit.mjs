import { readdir, readFile, stat, writeFile } from 'node:fs/promises';
import path from 'node:path';

const directory = path.resolve('.tools/temp');
const names = await readdir(directory);
const patterns = {
  privateKey: /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/g,
  jwt: /\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b/g,
  bearer: /\bBearer\s+[A-Za-z0-9._~-]{30,}/gi,
  cloudKey: /\b(?:AKIA|ASIA)[A-Z0-9]{16}\b/g,
  githubToken: /\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})\b/g,
};
const results = [];
for (const expression of [/^phase9-browser-backend-[a-f0-9]+\.log$/, /^phase10-browser-[a-f0-9]+\.log$/]) {
  const files = await Promise.all(names.filter(n => expression.test(n)).map(async name => ({
    name, modified: (await stat(path.join(directory, name))).mtimeMs,
  })));
  files.sort((a, b) => b.modified - a.modified);
  if (!files.length) throw Error('A browser backend log is missing.');
  const file = files[0].name;
  const content = await readFile(path.join(directory, file), 'utf8');
  const counts = Object.fromEntries(Object.entries(patterns).map(([type, pattern]) => [type, [...content.matchAll(pattern)].length]));
  results.push({ file, counts });
}
await writeFile('reports/benchmarks/phase11/log-scan.json', JSON.stringify({
  scope: 'Latest local browser backend logs. Pattern counts only. Values are omitted.',
  results,
}, null, 2) + '\n');
console.log('Scanned ' + results.length + ' local logs. Pattern matches: ' +
  results.reduce((sum, r) => sum + Object.values(r.counts).reduce((a, b) => a + b, 0), 0) + '.');
