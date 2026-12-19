export function dateKey(value, zone) {
  const parts = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {timeZone:zone,year:'numeric',month:'2-digit',day:'2-digit'})
    .formatToParts(new Date(value)).map(x => [x.type,x.value]));
  return parts.year + '-' + parts.month + '-' + parts.day;
}
export function addDays(key, n) {
  const date = new Date(key + 'T12:00:00Z');
  date.setUTCDate(date.getUTCDate() + n);
  return date.toISOString().slice(0,10);
}
export const monthStart = key => key.slice(0,7) + '-01';
export function weekStart(key) {
  const day = new Date(key + 'T12:00:00Z').getUTCDay();
  return addDays(key, -((day + 6) % 7));
}
