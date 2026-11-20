import test from 'node:test';
import assert from 'node:assert/strict';
import {readCart,cartTotal} from '../src/pages/shop/cartModel.js';
const money=amount=>({amount,currency:'KRW'});
const row={id:1,productId:12,quantity:3,price:money(10000),finalPrice:money(9998)};
test('cart preserves server line totals instead of deriving them from rounded unit prices',()=>{
 const items=readCart({success:true,data:[row]});assert.equal(items[0].lineTotal,9998);assert.equal(cartTotal(items),9998);
 const updated=readCart({success:true,data:[{...row,quantity:4,finalPrice:money(13331)}]});assert.equal(cartTotal(updated),13331);
});
test('cart rejects failed or malformed snapshots and invalid money instead of permitting checkout',()=>{
 for(const response of [{success:false,data:[]},{success:true,data:{}},{success:true,data:[row,row]},...[-1,1.5,NaN,Infinity,'9998'].map(amount=>({success:true,data:[{...row,finalPrice:money(amount)}]})),{success:true,data:[{...row,quantity:0}]},{success:true,data:[{...row,finalPrice:{amount:100,currency:'USD'}}]}])assert.throws(()=>readCart(response));
});
test('cart empty and zero totals remain distinguishable and unsafe summed totals fail',()=>{
 assert.deepEqual(readCart({success:true,data:[]}),[]);assert.equal(cartTotal([]),0);
 assert.equal(cartTotal(readCart({success:true,data:[{...row,finalPrice:money(0)}]})),0);
 assert.throws(()=>cartTotal([{lineTotal:Number.MAX_SAFE_INTEGER},{lineTotal:1}]));
});
