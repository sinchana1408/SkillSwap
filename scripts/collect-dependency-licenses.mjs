import { readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';

const tree = JSON.parse(await readFile(process.argv[2] || 'backend/target/dependency-tree.json', 'utf8'));
const lock = JSON.parse(await readFile('frontend/package-lock.json', 'utf8'));
const repository = process.env.MAVEN_REPO_LOCAL || '.tools/m2';
const coordinates = new Map();
function visit(node) {
  if (node !== tree && node.type === 'jar' && !node.classifier)
    coordinates.set(node.groupId + ':' + node.artifactId + ':' + node.version, node);
  for (const child of node.children || []) visit(child);
}
visit(tree);
const tag = (xml, name) => xml.match(new RegExp('<' + name + '(?:\\s[^>]*)?>([\\s\\S]*?)</' + name + '>'))?.[1]?.trim();
async function licenses(group, artifact, version, seen = new Set()) {
  const key = group + ':' + artifact + '@' + version;
  if (seen.has(key) || !version || version.includes('${')) return [];
  seen.add(key);
  let xml;
  try {
    xml = await readFile(path.join(repository, ...group.split('.'), artifact, version, artifact + '-' + version + '.pom'), 'utf8');
  } catch { return []; }
  const declared = tag(xml, 'licenses');
  if (declared) return [...declared.matchAll(/<license(?:\s[^>]*)?>([\s\S]*?)<\/license>/g)]
    .map(match => tag(match[1], 'name')).filter(Boolean);
  const parent = tag(xml, 'parent');
  const g = parent && tag(parent, 'groupId'), a = parent && tag(parent, 'artifactId'), v = parent && tag(parent, 'version');
  return g && a && v ? licenses(g, a, v, seen) : [];
}
const maven = [];
for (const [coordinate, node] of coordinates)
  maven.push({ coordinate, scope: node.scope, licenses: await licenses(node.groupId, node.artifactId, node.version) });
const npm = Object.entries(lock.packages).filter(([name]) => name).map(([name, item]) =>
  ({ package: name, version: item.version, license: item.license || null, dev: !!item.dev }));
await writeFile('reports/phase12-evidence/dependency-licenses.json', JSON.stringify({
  scope: 'Maven runtime coordinates and npm lockfile entries', maven, npm,
}, null, 2) + '\n');
console.log('Maven ' + maven.length + ' coordinates, ' + maven.filter(p => !p.licenses.length).length
  + ' without local license metadata. npm ' + npm.length + ' entries, '
  + npm.filter(p => !p.license).length + ' without license metadata.');
