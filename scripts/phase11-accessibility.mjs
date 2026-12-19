import { mkdir, readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';

let source;
export async function auditPage(evaluate, label, results) {
  source ??= await readFile('frontend/node_modules/axe-core/axe.min.js','utf8');
  await evaluate(source + '\n;true');
  const result = await evaluate(`(async()=>{
    const r=await axe.run(document,{runOnly:{type:'tag',values:['wcag2a','wcag2aa','wcag21a','wcag21aa','wcag22a','wcag22aa']}});
    return {violations:r.violations.map(v=>({id:v.id,impact:v.impact,help:v.help,
      nodes:v.nodes.map(n=>({target:n.target,summary:n.failureSummary}))})),incomplete:r.incomplete.length,
      incompleteChecks:r.incomplete.map(v=>({id:v.id,impact:v.impact,
        nodes:v.nodes.map(n=>({target:n.target,reason:n.any.map(c=>c.message)}))}))};
  })()`);
  results.push({page:label,...result});
}
export async function saveAccessibility(results, section) {
  const directory=path.resolve(process.env.SKILLSWAP_EVIDENCE_DIR || 'reports/benchmarks/phase11');
  await mkdir(directory,{recursive:true});
  await writeFile(path.join(directory,'accessibility-'+section+'.json'),
    JSON.stringify({tool:'axe-core 4.14.1',standard:'WCAG 2.2 A/AA automated rules',results},null,2)+'\n');
}
