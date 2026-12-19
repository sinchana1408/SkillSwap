import { readFile, readdir } from 'node:fs/promises';
import { createRequire } from 'node:module';
import assert from 'node:assert/strict';
const require = createRequire(new URL('../frontend/package.json', import.meta.url));
const { parse } = require('yaml');
const read = file => readFile(file, 'utf8');
const compose = parse(await read('compose.yaml'));
assert.deepEqual(Object.keys(compose.services).sort(), ['backend', 'frontend', 'mysql']);
for (const [name, service] of Object.entries(compose.services)) {
  assert.ok(service.healthcheck, name + ' needs a health check');
  assert.ok(!service.privileged, name + ' must not be privileged');
  assert.ok(!(service.volumes || []).some(v => String(v).includes('docker.sock')));
  if (name !== 'frontend') assert.ok(!service.ports, name + ' must not publish ports');
}
assert.ok(compose.services.frontend.ports.every(p => p.startsWith('127.0.0.1:')));
assert.equal(compose.services.backend.depends_on.mysql.condition, 'service_healthy');
assert.equal(compose.services.frontend.depends_on.backend.condition, 'service_healthy');
assert.equal(compose.networks.database.internal, true);
assert.match(compose.services.mysql.image, /@sha256:[a-f0-9]{64}$/);
for (const file of ['backend/Dockerfile', 'frontend/Dockerfile']) {
  const from = (await read(file)).split(/\r?\n/).filter(line => /^FROM /i.test(line));
  assert.equal(from.length, 2, file + ' must be multi-stage');
  assert.ok(from.every(line => /@sha256:[a-f0-9]{64}/.test(line)), file + ' must pin image digests');
}
for (const name of await readdir('backend/src/main/resources')) {
  if (/^application.*\.ya?ml$/.test(name)) parse(await read('backend/src/main/resources/' + name));
}
parse(await read('compose.admin.yaml'));
const demo = parse(await read('compose.demo.yaml'));
assert.match(demo.services.backend.environment.SPRING_FLYWAY_LOCATIONS, /db\/dev-seed$/);
const workflow = parse(await read('.github/workflows/ci.yml'));
assert.ok(workflow.on.push && Object.hasOwn(workflow.on, 'pull_request'));
assert.equal(workflow.permissions.contents, 'read');
for (const job of Object.values(workflow.jobs)) for (const step of job.steps || []) {
  if (step.uses) assert.match(step.uses, /^[\w-]+\/[\w-]+@[a-f0-9]{40}$/, 'Actions must use commit SHAs');
}
console.log('Deployment YAML and local configuration invariants passed. Docker execution requires Docker Compose.');
