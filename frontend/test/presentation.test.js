import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { activeEntry, notificationDestination, navigationEntries } from '../src/routes.js';
import { addDays, dateKey, monthStart, weekStart } from '../src/calendar.js';
import { passwordChecks } from '../src/passwordPolicy.js';

test('navigation highlights nested routes and includes unique destinations', () => {
  assert.equal(new Set(navigationEntries.map(([path]) => path)).size, navigationEntries.length);
  for (const [path, parent] of [
    ['/sessions/calendar','/sessions/calendar'], ['/sessions/12','/sessions'],
    ['/skills/learn','/skills/teach'], ['/profile/edit','/profile'],
    ['/notifications/preferences','/settings'], ['/users/9','/discover'], ['/unknown',undefined],
  ]) assert.equal(activeEntry(path), parent);
});
test('notification links use known local routes and numeric IDs', () => {
  assert.equal(notificationDestination({resourceType:'SESSION',resourceId:12}), '/sessions/12');
  assert.equal(notificationDestination({type:'REVIEW_RECEIVED'}), '/reviews/received');
  assert.equal(notificationDestination({resourceType:'EXCHANGE',resourceId:'../private'}), '/notifications');
  assert.equal(notificationDestination({sessionId:0}), '/notifications');
});
test('calendar dates account for time zones and month boundaries', () => {
  assert.equal(dateKey('2030-01-01T00:30:00Z','America/Los_Angeles'), '2029-12-31');
  assert.equal(addDays('2032-02-28', 1), '2032-02-29');
  assert.equal(weekStart('2030-01-13'), '2030-01-07');
  assert.equal(monthStart('2030-01-13'), '2030-01-01');
});
test('password indicators cover unicode and UTF-8 byte limits', () => {
  const valid = value => passwordChecks(value).every(([,ok]) => ok);
  assert.equal(valid('Fictional!123'), true);
  assert.equal(valid('Fictional1234'), false);
  assert.equal(valid('A1!' + '界'.repeat(24)), false);
  assert.equal(valid('Äfictional!123'), true);
});
test('core text and action tokens meet 4.5:1 contrast in both themes', () => {
  const css = readFileSync(new URL('../src/styles.css', import.meta.url), 'utf8');
  const blocks = [css.match(/:root\s*\{([^}]+)\}/)[1], css.match(/:root\[data-theme="dark"\]\s*\{([^}]+)\}/)[1]];
  const luminance = rgb => rgb.map(v => {
    const c = v / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  }).reduce((sum, c, i) => sum + c * [0.2126,0.7152,0.0722][i], 0);
  const contrast = (a,b) => {
    const x = luminance(a), y = luminance(b);
    return (Math.max(x,y) + 0.05) / (Math.min(x,y) + 0.05);
  };
  for (const block of blocks) {
    const tokens = Object.fromEntries([...block.matchAll(/--([\w-]+):\s*(\d+)\s+(\d+)\s+(\d+)\s*;/g)]
      .map(([,name,...values]) => [name, values.map(Number)]));
    for (const [fg,bg] of [['ink','canvas'],['ink','surface'],['muted','surface'],['link','surface'],
      ['link','tint'],['danger','danger-bg'],['primary',null]]) {
      const ratio = contrast(tokens[fg], bg ? tokens[bg] : [255,255,255]);
      assert.ok(ratio >= 4.5, fg + ' on ' + (bg || 'white') + ' contrast ' + ratio.toFixed(2));
    }
  }
});
