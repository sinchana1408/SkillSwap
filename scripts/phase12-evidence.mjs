import { spawn, execFile } from 'node:child_process';
import { promisify } from 'node:util';
import { randomBytes } from 'node:crypto';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import path from 'node:path';
import net from 'node:net';

const run = promisify(execFile);
const root = process.cwd();
const temp = path.resolve('.tools/temp');
const phase13 = process.env.SKILLSWAP_PHASE13_CONTRACT === '1';
const shots = path.resolve(phase13 ? 'docs/screenshots/final/operations' : 'docs/screenshots/phase12/operations');
const port = 18088;
const probe = net.createServer();
await new Promise((resolve, reject) => probe.once('error', reject).listen(port, '127.0.0.1', resolve));
await new Promise(resolve => probe.close(resolve));
await mkdir(temp, { recursive: true });
await mkdir(shots, { recursive: true });
const profile = await mkdtemp(path.join(temp, 'phase12-chrome-'));
const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin/java.exe') : 'java';
const chrome = process.env.CHROME_EXE || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const env = { ...process.env, JWT_SECRET: randomBytes(48).toString('hex'), SERVER_ADDRESS: '127.0.0.1',
  SERVER_PORT: String(port), TEMP: temp, TMP: temp, JAVA_TOOL_OPTIONS: '-Djava.io.tmpdir=' + temp + ' -Xmx384m' };
const api = spawn(java, ['-jar', path.join(root, 'backend/target/skillswap-backend-0.1.0.jar'),
  '--spring.profiles.active=local'], { env, windowsHide: true, stdio: 'ignore' });
try {
  let ready = false;
  for (let i = 0; i < 120; i++) {
    if (api.exitCode !== null) throw Error('Backend exited before readiness.');
    try {
      const response = await fetch('http://127.0.0.1:' + port + '/actuator/health/readiness');
      if (response.ok && (await response.json()).status === 'UP') { ready = true; break; }
    } catch {}
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  if (!ready) throw Error('Backend readiness timed out.');
  const contractResponse = await fetch('http://127.0.0.1:' + port + '/v3/api-docs');
  if (!contractResponse.ok) throw Error('OpenAPI contract unavailable.');
  const contract = await contractResponse.json();
  const operations = Object.entries(contract.paths).flatMap(([route, methods]) =>
    Object.entries(methods).filter(([method]) => ['get','post','put','patch','delete'].includes(method))
      .map(([method, operation]) => ({ route, method, secured: !!operation.security?.length })));
  for (const [method, route] of [['post','/api/auth/register'], ['get','/api/users/me'],
    ['get','/api/matches'], ['post','/api/exchanges'], ['post','/api/sessions'],
    ['post','/api/reviews'], ['get','/api/admin/dashboard'], ['get','/api/admin/users']]) {
    if (!operations.some(item => item.method === method && item.route === route)) throw Error('Missing OpenAPI operation: ' + method + ' ' + route);
  }
  const unsecuredAdminOperations = operations.filter(item => item.route.startsWith('/api/admin/') && !item.secured);
  if (unsecuredAdminOperations.length) throw Error('Administrative OpenAPI operations require bearer authentication.');
  if (!contract.paths['/api/auth/register'].post.responses['201']
    || !contract.paths['/api/users/me'].get.responses['401']?.content?.['application/problem+json']
    || !contract.paths['/api/exchanges'].post.parameters?.some(p => p.name === 'X-XSRF-TOKEN' && p.in === 'header'))
    throw Error('OpenAPI status, problem response or CSRF documentation is incomplete.');
  const evidence = path.resolve(phase13 ? 'reports/phase13-evidence' : '.tools/verification/phase12-browser');
  await mkdir(evidence, { recursive: true });
  await writeFile(path.join(evidence, 'openapi-summary.json'), JSON.stringify({
    version: contract.openapi, pathCount: Object.keys(contract.paths).length,
    operationCount: operations.length, securedOperations: operations.filter(item => item.secured).length,
    schemaCount: Object.keys(contract.components?.schemas || {}).length,
    sampleResponses: Object.fromEntries([['get','/api/users/me'], ['post','/api/auth/register'],
      ['post','/api/exchanges'], ['get','/api/admin/dashboard']].map(([method, route]) =>
      [method + ' ' + route, Object.keys(contract.paths[route][method].responses || {})])),
    unsecuredAdminOperations, ...(phase13 ? { operations } : {}),
  }, null, 2) + '\n');
  console.log('OpenAPI contract verified: ' + operations.length + ' operations.');
  for (const [name, route] of (process.argv.includes('--contract-only') ? [] :
    [['01-swagger', '/swagger-ui/index.html'], ['02-readiness', '/actuator/health/readiness']])) {
    const url = 'http://127.0.0.1:' + port + route;
    if (!(await fetch(url)).ok) throw Error('Evidence endpoint unavailable: ' + route);
    const file = path.join(shots, name + '.png');
    await run(chrome, ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check',
      '--disable-background-networking', '--user-data-dir=' + profile, '--window-size=1440,900',
      '--virtual-time-budget=10000', '--screenshot=' + file, url], { windowsHide: true, timeout: 60000 });
    const png = await readFile(file);
    if (png.length < 1000 || png.subarray(0, 8).toString('hex') !== '89504e470d0a1a0a') throw Error('Invalid screenshot.');
    console.log('Captured ' + name + ' from the native local profile.');
  }
} finally {
  api.kill();
  await rm(profile, { recursive: true, force: true, maxRetries: 6, retryDelay: 300 }).catch(() => {});
}
