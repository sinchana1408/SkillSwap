import { readFile, writeFile } from 'node:fs/promises';

const schema=JSON.parse(await readFile('reports/phase13-evidence/mysql-schema.json','utf8'));
const tables=[...schema.tables].sort((a,b)=>a.name.localeCompare(b.name));
const keys=schema.foreignKeys;
const lines=['# Verified database relationships','','Generated from the isolated MySQL 8.4 schema metadata. Columns shown are primary and foreign keys. The complete column and index inventory is in the [schema evidence](../reports/phase13-evidence/mysql-schema.json).','','```mermaid','erDiagram'];
for(const table of tables) {
  const columns=schema.columns.filter(c=>c.table===table.name);
  const selected=columns.filter(c=>c.key==='PRI'||keys.some(k=>k.table===c.table&&k.column===c.name));
  lines.push('  '+table.name.toUpperCase()+' {');
  for(const c of selected) {
    const tags=[...(c.key==='PRI'?['PK']:[]),...(keys.some(k=>k.table===c.table&&k.column===c.name)?['FK']:[])];
    const type=c.type.toLowerCase().replace(/[^a-z0-9]+/g,'_').replace(/_$/,'');
    lines.push('    '+type+' '+c.name+(tags.length?' '+tags.join(', '):''));
  }
  lines.push('  }');
}
const relations=new Map();
for(const key of keys) {
  const id=key.table+'.'+key.name;
  if(!relations.has(id))relations.set(id,[]);
  relations.get(id).push(key);
}
for(const parts of relations.values()) {
  const k=parts[0];
  const optional=parts.some(p=>schema.columns.find(c=>c.table===p.table&&c.name===p.column)?.nullable==='YES');
  const uniqueIndexes=new Map();
  for(const index of schema.indexes.filter(i=>i.table===k.table&&i.nonUnique===0)) {
    if(!uniqueIndexes.has(index.name)) uniqueIndexes.set(index.name,[]);
    uniqueIndexes.get(index.name).push(index.column);
  }
  const atMostOne=[...uniqueIndexes.values()].some(columns=>columns.every(c=>parts.some(p=>p.column===c)));
  lines.push('  '+k.referencedTable.toUpperCase()+' '+(optional?'|o':'||')+'--'+(atMostOne?'o|':'o{')+' '+k.table.toUpperCase()+' : "'+k.name+'"');
}
lines.push('```','');
await writeFile('docs/DATABASE_ER.md',lines.join('\n'));
