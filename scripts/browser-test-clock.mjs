// Test harness only. Production code never reads this storage key.
export async function installBrowserClock(command) {
  await command('Page.addScriptToEvaluateOnNewDocument', { source: `(() => {
    if (location.hostname !== '127.0.0.1') return;
    const realNow = Date.now.bind(Date);
    Date.now = () => {
      const value = sessionStorage.getItem('skillswap.test.now');
      return value ? Date.parse(value) : realNow();
    };
  })()` });
}
export async function updateBrowserClock(evaluate, instant) {
  await evaluate('sessionStorage.setItem("skillswap.test.now",' + JSON.stringify(instant) + '); true');
}
