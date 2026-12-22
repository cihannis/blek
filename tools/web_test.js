// Tarayıcı sürümünü dener: node tools/web_test.js [ekran görüntüsü klasörü]
//  1. 400 bölümün ipucu çizimi, sayfanın kendi kurallarıyla (küçük kaymalarla birlikte) kazanmalı.
//  2. Her gezegenden örnek bölümler gerçek dokunuşlarla oynanır, ekran görüntüsü alınır.
const { chromium } = require('playwright'), path = require('path'), fs = require('fs');
const shots = process.argv[2] || path.join(__dirname, '../build/webshots');
fs.mkdirSync(shots, { recursive: true });
const phone = { width: 412, height: 860 }, small = { width: 360, height: 560 }, desktop = { width: 1280, height: 720 };
(async () => {
  const browser = await chromium.launch(), errors = [];
  const open = async (name, viewport) => {
    const page = await (await browser.newContext({ viewport })).newPage();
    page.on('pageerror', e => errors.push(name + ': ' + e.message));
    page.on('console', m => m.type() === 'error' && errors.push(name + ': ' + m.text()));
    await page.goto('file://' + path.join(__dirname, '../build/web/index.html'));
    await page.waitForTimeout(600);
    await page.screenshot({ path: `${shots}/${name}-menu.png` });
    return page;
  };
  const tap = async (page, k, i) => {
    const b = await page.evaluate(([k, i]) => { const b = i == null ? kivrim.state.box[k] : kivrim.state.box[k][i]; return [b.x + b.w / 2, b.y + b.h / 2]; }, [k, i]);
    await page.mouse.click(...b);
    await page.waitForTimeout(400);
  };
  const rules = async () => {
    const page = await open('kurallar', phone);
    const bad = await page.evaluate(() => {
      const none = { launch() {}, star() {}, bounce() {}, portal() {}, win() {}, lost() {} }, bad = [];
      kivrim.LEVELS.forEach((st, s) => st.forEach((l, i) => {
        for (let k = 0; k < 9; k++) {
          const sim = new kivrim.Sim(l, none), ox = k % 3 - 1, oy = Math.floor(k / 3) - 1, p = l.solution;
          sim.begin(p[0] + ox, p[1] + oy, 0);
          for (let j = 2; j < p.length; j += 2) sim.drag(p[j] + ox, p[j + 1] + oy, j * 8);
          sim.end();
          while (sim.moving && sim.state !== 'WON') sim.advance();
          if (sim.state !== 'WON') { bad.push(`${s + 1}-${i + 1}`); break; }
        }
      }));
      return [kivrim.LEVELS.flat().length, bad];
    });
    if (bad[0] !== 400 || bad[1].length) errors.push('kurallar: ' + JSON.stringify(bad));
  };
  const stages = async list => {
    const page = await open('telefon' + list[0], phone);
    await tap(page, 'all');
    for (const s of list) for (const l of [0, 24, 49]) {
      await page.evaluate(() => { while (kivrim.state.screen !== 'MENU') dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' })); });
      await tap(page, 'planets', s);
      if (l === 24) await page.screenshot({ path: `${shots}/etap${s + 1}.png` });
      await tap(page, 'cards', l);
      const [pts, g] = await page.evaluate(() => { const s = kivrim.state, p = s.sim.level.solution; return [p.flatMap((v, i) => i % 2 ? [] : [[v, p[i + 1]]]), [s.scale, s.offX, s.offY]]; });
      const q = pts.map(([x, y]) => [g[1] + x * g[0], g[2] + y * g[0]]), tag = `${shots}/${s + 1}-${l + 1}`;
      await page.screenshot({ path: tag + '-hazir.png' });
      await page.mouse.move(...q[0]); await page.mouse.down();
      for (const p of q.slice(1)) await page.mouse.move(...p, { steps: 2 });
      await page.mouse.up();
      await page.waitForTimeout(700);
      await page.screenshot({ path: tag + '-ucus.png' });
      await page.waitForFunction(() => ['WON', 'LOST'].includes(kivrim.state.sim.state), null, { timeout: 20000 });
      if (await page.evaluate(() => kivrim.state.sim.state) !== 'WON') { errors.push(`${s + 1}-${l + 1} dokunuşla kaybetti`); continue; }
      await page.waitForFunction(() => kivrim.state.winAge > 2.4);
      if (l === 49) await page.screenshot({ path: tag + '-kazandi.png' });
      await tap(page, 'next');
      const st = await page.evaluate(() => [kivrim.state.screen, kivrim.state.stage, kivrim.state.level]);
      const want = l < 49 ? ['GAME', s, l + 1] : s < 7 ? ['STAGE', s + 1, 49] : ['MENU', 7, 49];
      if (String(st) !== String(want)) errors.push(`${s + 1}-${l + 1} sonrası ${st}`);
    }
    await page.reload();
    if (await page.evaluate(() => Math.max(...kivrim.state.store.done)) !== 50) errors.push('ilerleme saklanmadı');
  };
  const other = async (name, size) => {
    const page = await open(name, size);
    await tap(page, 'play');
    await page.screenshot({ path: `${shots}/${name}-oyun.png` });
    await tap(page, 'back');
    await page.screenshot({ path: `${shots}/${name}-etap.png` });
    await tap(page, 'cards', 5);
    if (await page.evaluate(() => kivrim.state.screen) !== 'STAGE') errors.push('kilitli bölüm açıldı');
  };
  const jobs = [rules(), stages([0, 1]), stages([2, 3]), stages([4, 5]), stages([6, 7]), other('kucuk', small), other('masaustu', desktop)];
  for (const r of await Promise.allSettled(jobs)) if (r.reason) errors.push(String(r.reason));
  await browser.close();
  console.log(errors.length ? 'HATA\n' + errors.join('\n') : 'Tarayıcı sürümü: 400 bölüm kazanılıyor, 24 bölüm dokunuşla oynandı');
  process.exit(errors.length ? 1 : 0);
})();
