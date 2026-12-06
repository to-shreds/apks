import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
const script=await fs.readFile(process.argv[2],'utf8');
const browser=await chromium.launch({headless:true});
try{
 for(const viewport of [{width:960,height:540},{width:1280,height:720},{width:640,height:360}]){
  const page=await browser.newPage({viewport});
  const run=async action=>page.evaluate(action=>window.__arcadeTvNavigate(action),action);
  await page.setContent('<style>body{margin:0;height:100vh;display:flex;flex-direction:column;overflow:hidden}.row{display:flex;gap:10px;padding:8px}button{min-height:38px}#grid{flex:1;min-height:0;overflow:auto;display:grid;grid-template-columns:repeat(4,1fr);gap:8px}#grid button{height:70px}#modal{position:fixed;inset:20px;background:#fff;display:flex;flex-direction:column}#modal[hidden]{display:none}#scroller{overflow:auto;min-height:0}#scroller button{display:block;width:100%;height:52px}</style><div class=row><button id=top1>One</button><button id=top2>Two</button></div><div id=grid>'+Array.from({length:48},(_,i)=>'<button id=g'+i+'>Game '+i+'</button>').join('')+'</div><div class=row><button id=footer>Footer</button></div><div id=modal role=dialog hidden><button id=close>Close</button><div id=scroller>'+Array.from({length:30},(_,i)=>'<button id=m'+i+'>Option '+i+'</button>').join('')+'<select id=choose><option>A</option><option>B</option></select></div></div>');
  await page.evaluate(script);
  await page.locator('#top1').focus();await run('right');assert.equal(await page.evaluate(()=>document.activeElement.id),'top2');
  await run('down');assert.match(await page.evaluate(()=>document.activeElement.id),/^g/);
  for(let i=0;i<10;i++)await run('down');
  assert.ok(await page.locator('#grid').evaluate(e=>e.scrollTop)>0);
  assert.match(await page.evaluate(()=>document.activeElement.id),/^g/);
  await page.evaluate(()=>{document.querySelector('#modal').hidden=false;document.querySelector('#close').focus();});
  for(let i=0;i<18;i++)await run('down');
  assert.match(await page.evaluate(()=>document.activeElement.id),/^m/);
  assert.ok(await page.locator('#scroller').evaluate(e=>e.scrollTop)>0);
  for(let i=0;i<20;i++)await run('up');
  assert.equal(await page.evaluate(()=>document.activeElement.id),'close');
  await page.locator('#choose').focus();const tap=await run('accept');assert.equal(tap.tap,true);assert.ok(tap.x>0&&tap.y>0&&tap.y<1);
  // Real same-origin nested document: focus traversal cannot target the hidden outer menu.
  await page.setContent('<style>iframe{width:100%;height:90vh}</style><button id=outer>Outer</button><iframe id=shellGameFrame srcdoc="<style>body{height:100vh;overflow:hidden}main{height:80vh;overflow:auto}button{display:block;width:95%;height:70px}</style><main>'+Array.from({length:30},(_,i)=>'<button id=f'+i+'>Game '+i+'</button>').join('')+'</main>"></iframe>');
  await page.evaluate(script);await page.frameLocator('#shellGameFrame').locator('#f0').focus();
  for(let i=0;i<15;i++)await run('down');
  assert.equal(await page.frameLocator('#shellGameFrame').locator('main').evaluate(e=>e.ownerDocument.activeElement.id),'f15');
  assert.ok(await page.frameLocator('#shellGameFrame').locator('main').evaluate(e=>e.scrollTop)>0);
  console.log('PASS TV focus, vertical list and modal scrolling, input activation, and iframe traversal at',viewport);
  await page.close();
 }
}finally{await browser.close();}
