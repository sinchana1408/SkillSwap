import { readdir, readFile, mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
const directory = 'backend/target/surefire-reports';
const totals = { tests: 0, failures: 0, errors: 0, skipped: 0, suites: 0 };
for (const name of await readdir(directory)) {
  if (!/^TEST-.*\.xml$/.test(name)) continue;
  const xml = await readFile(path.join(directory, name), 'utf8');
  const tag = xml.match(/<testsuite\b[^>]*>/)?.[0];
  if (!tag) continue;
  totals.suites++;
  for (const key of ['tests', 'failures', 'errors', 'skipped'])
    totals[key] += Number(tag.match(new RegExp('\\b' + key + '="(\\d+)"'))?.[1] || 0);
}
if (!totals.suites || !totals.tests) throw Error('No test results found.');
await mkdir('reports/ci', { recursive: true });
await writeFile('reports/ci/backend-summary.json', JSON.stringify(totals, null, 2) + '\n');
console.log(JSON.stringify(totals));
