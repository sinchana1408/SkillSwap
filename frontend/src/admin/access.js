export function isAdmin(user) {
  return Array.isArray(user?.roles) && user.roles.includes('ROLE_ADMIN');
}
export const adminEntries = [
  ['', 'Overview', 'dashboard'], ['users', 'Users', 'users'], ['categories', 'Categories', 'layers'],
  ['skills', 'Skills', 'book'], ['exchanges', 'Exchanges', 'requests'], ['sessions', 'Learning Sessions', 'calendar'],
  ['reviews', 'Reviews', 'star'], ['reports', 'Reports', 'shield'], ['announcements', 'Announcements', 'bell'],
  ['audit-logs', 'Audit Logs', 'clock'], ['settings', 'Admin Settings', 'settings'],
];
export function adminActive(path, entry) {
  const target = '/admin' + (entry ? '/' + entry : '');
  return entry ? path === target || path.startsWith(target + '/') : path === target || path === target + '/';
}

