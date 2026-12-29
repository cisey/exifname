import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {readFile,mkdir} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import {fileURLToPath} from 'node:url';
await mkdir('test-results',{recursive:true});
const path=fileURLToPath(new URL('../web/index.html',import.meta.url));
const browser=await chromium.launch({headless:true});
try {
 const ctx=await browser.newContext({viewport:{width:390,height:844},acceptDownloads:true});
 const p=await ctx.newPage(),errors=[],network=[];
 p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(/^https?:/.test(r.url()))network.push(r.url())});
 await p.goto('file://'+path);assert.equal(await p.locator('#save').isDisabled(),true);
 assert.equal(await p.locator('h1').innerText(),'ExifName');
 const fixture=['tests/fixtures/private_date.jpg','tests/fixtures/private.png'];
 const hash=async f=>createHash('sha256').update(await readFile(f)).digest('hex');
 const before=await Promise.all(fixture.map(hash));
 await p.locator('#file').setInputFiles(fixture);
 await p.waitForFunction(()=>document.getElementById('count').textContent==='2 fotoğraf');
 assert.equal(await p.locator('#list article').count(),2);
 await p.locator('#mode').selectOption('prefix');await p.locator('#prefix').fill('Gezi');await p.locator('#prefix').press('Tab');
 assert.equal(await p.locator('#name-0').inputValue(),'Gezi_001');await p.locator('#name-1').fill('Ankara');
 await p.locator('#name-0').fill('../kötü');await p.locator('#save').click();assert.match(await p.locator('#status').innerText(),/Geçerli/);
 await p.locator('#name-0').fill('Gezi_001');
 for(const width of [320,390,1366])for(const theme of ['light','dark']){
  await p.setViewportSize({width,height:844});
  if(await p.locator('html').getAttribute('data-theme')!==theme)await p.locator('#theme').click();
  assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  assert(await p.locator('#save').isVisible());
  if(width===390&&theme==='light')await p.screenshot({path:'test-results/photo-pilot-preview.png',fullPage:true});
 }
 const dl=p.waitForEvent('download');await p.locator('#save').click();const download=await dl;
 await download.saveAs('test-results/test-output.zip');
 await p.waitForFunction(()=>document.getElementById('status').textContent.includes('2 temiz kopya hazır'));
 assert.deepEqual(await Promise.all(fixture.map(hash)),before);
 assert.deepEqual(network,[]);assert.deepEqual(errors,[]);
 await p.locator('#remove-all').click();await p.locator('#demo').click();
 await p.waitForFunction(()=>document.getElementById('count').textContent==='3 fotoğraf');
 await p.locator('#mode').selectOption('random');assert.match(await p.locator('#name-0').inputValue(),/^foto_[0-9a-f]{16}$/);
 await p.setViewportSize({width:390,height:844});
 if(await p.locator('html').getAttribute('data-theme')!=='light')await p.locator('#theme').click();
 await p.screenshot({path:'test-results/foto-temiz-onizleme.png',fullPage:true});
 await p.locator('#mode').selectOption('prefix');await p.locator('#name-0').fill('Aynı');await p.locator('#name-2').fill('AYNI');await p.locator('#save').click();
 assert.match(await p.locator('#status').innerText(),/Aynı çıktı adı/);
 console.log('PASS file selection, name preview, six layouts/themes, unsafe names, output generation, original unchanged, zero network, demo, duplicate guard.');
} finally { await browser.close(); }
