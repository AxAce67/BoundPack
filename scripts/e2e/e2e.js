// End-to-end test: starts a real Paper server and lets a mineflayer bot use the backpack.
// Checks saving, blocked items, crash safety (no duplication), shared viewing and death drops.
// Run it through scripts/e2e-test.sh, which prepares the server.
// usage: node e2e.js <serverDir> <java> <botVersion>
const { spawn } = require('child_process');
const mineflayer = require('mineflayer');
const fs = require('fs');
const [dir, java, version] = process.argv.slice(2);
const PORT = Number(process.env.E2E_PORT || 25620);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let server, log = '';
const results = [];
const check = (name, ok, detail = '') => { results.push([name, ok]); console.log(`${ok ? 'PASS' : 'FAIL'} ${name} ${detail}`); };

async function startServer() {
  log = '';
  server = spawn(java, ['-Xms1G', '-Xmx1G', '-Duser.language=en', '-jar', 'paper.jar', 'nogui'], { cwd: dir });
  server.stdout.on('data', (d) => { log += d; });
  server.stderr.on('data', (d) => { log += d; });
  await waitLog(/Done \(/, 240000);
  // A forced restart can discard unsaved game rules. Set them before each login.
  calm();
}
async function waitLog(re, timeout = 20000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) { if (re.test(log)) return true; await sleep(200); }
  throw new Error('timeout waiting for ' + re);
}
const cmd = (c) => server.stdin.write(c + '\n');

// The rule for natural spawning has another name from 1.21.11 on; the server ignores the one it does not know.
const calm = () => { cmd('gamerule doMobSpawning false'); cmd('gamerule spawn_mobs false'); cmd('kill @e[type=!player,type=!item,type=!text_display]'); };

async function join(name = 'Tester') {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: PORT, username: name, version, auth: 'offline' });
  await new Promise((res, rej) => { bot.once('spawn', res); bot.once('kicked', (r) => rej(new Error('kicked ' + r))); bot.once('error', rej); });
  await sleep(1500);
  return bot;
}
// The bot library sometimes misses a window on older versions, so opening is retried.
async function openPack(bot) {
  for (let attempt = 0; attempt < 3; attempt++) {
    const opened = new Promise((res) => bot.once('windowOpen', res));
    bot.chat('/bp');
    const w = await Promise.race([opened, sleep(4000).then(() => null)]);
    if (w) { await sleep(500); return w; }
  }
  throw new Error('backpack did not open');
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
/** Where an item is in the player's own part of the window. A slow server may still be handing it out, so this waits. */
async function whereIs(w, name) {
  for (let i = 0; ; i++) {
    const slot = w.slots.findIndex((s, at) => at >= w.inventoryStart && s && s.name === name);
    if (slot >= 0 || i === 25) return slot;
    await sleep(200);
  }
}
async function shiftClick(bot, w, slot) {
  if (slot < 0) throw new Error(`nothing to click at ${new Error().stack.split('\n')[2].trim()}, the window has ${w.slots.map((s, i) => s && `${i}:${s.name}`).filter(Boolean).join(' ')}`);
  await bot.clickWindow(slot, 0, 1); await sleep(400);
}
async function quit(bot) { bot.quit(); await sleep(2000); }
const plainLog = () => log.replace(/\x1b\[[0-9;]*m/g, '');
async function ask(c, re, wait = 800) { log = ''; cmd(c); await sleep(wait); return re.exec(plainLog()); }

(async () => {
  try {
    await startServer();
    let bot = await join();
    cmd('op Tester'); cmd('clear Tester'); await sleep(500);
    cmd('give Tester diamond 5'); cmd('bp give Tester'); await sleep(1500);
    // Otherwise the item says it is an empty bundle.
    if (OPENER === 'bundle') check('the item does not show a bundle\'s own text',
      !!await ask('data get entity Tester Inventory', /hide_additional_tooltip|hidden_components[^\]]*bundle_contents/));

    // 1. put diamonds in, rejoin, still there
    let w = await openPack(bot);
    check('backpack opens with 27 slots', w.inventoryStart === 27, `(got ${w.inventoryStart})`);
    let slot = await whereIs(w, 'diamond');
    await shiftClick(bot, w, slot);
    check('diamonds moved into the backpack', count(top(w), 'diamond') === 5 && count(bottom(w), 'diamond') === 0);

    // 1b. asking for the backpack while it is open must not split it into two copies
    const again = new Promise((res) => bot.once('windowOpen', res));
    bot.chat('/bp');
    w = (await Promise.race([again, sleep(3000).then(() => null)])) || bot.currentWindow; await sleep(500);
    await shiftClick(bot, w, w.slots.findIndex((s, i) => i < w.inventoryStart && s && s.name === 'diamond'));
    bot.closeWindow(w); await sleep(500);
    w = await openPack(bot);
    check('opening it twice does not duplicate items', count(top(w), 'diamond') === 0 && count(bottom(w), 'diamond') === 5,
      `(backpack ${count(top(w), 'diamond')}, inventory ${count(bottom(w), 'diamond')})`);
    await shiftClick(bot, w, await whereIs(w, 'diamond'));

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
    
    fs.writeFileSync(cfgPath, fs.readFileSync(cfgPath, 'utf8').replace('on-death: keep', 'on-death: drop'));
    cmd('bp reload'); await sleep(800);
    // a file with a mistake in it is refused; that "drop" stayed shows below
    const good = fs.readFileSync(cfgPath, 'utf8');
    fs.writeFileSync(cfgPath, good + '\nbroken: "\n'); log = '';
    cmd('bp reload'); await sleep(800);
    check('settings with a mistake are not loaded', /Not reloaded: there is a mistake/.test(log) && /config\.yml has a mistake/.test(log));
    fs.writeFileSync(cfgPath, good);
    w = await openPack(bot);
    slot = await whereIs(w, 'diamond');
    await shiftClick(bot, w, slot);
    bot.closeWindow(w); await sleep(500);
    // die on a stone platform away from the spawn point: nothing can burn or fall into a cave, and the
    // respawned bot does not pick the drops up again
    const here = bot.entity.position;
    const px = Math.floor(here.x) + 20, pz = Math.floor(here.z) + 20;
    // the world's respawn point can be far from here, and drops in a chunk that is not loaded cannot be seen
    const area = `${px - 8} ${pz - 8} ${px + 8} ${pz + 8}`;
    cmd(`forceload add ${area}`); await sleep(500);
    cmd(`fill ${px - 2} 200 ${pz - 2} ${px + 2} 200 ${pz + 2} minecraft:stone`); await sleep(500);
    cmd(`tp Tester ${px} 201 ${pz}`); await sleep(1500);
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
    cmd(`forceload remove ${area}`);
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
    const at = bot.entity.position;
    cmd(`summon item ${at.x} ${at.y} ${at.z} {Item:{id:"minecraft:apple",count:3},Owner:[I;1,2,3,4],PickupDelay:0s}`); await sleep(1500);
    w = await openPack(bot);
    check('auto-pickup leaves items for someone else', count(top(w), 'apple') === 0);
    bot.closeWindow(w); await sleep(300); cmd('kill @e[type=item]');
    bot.chat('/bp pickup off'); await sleep(300);

    const cfg = (from, to) => fs.writeFileSync(cfgPath, fs.readFileSync(cfgPath, 'utf8').replace(from, to));
    const tryOpen = async () => {
      const opened = new Promise((res) => bot.once('windowOpen', res));
      bot.chat('/bp');
      return Promise.race([opened, sleep(2500).then(() => null)]);
    };

    // 7. sort merges and orders the contents
    cmd('clear Tester'); await sleep(300);
    w = await openPack(bot);
    for (const s of top(w).map((x, i) => (x ? i : -1)).filter((i) => i >= 0)) { await shiftClick(bot, w, s); }
    bot.closeWindow(w); await sleep(300);
    cmd('clear Tester'); cmd('give Tester stone 5'); cmd('give Tester dirt 10'); await sleep(500);
    w = await openPack(bot);
    for (const name of ['stone', 'dirt']) {
      await shiftClick(bot, w, await whereIs(w, name));
    }
    bot.closeWindow(w); await sleep(300);
    cmd('give Tester dirt 20'); await sleep(300);
    w = await openPack(bot);
    await shiftClick(bot, w, await whereIs(w, 'dirt'));
    bot.closeWindow(w); await sleep(300);
    bot.chat('/bp sort'); await sleep(800);
    w = await openPack(bot);
    const first = top(w)[0], second = top(w)[1];
    check('sort merges and orders the contents', first && first.name === 'dirt' && first.count === 30 && second && second.name === 'stone',
      `(${first ? first.name + ' ' + first.count : '-'}, ${second ? second.name : '-'})`);
    bot.closeWindow(w); await sleep(300);

    // 7b. automatic sorting: only for players who switched it on, and what it did is stored
    cmd('clear Tester'); cmd('give Tester apple 3'); await sleep(500);
    w = await openPack(bot);
    await shiftClick(bot, w, await whereIs(w, 'apple'));
    bot.closeWindow(w); await sleep(300);
    const order = () => top(w).filter(Boolean).map((x) => `${x.name} ${x.count}`).join(', ');
    w = await openPack(bot);
    check('without automatic sorting items stay where they are', order() === 'dirt 30, stone 5, apple 3', `(${order()})`);
    bot.closeWindow(w); await sleep(300);
    bot.chat('/bp sort auto on'); await sleep(500);
    w = await openPack(bot);
    check('automatic sorting sorts when opened', order() === 'apple 3, dirt 30, stone 5', `(${order()})`);
    bot.closeWindow(w); await sleep(300);
    bot.chat('/bp sort auto off'); await sleep(500);
    w = await openPack(bot);
    check('the sorted order is stored', order() === 'apple 3, dirt 30, stone 5', `(${order()})`);
    bot.closeWindow(w); await sleep(300);

    // 8. upgrades make the backpack larger
    cfg('upgrades:\n  enabled: false', 'upgrades:\n  enabled: true');
    cmd('bp reload'); await sleep(800);
    cmd('xp set Tester 15 levels'); cmd('give Tester iron_ingot 16'); await sleep(500);
    bot.chat('/bp upgrade confirm'); await sleep(1000);
    w = await openPack(bot);
    check('upgrades make the backpack larger', w.inventoryStart === 36 && (await ask('clear Tester minecraft:iron_ingot 0', /Found/)) === null,
      `(${w.inventoryStart} slots)`);
    bot.closeWindow(w); await sleep(300);

    // 9. disabled worlds
    cfg('disabled-worlds: []', 'disabled-worlds: [world]');
    cmd('bp reload'); await sleep(800);
    w = await tryOpen();
    check('cannot open in a disabled world', !w);
    if (w) { bot.closeWindow(w); await sleep(300); }
    cfg('disabled-worlds: [world]', 'disabled-worlds: []');

    // 10. not right after fighting another player
    cfg('combat-seconds: 0', 'combat-seconds: 4');
    cmd('bp reload'); await sleep(800);
    const fighter = await join('Admin');
    // A melee packet can miss when the bots are still synchronizing after a teleport.
    // Apply a player attack on the server and verify the hit before checking the lock.
    log = '';
    cmd('damage Tester 1 minecraft:player_attack by Admin');
    await waitLog(/Applied 1(?:\.0+)? damage to Tester/, 3000);
    const combatMessages = [];
    const collectCombat = m => combatMessages.push(m);
    bot.on('messagestr', collectCombat);
    w = await tryOpen();
    bot.off('messagestr', collectCombat);
    check('cannot open right after a fight', !w && combatMessages.some(m => m.includes('while fighting')),
      combatMessages.join(' | '));
    if (w) { bot.closeWindow(w); await sleep(300); }
    await sleep(4500);
    w = await tryOpen();
    check('can open again after combat-seconds', !!w);
    if (w) { bot.closeWindow(w); await sleep(300); }
    await quit(fighter);
    cfg('combat-seconds: 4', 'combat-seconds: 0');

    // 11. pages: each page keeps its own items; the button row is never stored or taken
    cfg('pages: 1', 'pages: 2');
    cmd('bp reload'); await sleep(800);
    cmd('clear Tester'); await sleep(300);
    w = await openPack(bot);
    for (const s of top(w).map((x, i) => (x && !['gray_stained_glass_pane', 'arrow', 'paper'].includes(x.name) ? i : -1)).filter((i) => i >= 0)) {
      await shiftClick(bot, w, s);
    }
    bot.closeWindow(w); await sleep(300);
    cmd('clear Tester'); cmd('give Tester diamond 4'); cmd('give Tester emerald 6'); await sleep(500);
    w = await openPack(bot);
    const itemRows = w.inventoryStart - 9;
    await shiftClick(bot, w, await whereIs(w, 'diamond'));
    await bot.clickWindow(itemRows + 8, 0, 0); await sleep(800);              // next page
    const pw = bot.currentWindow || w;
    await shiftClick(bot, pw, await whereIs(pw, 'emerald'));
    await bot.clickWindow(itemRows + 4, 0, 0); await sleep(500);              // try to take the page label
    const tookButton = bot.inventory.items().some((x) => x.name === 'paper' || x.name === 'gray_stained_glass_pane');
    bot.closeWindow(pw); await sleep(500);
    w = await openPack(bot);
    const page1 = count(top(w).slice(0, itemRows), 'diamond');
    await bot.clickWindow(itemRows + 8, 0, 0); await sleep(800);
    const w2 = bot.currentWindow || w;
    const page2 = count(top(w2).slice(0, itemRows), 'emerald');
    const storedButtons = top(w2).slice(0, itemRows).some((x) => x && ['gray_stained_glass_pane', 'arrow', 'paper'].includes(x.name));
    check('each page keeps its own items', page1 === 4 && page2 === 6, `(page 1: ${page1} diamonds, page 2: ${page2} emeralds)`);
    check('page buttons cannot be taken or stored', !tookButton && !storedButtons);
    bot.closeWindow(w2); await sleep(300);

    // 12. search: the page of an item by its name, and opening at that page
    const told = []; bot.on('messagestr', (m) => told.push(m));
    const heard = async (chat, re, wait = 1200) => {
      told.length = 0; bot.chat(chat);
      for (let t = 0; t < wait && !told.some((l) => re.test(l)); t += 200) await sleep(200);
      return told.some((l) => re.test(l));
    };
    check('search names the page', await heard('/bp find emer', /×6.*Page 2/), `(${told.join(' | ')})`);
    check('search finds nothing that is not there', await heard('/bp find oak log', /There is no oak log/), `(${told.join(' | ')})`);
    check('search in Japanese', await heard('/bp find だいや', /×4.*Page 1/, 60000), `(${told.join(' | ')})`);
    cmd('give Tester emerald 1'); await sleep(500);
    bot.setQuickBarSlot(bot.inventory.items().find((x) => x.name === 'emerald').slot - 36); await sleep(300);
    check('search for what is in the hand', await heard('/bp find', /×6.*Page 2/), `(${told.join(' | ')})`);
    const atPage = new Promise((res) => bot.once('windowOpen', res));
    bot.chat('/bp 2'); await Promise.race([atPage, sleep(4000)]); await sleep(800);
    const w3 = bot.currentWindow;
    check('/bp 2 opens the second page', !!w3 && count(top(w3).slice(0, itemRows), 'emerald') === 6 && count(top(w3).slice(0, itemRows), 'diamond') === 0);
    if (w3) bot.closeWindow(w3);
    await sleep(300);
    check('there is no page 3', await heard('/bp 3', /There is no page 3/), `(${told.join(' | ')})`);
    w = await openPack(bot);
    check('searching changed nothing', count(top(w).slice(0, itemRows), 'diamond') === 4);
    bot.closeWindow(w); await sleep(300);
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
