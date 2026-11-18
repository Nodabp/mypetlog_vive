import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createCheckoutSession} from '../src/pages/toss/checkoutSession.js';
const deferred=()=>{let resolve,reject;const promise=new Promise((a,b)=>{resolve=a;reject=b;});return {promise,resolve,reject};};
function fixture(overrides=()=>({})){
 const events=[],states=[];const methods={destroy:async()=>events.push('destroy-methods')},agreement={destroy:async()=>events.push('destroy-agreement')};
 const widgets={setAmount:async amount=>events.push(['amount',amount.value]),renderPaymentMethods:async()=>{events.push('methods');return methods;},renderAgreement:async()=>{events.push('agreement');return agreement;},requestPayment:async data=>events.push(['pay',data])};
 const session=createCheckoutSession({orderId:'123',clientKey:'nonfunctional-client',customerKey:'nonfunctional-customer',getAmount:async()=>({totalAmount:'15000'}),loadTossPayments:async()=>({widgets:()=>widgets}),onChange:value=>states.push(value),...overrides(widgets,events)});
 return {session,events,states,widgets};
}
test('slow authoritative amount never renders or pays with initial zero',async()=>{
 const pending=deferred();const f=fixture(()=>({getAmount:()=>pending.promise}));const start=f.session.start();
 assert.equal(await f.session.requestPayment('https://app.invalid'),false);assert.deepEqual(f.events,[]);
 pending.resolve({totalAmount:3000000000});await start;
 assert.deepEqual(f.events.slice(0,3),[['amount',3000000000],'methods','agreement']);assert.equal(f.states.at(-1).status,'ready');await f.session.dispose();
});
test('invalid amounts and invalid orders never initialize a payment widget',async()=>{
 for(const value of [0,-1,1.5,NaN,Infinity,null,{},'',true,'1e3',' 15000',9007199254740992]){
  const f=fixture(()=>({getAmount:async()=>({totalAmount:value})}));await f.session.start();assert.equal(f.states.at(-1).status,'failed');assert.deepEqual(f.events,[]);await f.session.dispose();
 }
 for(const id of [null,'','../1','0','1e3','9223372036854775808']){let calls=0;const f=fixture(()=>({orderId:id,getAmount:async()=>{calls++;return {totalAmount:1};}}));await f.session.start();assert.equal(calls,0);await f.session.dispose();}
});
test('SDK and rendering failures stay disabled and clean partial UI',async()=>{
 for(const phase of ['sdk','methods','agreement']){
  const f=fixture(w=>{if(phase==='methods')w.renderPaymentMethods=async()=>{throw Error('fixture');};if(phase==='agreement')w.renderAgreement=async()=>{throw Error('fixture');};return phase==='sdk'?{loadTossPayments:async()=>{throw Error('fixture');}}:{};});
  await f.session.start();assert.equal(f.states.at(-1).status,'failed');assert.equal(f.states.at(-1).retryable,true);assert.equal(await f.session.requestPayment('https://app.invalid'),false);
  if(phase==='agreement')assert.equal(f.events.filter(x=>x==='destroy-methods').length,1);await f.session.dispose();
 }
});
test('dispose during slow loading ignores stale amount and prevents SDK calls',async()=>{
 const pending=deferred();let sdkCalls=0;const f=fixture(()=>({getAmount:()=>pending.promise,loadTossPayments:async()=>{sdkCalls++;}}));const start=f.session.start();await f.session.dispose();pending.resolve({totalAmount:100});await start;assert.equal(sdkCalls,0);assert.deepEqual(f.states,[]);
});
test('route replacement waits for pending render cleanup before new UI',async()=>{
 const pending=deferred(),entered=deferred();const old=fixture((w,e)=>{w.renderPaymentMethods=async()=>{entered.resolve();await pending.promise;return {destroy:async()=>e.push('destroy-old')};};return {};});
 const start=old.session.start();await entered.promise;const closed=old.session.dispose();const next=fixture(()=>({}));const nextStart=next.session.start();pending.resolve();await Promise.all([start,closed,nextStart]);
 assert.ok(old.events.includes('destroy-old'));assert.equal(old.events.includes('agreement'),false);assert.equal(old.states.some(x=>x.status==='ready'),false);assert.equal(next.states.at(-1).status,'ready');await next.session.dispose();
});
test('one in-flight request blocks duplicate payment and order cancellation',async()=>{
 const pending=deferred();const f=fixture(w=>{w.requestPayment=async data=>{f.events.push(['pay',data]);return pending.promise;};return {};});await f.session.start();const pay=f.session.requestPayment('https://app.invalid');
 assert.equal(f.session.canCancel(),false);assert.equal(await f.session.requestPayment('https://app.invalid'),false);assert.equal(f.events.filter(x=>Array.isArray(x)&&x[0]==='pay').length,1);
 const data=f.events.find(x=>Array.isArray(x)&&x[0]==='pay')[1];assert.equal(data.orderId,'mypetlog1234567890_123');assert.equal(data.successUrl,'https://app.invalid/toss/success');assert.equal(data.customerEmail,undefined);
 pending.resolve();await pay;assert.equal(f.states.at(-1).status,'processing');assert.equal(f.session.canCancel(),false);await f.session.dispose();
});
test('explicit user cancellation permits retry; uncertain failure never auto-retries',async()=>{
 for(const code of ['USER_CANCEL','PAY_PROCESS_CANCELED','NETWORK_ERROR']){const f=fixture(w=>{w.requestPayment=async()=>{throw {code};};return {};});await f.session.start();await f.session.requestPayment('https://app.invalid');assert.equal(f.states.at(-1).status,code==='NETWORK_ERROR'?'failed':'ready');assert.equal(f.session.canCancel(),code!=='NETWORK_ERROR');await f.session.dispose();}
});
