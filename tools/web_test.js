// Tarayıcı sürümünü gerçek dokunuş olaylarıyla oynar: node tools/web_test.js [ekran görüntüsü klasörü]
const { chromium, devices } = require('playwright'), path = require('path'), fs = require('fs');
const shots = process.argv[2] || path.join(__dirname, '../build/webshots');
fs.mkdirSync(shots, { recursive: true });
(async () => {
  const browser = await chromium.launch(), errors = [];
  const sizes = { telefon: { width: 412, height: 860 }, kucuk: { width: 360, height: 560 }, masaustu: { width: 1280, height: 720 } };
  const run = async (name, viewport, from, levels) => {
    const page = await (await browser.newContext({ viewport, hasTouch: true, deviceScaleFactor: 1 })).newPage();
    page.on('pageerror', e => errors.push(name + ': ' + e.message));
    page.on('console', m => m.type() === 'error' && errors.push(name + ': ' + m.text()));
    await page.goto('file://' + path.join(__dirname, '../build/web/index.html'));
    await page.waitForTimeout(700);
    await page.screenshot({ path: `${shots}/${name}-menu.png` });
    const S = f => page.evaluate(f);
    const tap = async k => { const b = await page.evaluate(k => { const b = kivrim.state.box[k]; return [b.x + b.w / 2, b.y + b.h / 2]; }, k); await page.mouse.click(...b); };
    const draw = async pts => {
      const g = await S(() => { const s = kivrim.state; return [s.scale, s.offX, s.offY]; });
      const q = pts.map(([x, y]) => [g[1] + x * g[0], g[2] + y * g[0]]);
      await page.mouse.move(...q[0]); await page.mouse.down();
      for (const p of q.slice(1)) await page.mouse.move(...p, { steps: 3 });
      return () => page.mouse.up();
    };
    if (from) {
      await tap('all');
      const b = await page.evaluate(i => { const b = kivrim.state.box.cards[i]; return [b.x + b.w / 2, b.y + b.h / 2]; }, from);
      await page.mouse.click(...b);
    } else await tap('play');
    if (!levels) { await page.waitForTimeout(500); await page.screenshot({ path: `${shots}/${name}-oyun.png` }); return; }
    // Kaybetme ve ipucu
    await (await draw([[80, 1900], [80, 1600]]))();
    await page.waitForFunction(() => kivrim.state.losses === 1, null, { timeout: 15000 });
    for (let i = from; i < levels; i++) {
      await page.waitForFunction(i => kivrim.state.level === i, i);
      await page.waitForTimeout(400);
      const sol = await S(() => { const s = kivrim.state.sim.level.solution; return s.flatMap((v, i) => i % 2 ? [] : [[v, s[i + 1]]]); });
      const up = await draw(sol);
      await page.screenshot({ path: `${shots}/${name}-${i + 1}-cizim.png` });
      await up();
      await page.waitForFunction(() => kivrim.state.sim.state === 'WON' || kivrim.state.sim.state === 'LOST', null, { timeout: 20000 });
      const st = await S(() => kivrim.state.sim.state);
      if (st !== 'WON') errors.push(`bölüm ${i + 1}: ${st}`);
      await page.waitForTimeout(1500);
      await page.screenshot({ path: `${shots}/${name}-${i + 1}-son.png` });
      await page.waitForFunction(() => kivrim.state.winAge > 2);
      await tap('next');
    }
    await page.waitForTimeout(600);
    if (levels === 30) await page.screenshot({ path: `${shots}/${name}-bitti.png` });
    if (await S(() => kivrim.state.store.completed) !== levels) errors.push('ilerleme eksik');
  };
  await Promise.all([...[0, 6, 12, 18, 24].map(k => run('telefon', sizes.telefon, k, k + 6)), run('kucuk', sizes.kucuk), run('masaustu', sizes.masaustu)]);
  await browser.close();
  console.log(errors.length ? 'HATA\n' + errors.join('\n') : '30 bölüm tarayıcıda tamamlandı');
  process.exit(errors.length ? 1 : 0);
})();
