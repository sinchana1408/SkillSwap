import { readdir, readFile, writeFile, mkdir } from 'node:fs/promises';
import { gzipSync } from 'node:zlib';
import path from 'node:path';

const label = process.argv[2];
if (!['baseline','optimized'].includes(label)) throw Error('Use baseline or optimized.');
const dir = path.resolve('frontend/dist/assets');
const assets = [];
for (const name of (await readdir(dir)).sort()) {
  if (!/\.(js|css)$/.test(name)) continue;
  const bytes = await readFile(path.join(dir,name));
  assets.push({name,bytes:bytes.length,gzip_bytes:gzipSync(bytes).length});
}
const totals = Object.fromEntries(['js','css'].map(ext => {
  const group=assets.filter(a=>a.name.endsWith('.'+ext));
  return [ext,{bytes:group.reduce((s,a)=>s+a.bytes,0),gzip_bytes:group.reduce((s,a)=>s+a.gzip_bytes,0)}];
}));
const out=path.resolve('reports/benchmarks/phase11');
await mkdir(out,{recursive:true});
await writeFile(path.join(out,'bundle-'+label+'.json'),JSON.stringify({label,totals,assets},null,2)+'\n');
console.log(JSON.stringify(totals));
