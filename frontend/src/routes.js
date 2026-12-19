export const navigationEntries = [
  ['/dashboard','Dashboard','dashboard'], ['/skills','Discover Skills','book'],
  ['/discover','Discover People','users'], ['/matches','Recommended Matches','sparkles'],
  ['/skills/teach','My Skills','layers'], ['/exchanges','Exchange Requests','requests'],
  ['/sessions','Learning Sessions','book'], ['/sessions/calendar','Calendar','calendar'],
  ['/reviews','Reviews','star'], ['/notifications','Notifications','bell'],
  ['/profile','Profile','user'], ['/settings','Settings','settings'],
];
export function activeEntry(path) {
  if (path.startsWith('/skills/teach') || path.startsWith('/skills/learn')) return '/skills/teach';
  if (path.startsWith('/sessions/calendar')) return '/sessions/calendar';
  if (path.startsWith('/sessions')) return '/sessions';
  if (path.startsWith('/exchanges')) return '/exchanges';
  if (path.startsWith('/reviews')) return '/reviews';
  if (path.startsWith('/notifications/preferences') || path.startsWith('/settings')) return '/settings';
  if (path.startsWith('/profile') || path === '/availability') return '/profile';
  if (path.startsWith('/users/')) return '/discover';
  return navigationEntries.find(([p]) => p === path)?.[0];
}
export function notificationDestination(n) {
  const id = value => /^\d+$/.test(String(value)) && Number(value) > 0 ? String(value) : null;
  const resource = id(n.resourceId);
  if (n.resourceType === 'SESSION' && resource) return '/sessions/' + resource;
  if (n.resourceType === 'EXCHANGE' && resource) return '/exchanges/' + resource;
  if (n.type === 'REVIEW_RECEIVED') return '/reviews/received';
  if (n.resourceType === 'REVIEW' || n.type?.startsWith('REVIEW_')) return '/reviews';
  if (id(n.sessionId)) return '/sessions/' + id(n.sessionId);
  if (id(n.exchangeId)) return '/exchanges/' + id(n.exchangeId);
  return '/notifications';
}
