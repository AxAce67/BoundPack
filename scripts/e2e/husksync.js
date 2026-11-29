// Cross-server test with HuskSync: two Paper servers share MySQL and Redis, and a bot moves its
// backpack between them. Checks that the contents travel with the player and are never duplicated,
// including when the player leaves right after a change and when a server is killed.
// usage: node husksync.js <serverDirA> <serverDirB> <java> <botVersion>
const { spawn } = require('child_process');
const mineflayer = require('mineflayer');
const [dirA, dirB, java, version] = process.argv.slice(2);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const results = [];
const check = (name, ok, detail = '') => { results.push(ok); console.log(`${ok ? 'PASS' : 'FAIL'} ${name} ${detail}`); };

const servers = {
  a: { dir: dirA, port: 25631, log: '' },
  b: { dir: dirB, port: 25632, log: '' },
};
async function waitLog(s, re, timeout = 240000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) { if (re.test(s.log)) return; await sleep(200); }
  throw new Error('timeout waiting for ' + re);
}
async function start(s) {
  s.log = '';
  s.proc = spawn(java, ['-Xms1G', '-Xmx1G', '-Duser.language=en', '-jar', 'paper.jar', 'nogui'], { cwd: s.dir });
  s.proc.stdout.on('data', (d) => { s.log += d; });
  s.proc.stderr.on('data', (d) => { s.log += d; });
  await waitLog(s, /Done \(/);
}
const cmd = (s, c) => s.proc.stdin.write(c + '\n');

async function join(s) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: s.port, username: 'Tester', version, auth: 'offline' });
  await new Promise((res, rej) => { bot.once('spawn', res); bot.once('kicked', (r) => rej(new Error('kicked ' + r))); bot.once('error', rej); });
  await sleep(3000); // HuskSync applies the data shortly after joining
  return bot;
}
async function openPack(bot) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const opened = new Promise((res) => bot.once('windowOpen', res));
    bot.chat('/bp');
    const w = await Promise.race([opened, sleep(3000).then(() => null)]);
    if (w) { await sleep(500); return w; }
  }
  throw new Error('backpack did not open');
}
const count = (slots, name) => slots.filter((s) => s && s.name === name).reduce((a, s) => a + s.count, 0);
const top = (w) => w.slots.slice(0, w.inventoryStart);
const bottom = (w) => w.slots.slice(w.inventoryStart);
const shift = async (bot, w, slot) => { await bot.clickWindow(slot, 0, 1); await sleep(300); };
async function totals(s) {
  const bot = await join(s);
  const w = await openPack(bot);
  const t = { pack: count(top(w), 'diamond'), inv: count(bottom(w), 'diamond') };
  bot.closeWindow(w); await sleep(300);
  return { bot, ...t };
}
const leave = async (bot) => { bot.quit(); await sleep(1500); };

(async () => {
  try {
    await Promise.all([start(servers.a), start(servers.b)]);
    for (const s of Object.values(servers)) { cmd(s, 'op Tester'); }

    // 1. fill the backpack on A, move to B
    let bot = await join(servers.a);
    cmd(servers.a, 'clear Tester'); cmd(servers.a, 'give Tester diamond 5'); await sleep(1000);
    let w = await openPack(bot);
    await shift(bot, w, w.slots.findIndex((s, i) => i >= w.inventoryStart && s && s.name === 'diamond'));
    bot.closeWindow(w); await sleep(500);
    await leave(bot);
    let t = await totals(servers.b);
    check('contents follow the player to server B', t.pack === 5 && t.inv === 0, `(backpack ${t.pack}, inventory ${t.inv})`);

    // 2. take them out on B and leave right away, without closing the backpack
    w = await openPack(t.bot);
    bot = t.bot;
    await shift(bot, w, w.slots.findIndex((s, i) => i < w.inventoryStart && s && s.name === 'diamond'));
    bot.quit(); await sleep(1500);
    t = await totals(servers.a);
    check('leaving right after a change: nothing lost or duplicated', t.pack + t.inv === 5 && t.inv === 5,
      `(backpack ${t.pack}, inventory ${t.inv})`);

    // 3. put them back on A, then kill B's counterpart: kill A right after the change
    bot = t.bot;
    w = await openPack(bot);
    await shift(bot, w, w.slots.findIndex((s, i) => i >= w.inventoryStart && s && s.name === 'diamond'));
    await sleep(200);
    servers.a.proc.kill('SIGKILL'); await sleep(3000);
    bot.end();
    t = await totals(servers.b);
    check('server A killed after a change: nothing duplicated', t.pack + t.inv === 5,
      `(backpack ${t.pack}, inventory ${t.inv})`);
    await leave(t.bot);

    for (const s of Object.values(servers)) {
      const errors = (s.log.match(/Exception|SEVERE|\[ERROR\]/g) || []).length;
      check(`no errors in the log of server ${s === servers.a ? 'A' : 'B'}`, errors === 0, `(${errors})`);
    }
  } catch (e) {
    check('test ran to the end', false, e.message);
  } finally {
    for (const s of Object.values(servers)) {
      if (s.proc && s.proc.exitCode === null) { cmd(s, 'stop'); }
    }
    await sleep(10000);
    for (const s of Object.values(servers)) { if (s.proc && s.proc.exitCode === null) s.proc.kill('SIGKILL'); }
    const failed = results.filter((ok) => !ok).length;
    console.log(failed === 0 ? 'ALL PASSED' : `${failed} FAILED`);
    process.exit(failed === 0 ? 0 : 1);
  }
})();
