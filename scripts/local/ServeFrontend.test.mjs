import {test} from 'node:test';
import assert from 'node:assert/strict';
import {spawn} from 'node:child_process';
import {mkdtemp,writeFile,mkdir} from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
const script=fileURLToPath(new URL('./ServeFrontend.mjs',import.meta.url));
test('standalone server serves immutable assets and SPA routes without node_modules',async()=>{
  const base=path.resolve('.tools/local-launcher/server-tests');await mkdir(base,{recursive:true});
  const root=await mkdtemp(path.join(base,'site-'));
  await writeFile(path.join(root,'index.html'),'<h1>Runtime fixture</h1>');
  await writeFile(path.join(root,'app.js'),'export const value=1;');
  const child=spawn(process.execPath,[script,root,'0'],{windowsHide:true,stdio:['ignore','pipe','pipe']});
  try {
    const port=await new Promise((resolve,reject)=>{
      const timeout=setTimeout(()=>reject(new Error('Server readiness timeout')),10000);
      child.once('error',error=>{clearTimeout(timeout);reject(error);});
      child.stdout.on('data',data=>{const match=String(data).match(/127\.0\.0\.1:(\d+)/);if(match){clearTimeout(timeout);resolve(Number(match[1]));}});
    });
    const url='http://127.0.0.1:'+port;
    assert.match(await (await fetch(url+'/community/board/1')).text(),/Runtime fixture/);
    const js=await fetch(url+'/app.js');assert.equal(js.status,200);assert.match(js.headers.get('content-type'),/javascript/);
    assert.equal((await fetch(url+'/missing.js')).status,404);
    const head=await fetch(url+'/app.js',{method:'HEAD'});assert.equal(head.status,200);assert.equal(await head.text(),'');
    assert.equal((await fetch(url+'/',{method:'POST'})).status,405);
    assert.equal((await fetch(url+'/%5csecret')).status,400);
    assert.equal((await fetch(url+'/%00')).status,400);
  } finally {child.kill();await new Promise(resolve=>{if(child.exitCode!==null)resolve();else child.once('exit',resolve);});}
});
