import { readFile, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';

// Query the public OSV advisory database using artifact coordinates only.
const directory = resolve('reports/benchmarks/phase11');
const tree = JSON.parse(await readFile(resolve(directory, 'maven-dependencies.json'), 'utf8'));
const artifacts = new Map();
function visit(node) {
  if (node !== tree && node.type === 'jar' && node.version && !node.classifier) {
    const name = `${node.groupId}:${node.artifactId}`;
    artifacts.set(`${name}@${node.version}`, { name, version: node.version, scope: node.scope });
  }
  for (const child of node.children || []) visit(child);
}
visit(tree);
const packages = [...artifacts.values()];
const findings = [];
for (let offset = 0; offset < packages.length; offset += 50) {
  const batch = packages.slice(offset, offset + 50);
  const response = await fetch('https://api.osv.dev/v1/querybatch', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ queries: batch.map(p => ({ package: { ecosystem: 'Maven', name: p.name }, version: p.version })) }),
    signal: AbortSignal.timeout(60000),
  });
  if (!response.ok) throw new Error(`OSV returned HTTP ${response.status}`);
  const result = await response.json();
  result.results.forEach((r, index) => {
    if (r.vulns?.length) findings.push({ ...batch[index], advisories: r.vulns.map(v => v.id) });
  });
}
const ids = [...new Set(findings.flatMap(f => f.advisories))];
const advisories = [];
for (let offset = 0; offset < ids.length; offset += 5) {
  const group = await Promise.all(ids.slice(offset, offset + 5).map(async id => {
    const response = await fetch(`https://api.osv.dev/v1/vulns/${encodeURIComponent(id)}`, { signal: AbortSignal.timeout(60000) });
    if (!response.ok) throw new Error(`OSV advisory lookup returned HTTP ${response.status}`);
    const v = await response.json();
    return { id: v.id, aliases: v.aliases || [], summary: v.summary || '', severity: v.severity || [],
      databaseSpecific: v.database_specific || {}, withdrawn: v.withdrawn || null,
      affected: (v.affected || []).map(a => ({ name: a.package?.name, ranges: a.ranges || [] })) };
  }));
  advisories.push(...group);
}
await writeFile(resolve(directory, 'maven-audit.json'), JSON.stringify({
  source: 'https://api.osv.dev/v1/querybatch', checkedAt: new Date().toISOString(),
  artifactCount: packages.length, findings, advisories,
}, null, 2) + '\n');
console.log(`Checked ${packages.length} Maven artifacts. ${findings.length} affected coordinates, ${ids.length} advisories.`);
