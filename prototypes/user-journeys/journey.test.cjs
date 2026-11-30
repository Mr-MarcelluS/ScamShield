const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const { chromium } = require('playwright');
let server, browser, base;
before(async () => {
  const assets = { '/': ['index.html', 'text/html'], '/app.js': ['app.js', 'text/javascript'], '/style.css': ['style.css', 'text/css'] };
  server = http.createServer((req, res) => {
    const asset = assets[req.url];
    if (!asset) { res.writeHead(404).end(); return; }
    res.setHeader('Content-Type', asset[1]); res.end(fs.readFileSync(path.join(__dirname, asset[0])));
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
  browser = await chromium.launch({ headless: true });
});
after(async () => { await browser?.close(); await new Promise(resolve => server?.close(resolve)); });
async function pageFor(t) {
  const page = await browser.newPage({ viewport: { width: 390, height: 844 } });
  t.after(() => page.close()); await page.goto(base); return page;
}
async function keepExample(page) {
  await page.click('#review'); await page.click('#exposure-next');
  await page.locator('input[name="paid"][value="YES"]').check();
  await page.locator('#answers button').click(); await page.click('#keep');
}
test('no-signals copy does not guarantee safety and moves focus', async t => {
  const page = await pageFor(t);
  await page.selectOption('#scenario', 'no-signals'); await page.click('#review');
  assert.match(await page.locator('#result').innerText(), /This does not confirm safety/);
  assert.equal(await page.evaluate(() => document.activeElement.id), 'result-heading');
});
test('urgent financial help works without intake and precedes saving', async t => {
  const page = await pageFor(t); await page.click('#urgent');
  assert.equal(await page.locator('input[value="UNKNOWN"]:checked').count(), 4);
  await page.locator('input[name="paid"][value="YES"]').check(); await page.locator('#answers button').click();
  assert.match(await page.locator('#actions article').first().innerText(), /Contact your bank[\s\S]*1930/);
  assert.match(await page.locator('#actions').innerText(), /Not sure is different from no/);
  await page.click('#keep'); assert.match(await page.locator('#incident-summary').innerText(), /no message included/);
  await page.click('#export'); assert.equal(await page.locator('#include-original').isDisabled(), true);
});
test('original is opt-in, preview is exact, consent resets on reopening', async t => {
  const page = await pageFor(t); await keepExample(page); await page.click('#export');
  assert.equal(JSON.parse(await page.locator('#package').innerText()).originalFictionalMessage, undefined);
  assert.equal(await page.locator('#finish').isDisabled(), true);
  await page.locator('#include-original').check();
  assert.match(JSON.parse(await page.locator('#package').innerText()).originalFictionalMessage, /Fictional study message/);
  await page.locator('#consent').check(); await page.click('#finish');
  assert.match(await page.locator('#finished').innerText(), /Nothing was sent/);
  await page.click('#return-incident'); await page.click('#export');
  assert.equal(await page.locator('#consent').isChecked(), false);
  assert.equal(await page.locator('#include-original').isChecked(), false);
});
test('remove, reset and reload discard state; no storage or outbound requests', async t => {
  const page = await pageFor(t); const requests = []; const downloads = [];
  page.on('request', req => requests.push(req.url())); page.on('download', item => downloads.push(item));
  await keepExample(page); await page.click('#delete');
  assert.match(await page.locator('#incident-summary').innerText(), /No incident/);
  await page.click('#home'); await keepExample(page); await page.click('#reset'); await page.click('#incidents');
  assert.equal(await page.locator('#export').isDisabled(), true);
  await page.click('#home'); await keepExample(page); await page.reload(); await page.click('#incidents');
  assert.match(await page.locator('#incident-summary').innerText(), /No incident/);
  assert.deepEqual(await page.evaluate(() => [localStorage.length, sessionStorage.length]), [0, 0]);
  assert.equal(downloads.length, 0); assert.ok(requests.every(url => url.startsWith(base + '/')));
  assert.equal(await page.locator('a[href^="http"],a[href^="tel:"]').count(), 0);
});
test('unsupported example abstains; keyboard reaches urgent help', async t => {
  const page = await pageFor(t); await page.selectOption('#scenario', 'unsupported'); await page.click('#review');
  assert.match(await page.locator('#band').innerText(), /Not assessed/);
  await page.locator('#home').focus(); await page.keyboard.press('Tab');
  assert.equal(await page.evaluate(() => document.activeElement.id), 'urgent');
  await page.keyboard.press('Enter'); assert.equal(await page.locator('#exposure').isVisible(), true);
});
test('200% text reflows phone-width screens with 48px controls', async t => {
  const page = await pageFor(t);
  await page.evaluate(() => { document.documentElement.style.fontSize = '200%'; });
  const check = async () => assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'Horizontal overflow');
  await check(); await page.click('#review'); await check(); await page.click('#exposure-next'); await check();
  await page.locator('#answers button').click(); await check(); await page.click('#keep'); await check(); await page.click('#export'); await check();
  const small = await page.locator('button:visible,select:visible').evaluateAll(nodes => nodes.some(node => node.getBoundingClientRect().height < 48));
  assert.equal(small, false);
});
