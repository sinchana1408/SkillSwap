import { readFile, mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';

const tree = JSON.parse(await readFile(process.argv[2] || 'backend/target/dependency-tree.json', 'utf8'));
const packages = new Map();
function visit(node) {
  if (node !== tree && node.type === 'jar' && node.version && !node.classifier) {
    const name = node.groupId + ':' + node.artifactId;
    packages.set(name + '@' + node.version, { name, version: node.version });
  }
  for (const child of node.children || []) visit(child);
}
visit(tree);
if (!packages.size) throw Error('The Maven dependency tree is empty.');
const list = [...packages.values()], findings = [];
for (let i = 0; i < list.length; i += 50) {
  const batch = list.slice(i, i + 50);
  const response = await fetch('https://api.osv.dev/v1/querybatch', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ queries: batch.map(p => ({
      package: { ecosystem: 'Maven', name: p.name }, version: p.version,
    })) }), signal: AbortSignal.timeout(60000),
  });
  if (!response.ok) throw Error('OSV query failed with HTTP ' + response.status);
  const result = await response.json();
  if (!Array.isArray(result.results) || result.results.length !== batch.length) throw Error('Invalid OSV response.');
  result.results.forEach((r, index) => {
    if (r.vulns?.length) findings.push({ ...batch[index], advisories: r.vulns.map(v => v.id) });
  });
}
await mkdir('reports/ci', { recursive: true });
await writeFile(path.join('reports/ci', 'maven-audit.json'), JSON.stringify({
  source: 'OSV Maven runtime coordinates', artifactCount: list.length, findings,
}, null, 2) + '\n');
console.log('Audited ' + list.length + ' Maven runtime coordinates. Affected coordinates: ' + findings.length + '.');
if (findings.length) process.exitCode = 1;
