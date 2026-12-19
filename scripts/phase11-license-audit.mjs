import { readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';

const dir = 'reports/benchmarks/phase11';
const tree = JSON.parse(await readFile(path.join(dir,'maven-dependencies.json'),'utf8'));
const lock = JSON.parse(await readFile('frontend/package-lock.json','utf8'));
const coordinates = new Map();
function visit(node) {
  if(node !== tree && node.type === 'jar' && !node.classifier) coordinates.set(node.groupId+':'+node.artifactId+'@'+node.version,node);
  (node.children || []).forEach(visit);
}
visit(tree);
const tag = (xml, name) => xml.match(new RegExp('<'+name+'(?:\\s[^>]*)?>([\\s\\S]*?)</'+name+'>'))?.[1]?.trim();
async function license(group, artifact, version, seen = new Set()) {
  const key = group+':'+artifact+'@'+version;
  if(seen.has(key)) return [];
  seen.add(key);
  const file = path.join('.tools','m2',...group.split('.'),artifact,version,artifact+'-'+version+'.pom');
  let xml;
  try { xml = await readFile(file,'utf8'); } catch { return []; }
  const licenses = tag(xml,'licenses');
  if(licenses) return [...licenses.matchAll(/<license(?:\s[^>]*)?>([\s\S]*?)<\/license>/g)].map(m=>tag(m[1],'name')).filter(Boolean);
  const parent = tag(xml,'parent');
  const g = parent && tag(parent,'groupId'), a = parent && tag(parent,'artifactId'), v = parent && tag(parent,'version');
  return g && a && v ? license(g,a,v,seen) : [];
}
const maven = [];
for(const [coordinate,n] of coordinates) maven.push({coordinate,scope:n.scope,licenses:await license(n.groupId,n.artifactId,n.version)});
const npm = Object.entries(lock.packages).filter(([name])=>name).map(([name,p])=>({
  package:name,version:p.version,license:p.license || null,dev:!!p.dev,
}));
await writeFile(path.join(dir,'dependency-licenses.json'),JSON.stringify({maven,npm},null,2)+'\n');
console.log('Maven '+maven.length+' coordinates, '+maven.filter(p=>!p.licenses.length).length+' without local license metadata. npm '+npm.length+' entries, '+npm.filter(p=>!p.license).length+' without license metadata.');
