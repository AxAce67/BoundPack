// End-to-end test: starts a real Paper server and lets a mineflayer bot use the backpack.
// Checks saving, blocked items, crash safety (no duplication), shared viewing and death drops.
// Run it through scripts/e2e-test.sh, which prepares the server.
// usage: node e2e.js <serverDir> <java> <botVersion>
const { spawn } = require('child_process');
const mineflayer = require('mineflayer');
const [dir, java, version] = process.argv.slice(2);
const PORT = 25620;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let server, log = '';
const results = [];
const check = (name, ok, detail = '') => { results.push([name, ok]); console.log(`${ok ? 'PASS' : 'FAIL'} ${name} ${detail}`); };

function startServer() {
  log = '';
  server = spawn(java, ['-Xms1G', '-Xmx1G', '-Duser.language=en', '-jar', 'paper.jar', 'nogui'], { cwd: dir });
  server.stdout.on('data', (d) => { log += d; });
  server.stderr.on('data', (d) => { log += d; });
  return waitLog(/Done \(/, 240000);
}
async function waitLog(re, timeout = 20000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) { if (re.test(log)) return true; await sleep(200); }
  throw new Error('timeout waiting for ' + re);
}
const cmd = (c) => server.stdin.write(c + '\n');

async function join(name = 'Tester') {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: PORT, username: name, version, auth: 'offline' });
  await new Promise((res, rej) => { bot.once('spawn', res); bot.once('kicked', (r) => rej(new Error('kicked ' + r))); bot.once('error', rej); });
  await sleep(1500);
  return bot;
}
async function openPack(bot) {
  const opened = new Promise((res) => bot.once('windowOpen', res));
  bot.chat('/bp');
  const w = await Promise.race([opened, sleep(5000).then(() => null)]);
  if (!w) throw new Error('backpack did not open');
  await sleep(500);
  return w;
}
const atLeast = (v, min) => {
  const a = v.split('.').map(Number), b = min.split('.').map(Number);
  for (let i = 0; i < 3; i++) { if ((a[i] || 0) !== (b[i] || 0)) return (a[i] || 0) > (b[i] || 0); }
  return true;
};
// The backpack item is a bundle from 1.21.2 on, a chest before.
const OPENER = atLeast(version, '1.21.2') ? 'bundle' : 'chest';
const count = (slots, name) => slots.filter((s) => s && s.name === name).reduce((a, s) => a + s.count, 0);
const top = (w) => w.slots.slice(0, w.inventoryStart);
const bottom = (w) => w.slots.slice(w.inventoryStart);
async function shiftClick(bot, w, slot) { await bot.clickWindow(slot, 0, 1); await sleep(400); }
async function quit(bot) { bot.quit(); await sleep(2000); }

(async () => {
  try {
    await startServer();
    let bot = await join();
    cmd('op Tester'); cmd('clear Tester'); await sleep(500);
    cmd('give Tester diamond 5'); cmd('bp give Tester'); await sleep(1500);

    // 1. put diamonds in, rejoin, still there
    let w = await openPack(bot);
    check('backpack opens with 27 slots', w.inventoryStart === 27, `(got ${w.inventoryStart})`);
    let slot = w.slots.findIndex((s, i) => i >= w.inventoryStart && s && s.name === 'diamond');
    await shiftClick(bot, w, slot);
    check('diamonds moved into the backpack', count(top(w), 'diamond') === 5 && count(bottom(w), 'diamond') === 0);

    // 2. the opener item must not go in
    const opener = w.slots.findIndex((s, i) => i >= w.inventoryStart && s && s.name === OPENER);
    if (opener >= 0) await shiftClick(bot, w, opener);
    check(`opener item (${OPENER}) cannot be put in`, opener >= 0 && count(top(w), OPENER) === 0 && count(bottom(w), OPENER) === 1,
      `(slot ${opener}, backpack ${count(top(w), OPENER)}, inventory ${count(bottom(w), OPENER)})`);
    bot.closeWindow(w); await sleep(800);
    await quit(bot);

    bot = await join();
    w = await openPack(bot);
    check('contents kept after rejoining', count(top(w), 'diamond') === 5, `(backpack ${count(top(w), 'diamond')})`);

    // 3. take them out, then kill the server before any save: nothing may be duplicated
    slot = w.slots.findIndex((s, i) => i < w.inventoryStart && s && s.name === 'diamond');
    await shiftClick(bot, w, slot);
    check('diamonds taken out', count(bottom(w), 'diamond') === 5);
    await sleep(300);
    server.kill('SIGKILL'); await sleep(3000);
    bot.end();

    await startServer();
    bot = await join();
    w = await openPack(bot);
    const inPack = count(top(w), 'diamond'), inInv = count(bottom(w), 'diamond');
    check('no duplication after a crash', inPack + inInv === 5, `(backpack ${inPack} + inventory ${inInv})`);
    bot.closeWindow(w); await sleep(500);

    // Bundle insertion (right click onto the backpack bundle) is not tested here: the bot library cannot
    // put items into any bundle, so such a check would pass either way.
    log = '';
    cmd('recipe give Tester boundpack:backpack'); await sleep(800);
    check('crafting recipe is registered', !/Unknown recipe|Incorrect argument/i.test(log));

    // 4. owner and admin look at the same backpack: one shared inventory, no double take
    cmd('op Admin');
    const admin = await join('Admin');
    cmd('op Admin'); await sleep(500);
    w = await openPack(bot);
    const adminOpened = new Promise((res) => admin.once('windowOpen', res));
    admin.chat('/bp open Tester');
    const aw = await Promise.race([adminOpened, sleep(5000).then(() => null)]);
    await sleep(500);
    check('admin can open the backpack', !!aw && count(top(aw), 'diamond') === 5);
    if (aw) {
      const s2 = aw.slots.findIndex((s, i) => i < aw.inventoryStart && s && s.name === 'diamond');
      await shiftClick(admin, aw, s2);
      await sleep(500);
      check('both see the same contents', count(top(bot.currentWindow || w), 'diamond') === 0 && count(bottom(aw), 'diamond') === 5,
        `(owner sees ${count(top(bot.currentWindow || w), 'diamond')}, admin took ${count(bottom(aw), 'diamond')})`);
      admin.closeWindow(aw); await sleep(300);
    }
    bot.closeWindow(w); await sleep(500);
    cmd('clear Admin'); cmd('give Tester diamond 3'); await sleep(500);
    await quit(admin);

    // 5. on-death: drop puts the contents on the ground and empties the backpack
    cmd('kill @e[type=item]');
    const cfgPath = require('path').join(dir, 'plugins/BoundPack/config.yml');
    const fs = require('fs');
    fs.writeFileSync(cfgPath, fs.readFileSync(cfgPath, 'utf8').replace('on-death: keep', 'on-death: drop'));
    cmd('bp reload'); await sleep(800);
    w = await openPack(bot);
    slot = w.slots.findIndex((s, i) => i >= w.inventoryStart && s && s.name === 'diamond');
    await shiftClick(bot, w, slot);
    bot.closeWindow(w); await sleep(500);
    cmd('gamerule keepInventory false'); cmd('kill Tester'); await sleep(1500);
    if (bot.health <= 0 || bot.isAlive === false) { bot.respawn(); }
    await sleep(2000);
    log = '';
    cmd('execute if entity @e[type=item,nbt={Item:{id:"minecraft:diamond"}}]'); await sleep(800);
    const dropped = /Test passed[.,] [Cc]ount: (\d+)/.exec(log);
    cmd('clear Tester minecraft:diamond 0'); await sleep(800);
    const held = /Found (\d+) matching item/.exec(log);
    const pickedUp = held ? Number(held[1]) : 0;
    check('backpack contents dropped on death', !!dropped || pickedUp === 3,
      dropped ? `(${dropped[1]} stack(s) on the ground)` : `(${pickedUp} picked up again)`);
    w = await openPack(bot);
    check('backpack empty after death', count(top(w), 'diamond') === 0);
    bot.closeWindow(w); await sleep(500);

    // 6. auto-pickup: with a full inventory, picked up items go into the backpack
    bot.chat('/bp pickup on'); await sleep(500);
    cmd('clear Tester minecraft:diamond'); cmd('give Tester stone 2304'); await sleep(800);
    cmd('give Tester diamond 3'); await sleep(2500);
    w = await openPack(bot);
    check('auto-pickup puts items into the backpack', count(top(w), 'diamond') === 3, `(${count(top(w), 'diamond')} in the backpack)`);
    bot.closeWindow(w); await sleep(500);
    await quit(bot);

    const errors = (log.match(/Exception|SEVERE|\[ERROR\]/g) || []).length;
    check('no errors in the log', errors === 0, `(${errors})`);
  } catch (e) {
    check('test ran to the end', false, e.message);
  } finally {
    if (server && server.exitCode === null) { cmd('stop'); await sleep(8000); server.kill('SIGKILL'); }
    const failed = results.filter(([, ok]) => !ok).length;
    console.log(failed === 0 ? 'ALL PASSED' : `${failed} FAILED`);
    process.exit(failed === 0 ? 0 : 1);
  }
})();
