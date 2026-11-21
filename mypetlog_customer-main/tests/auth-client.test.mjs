import {test, after} from 'node:test';
import assert from 'node:assert/strict';
import {createServer} from 'vite';
import axios, {AxiosError} from 'axios';
import {photoSelectionError} from '../src/components/common/photoPolicy.js';
import {canonicalOrderId, orderDetailPath, orderAmount, orderTimestamp, orderLoginReturnPath} from '../src/pages/member/orderPresentation.js';
import {loginReturnPath} from '../src/pages/auth/loginReturnPath.js';

test('order links accept only positive Java Long identifiers and preserve provider IDs without Number rounding', () => {
    assert.equal(canonicalOrderId('mypetlog1234567890_9223372036854775807'),'9223372036854775807');
    assert.equal(orderDetailPath('mypetlog1234567890_42'),'/mypage/orders/42');
    for (const id of ['0','-1','01','1/../2','9223372036854775808','https://evil.invalid',null]) {
        assert.equal(canonicalOrderId(id),null);
        assert.equal(orderDetailPath(id),'/mypage/orders');
    }
});

test('order presentation never converts missing or fractional totals to a payable zero', () => {
    assert.equal(orderAmount({totalAmount:'15000.0000',currency:'KRW'}),'15,000원');
    assert.equal(orderAmount({totalAmount:0,currency:'KRW'}),'0원');
    for (const totalAmount of [null,undefined,-1,'1.5','NaN','']) assert.equal(orderAmount({totalAmount,currency:'KRW'}),'금액 확인 필요');
    assert.equal(orderAmount({totalAmount:15000,currency:'USD'}),'금액 확인 필요');
    assert.equal(orderTimestamp('2026-11-16T09:30:20'),'2026-11-16 09:30');
    assert.equal(orderTimestamp(null),'기록 시각 없음');
});

test('login return accepts only local order routes, never external or arbitrary redirect targets', () => {
    assert.equal(orderLoginReturnPath('/mypage/orders/42?page=2'),'/mypage/orders/42?page=2');
    assert.equal(orderLoginReturnPath('/mypage/orders?page=3'),'/mypage/orders?page=3');
    for (const path of ['//evil.invalid','https://evil.invalid','/mypage/orders/0','/mypage/orders/9223372036854775808','/mypage/orders/42?redirect=evil','/logout',null]) assert.equal(orderLoginReturnPath(path),'/');
});

test('photo selection accepts supported photos and rejects documents, disguised types, empty and oversized files', () => {
    const photo = {name: '사진.JPG', type: 'image/jpeg', size: 1024};
    assert.equal(photoSelectionError([photo]), '');
    assert.equal(photoSelectionError([{...photo, type: ''}]), '');
    for (const file of [
        {...photo, name: 'document.pdf'}, {...photo, name: 'vector.svg', type: 'image/svg+xml'},
        {...photo, type: 'application/pdf'}, {...photo, size: 0}, {...photo, size: 10 * 1024 * 1024 + 1},
    ]) assert.notEqual(photoSelectionError([file]), '');
    assert.notEqual(photoSelectionError(Array(6).fill(photo)), '');
    assert.notEqual(photoSelectionError([photo, photo], 1), '');
    assert.equal(photoSelectionError([{...photo, size: 10 * 1024 * 1024}]), '');
});

test('product login return permits only canonical local product paths and preserves order returns', () => {
    assert.equal(loginReturnPath('/shop/product/42'), '/shop/product/42');
    assert.equal(loginReturnPath('/mypage/orders/42?page=2'), '/mypage/orders/42?page=2');
    for (const path of ['//evil.invalid/shop/product/42','https://evil.invalid','/shop/product/0','/shop/product/01','/shop/product/9223372036854775808','/shop/product/42?redirect=evil','/shop/product/42/../1','/logout',null]) assert.equal(loginReturnPath(path), '/');
});
import {getMaxUsablePoints, normalizeUsedPoints, getCouponDiscount, isCouponEligible, getWholeWonPercentageDiscount, buildPaymentOptions} from '../src/pages/shop/paymentOptions.js';

const storage = () => {
    const data = new Map();
    return {getItem: key => data.get(key) ?? null, setItem: (key,value) => data.set(key,String(value)),
        removeItem: key => data.delete(key), clear: () => data.clear()};
};

test('checkout points reject negatives and malformed values, respect funds and 1000P steps', () => {
    const maximum = getMaxUsablePoints(10000, 9500);
    assert.equal(maximum, 9000);
    for (const raw of ['-1000', '', 'abc', '1000abc', '1e3', 'Infinity', '9007199254740992']) {
        assert.equal(normalizeUsedPoints(raw, maximum), 0);
    }
    assert.equal(normalizeUsedPoints('1500', maximum), 1000);
    assert.equal(normalizeUsedPoints('10000', maximum), 9000);
    assert.equal(getMaxUsablePoints(500, 10000), 0);
    assert.equal(getMaxUsablePoints(-1000, 10000), 0);
    assert.equal(getMaxUsablePoints(10000, NaN), 0);
});

test('checkout applies coupon after product discounts and before points, with minimum and cap', () => {
    const coupon={discountType:'PERCENT',discountValue:{amount:10,currency:'KRW'},minOrderAmount:18000};
    assert.equal(getCouponDiscount(coupon,18000),1800);
    assert.equal(18000-getCouponDiscount(coupon,18000)-1000,15200);
    assert.equal(isCouponEligible({...coupon,minOrderAmount:19000},18000),false);
    assert.equal(getCouponDiscount({...coupon,discountType:'FIXED',discountValue:{amount:20000,currency:'KRW'}},18000),18000);
    assert.equal(getMaxUsablePoints(20000,18000-getCouponDiscount(coupon,18000)),16000);
    for(const amount of [-1,101,NaN]) assert.equal(isCouponEligible({...coupon,discountValue:{amount,currency:'KRW'}},18000),false);
});
globalThis.localStorage = storage();
globalThis.sessionStorage = storage();
globalThis.window = {location: {origin: 'http://127.0.0.1:5173'}};
let respond;
axios.defaults.adapter = config => respond(config);
const server = await createServer({configFile:false, optimizeDeps:{noDiscovery:true,entries:[]},
    server: {middlewareMode: true}, envDir: false,
    define: {'import.meta.env.VITE_API_SERVER_HOST': JSON.stringify('http://127.0.0.1:8081')}});
const auth = await server.ssrLoadModule('/src/config/apiConfig.jsx');
const {setAccessToken,getAccessToken} = await server.ssrLoadModule('/src/hooks/store/tokenStore.jsx');
const {useUserStore} = await server.ssrLoadModule('/src/hooks/store/useUserStore.js');
const {updateUser} = await server.ssrLoadModule('/src/api/myPageApi/MyPageApi.js');
const addressApi = await server.ssrLoadModule('/src/api/myPageApi/UserAddressApi.js');
const petApi = await server.ssrLoadModule('/src/api/petApi/PetApi.jsx');
const petTypes = await server.ssrLoadModule('/src/api/petApi/PetTypeNBreed.jsx');
const cartApi = await server.ssrLoadModule('/src/api/shopApi/shopCartItemApi.js');
const orderApi = await server.ssrLoadModule('/src/api/shopApi/shopOrderApi.js');
const orderItemApi = await server.ssrLoadModule('/src/api/shopApi/shopOrderItemApi.js');
const paymentApi = await server.ssrLoadModule('/src/api/paymentApi/tossApi.jsx');
const paymentResult = await server.ssrLoadModule('/src/pages/toss/paymentResult.js');
const boardApi = await server.ssrLoadModule('/src/api/communityApi/boardApi.jsx');
const productApi = await server.ssrLoadModule('/src/api/shopApi/shopProductApi.js');
const reviewApi = await server.ssrLoadModule('/src/api/shopApi/shopReviewApi.js');
const marketApi = await server.ssrLoadModule('/src/api/marketApi/marketApi.js');
after(() => server.close());
const url = path => `http://127.0.0.1:8081/api/${path}`;
function response(config, status=200, data={success:true}) {
    const res = {config,status,data,headers:{},statusText:String(status)};
    if (status >= 400) throw new AxiosError('Synthetic HTTP failure', 'ERR_BAD_REQUEST', config, null, res);
    return res;
}
function fixture(remember=false) {
    localStorage.clear(); sessionStorage.clear();
    setAccessToken('old-access',remember);
    useUserStore.getState().setUser({nickname:'synthetic'},remember);
}

test('refresh stores new access and keeps remember-me storage', async () => {
    fixture(true);
    respond = async config => {
        assert.equal(config.headers.getContentType(),'application/json');
        assert.equal(config.withCredentials,true);
        return response(config,200,{success:true,data:{accessToken:'new-access'}});
    };
    await auth.refreshAccess();
    assert.ok(getAccessToken() === 'new-access');
    assert.ok(localStorage.getItem('accessToken') === 'new-access');
    assert.equal(sessionStorage.getItem('accessToken'),null);
    assert.equal(localStorage.getItem('rememberMe'),'true');
});

test('concurrent 401 responses share refresh and retry using the new access', async () => {
    fixture(); let refreshes=0; let retries=0;
    respond = async config => {
        if (config.url.endsWith('/refresh')) {
            refreshes++;
            await new Promise(resolve => setTimeout(resolve,20));
            return response(config,200,{success:true,data:{accessToken:'new-access'}});
        }
        if (config.headers.Authorization === 'Bearer old-access') return response(config,401);
        retries++; return response(config);
    };
    await Promise.all([axios.get(url('auth/me')),axios.get(url('boards/my'))]);
    assert.equal(refreshes,1); assert.equal(retries,2);
    assert.ok(sessionStorage.getItem('accessToken') === 'new-access');
});

test('refresh failure stops retries and clears user and both storages', async () => {
    fixture(true); let calls=0;
    respond = async config => { calls++; return response(config,401); };
    await assert.rejects(axios.get(url('auth/me')));
    assert.equal(calls,2); assert.equal(getAccessToken(),null);
    assert.equal(useUserStore.getState().user,null);
    assert.equal(localStorage.getItem('user'),null);
    assert.equal(sessionStorage.getItem('user'),null);
});

test('a second 401 after refresh stops at one retry', async () => {
    fixture(); let refreshes=0; let requests=0;
    respond = async config => {
        if (config.url.endsWith('/refresh')) {
            refreshes++; return response(config,200,{success:true,data:{accessToken:'new-access'}});
        }
        requests++; return response(config,401);
    };
    await assert.rejects(axios.get(url('auth/me')));
    assert.equal(refreshes,1); assert.equal(requests,2); assert.equal(getAccessToken(),null);
});

test('failed login is never refreshed or retried', async () => {
    fixture(); let calls=0;
    respond = async config => { calls++; return response(config,401); };
    await assert.rejects(axios.post(url('auth/login'),{}));
    assert.equal(calls,1);
});

test('other origins receive no injected credentials and never trigger refresh', async () => {
    fixture(); let calls=0;
    respond = async config => {
        calls++; assert.equal(config.headers.Authorization,undefined); return response(config,401);
    };
    await assert.rejects(axios.get('http://example.invalid/api/private'));
    assert.equal(calls,1);
});

test('profile update sends a flat body with credentials in request config', async () => {
    fixture();
    respond = async config => {
        const body=JSON.parse(config.data);
        assert.equal(body.userId,123);assert.equal(body.nickname,'synthetic-update');
        assert.equal(body.user,undefined);assert.equal(body.headers,undefined);assert.equal(body.withCredentials,undefined);
        assert.equal(config.withCredentials,true);assert.ok(!!config.headers.Authorization);
        return response(config,200,'');
    };
    await updateUser({user:{userId:123,nickname:'synthetic-update'}});
});

test('profile update never treats a logical error response as success', async () => {
    fixture();
    respond = async config => response(config,200,{success:false,message:'Synthetic rejection'});
    await assert.rejects(updateUser({user:{userId:123,nickname:'synthetic-update'}}));
});

test('address mutations reject logical failures even with HTTP 200', async () => {
    fixture();respond=async config=>response(config,200,{success:false,message:'Synthetic rejection'});
    await assert.rejects(addressApi.addAddress(123,{}));
    await assert.rejects(addressApi.deleteAddress(123,456));
    await assert.rejects(addressApi.setDefaultAddress(123,456));
});
test('address list rejects invalid response shapes', async()=>{
    fixture();respond=async config=>response(config,200,{success:true,data:[]});
    await assert.rejects(addressApi.getUserAddress(123));
});
test('address default patch and delete send ownership params', async()=>{
    fixture();let methods=[];
    respond=async config=>{methods.push(config.method);assert.equal(config.params.userId,123);assert.ok(!!config.headers.Authorization);return response(config,200,'');};
    await addressApi.setDefaultAddress(123,456);await addressApi.deleteAddress(123,456);
    assert.deepEqual(methods,['patch','delete']);
});

test('pet updates send JSON and credentials as config rather than a header',async()=>{
    fixture();respond=async config=>{const body=JSON.parse(config.data);assert.equal(body.name,'Synthetic pet');assert.equal(config.headers.getContentType(),'application/json');assert.equal(config.headers.withCredentials,undefined);assert.equal(config.withCredentials,true);return response(config,200,{id:456});};
    await petApi.updatePetById(456,{name:'Synthetic pet',breedId:123});
});
test('pet API rejects logical errors instead of reporting successful mutation',async()=>{
    fixture();respond=async config=>response(config,200,{success:false,message:'Synthetic failure'});
    await assert.rejects(petApi.addPet(123,[]));await assert.rejects(petApi.updatePetById(456,{}));await assert.rejects(petApi.deletePetById(456));
});
test('pet list rejects invalid response shape',async()=>{
    fixture();respond=async config=>response(config,200,{success:true,data:[]});await assert.rejects(petApi.getPetByUserId(123));
});
test('pet taxonomy rejects malformed or failed responses',async()=>{
    fixture();respond=async config=>response(config,200,{success:false,data:[]});await assert.rejects(petTypes.getPetTypeBreed());
});

test('cart and order requests carry credentials and preserve ownership parameters',async()=>{
    fixture();const seen=[];
    respond=async config=>{
        assert.equal(config.headers.Authorization,'Bearer old-access');
        assert.equal(config.withCredentials,true);seen.push(config);
        return response(config,200,config.url.endsWith('/123/remove') ? {items:[],totalQuantity:0,totalAmount:{amount:0,currency:'KRW'}} : {success:true});
    };
    await cartApi.getCartItems(123);await cartApi.addToCart({userId:123,productId:456,quantity:2});
    await cartApi.modifyToCart({userId:123,productId:456,quantity:3});
    await cartApi.removeOneFromCart(789);await cartApi.removeAllFromCart(123);
    await orderApi.getOrderDetails(456);await orderApi.getUserOrders(123,{page:1});
    await orderItemApi.createOrder(123,{receiverName:'synthetic'});await orderItemApi.cancelOrder(456);
    await paymentApi.getAmount(456);
    assert.equal(seen.length,10);
    assert.ok(seen[0].url.endsWith('/shop/cart/123'));
    assert.equal(JSON.parse(seen[1].data).userId,123);
    assert.equal(JSON.parse(seen[2].data).quantity,3);
    assert.equal(seen[3].params.cartId,789);
    assert.ok(seen[4].url.endsWith('/123/remove'));
    assert.equal(seen[6].params.page,1);assert.equal(seen[7].params.userId,123);
    assert.ok(seen[8].url.endsWith('/456/cancel'));assert.ok(seen[9].url.endsWith('/456/amount'));
});

test('shop ownership and manual review rejections preserve messages without refresh',async()=>{
    fixture();let calls=0;
    const reviewMessage='포인트 내역 또는 잔액 확인이 필요해 자동 취소를 중단했습니다. 수동 확인이 필요합니다.';
    respond=async config=>{calls++;assert.ok(!config.url.endsWith('/refresh'));return response(config,config.url.endsWith('/cancel')?409:403,{success:false,message:reviewMessage});};
    await assert.rejects(cartApi.getCartItems(999));await assert.rejects(cartApi.removeOneFromCart(999));
    await assert.rejects(orderApi.getOrderDetails(999));
    await assert.rejects(orderItemApi.cancelOrder(999),error=>{assert.equal(error.response.status,409);assert.equal(error.response.data.message,reviewMessage);return true;});
    await assert.rejects(paymentApi.getAmount(999));assert.equal(calls,5);
    assert.equal(getAccessToken(),'old-access');assert.equal(useUserStore.getState().user.nickname,'synthetic');
});

test('full order detail uses the owned detail endpoint and never infers total from item prices',async()=>{
    fixture();
    respond=async config=>{
        assert.ok(config.url.endsWith('/shop/orders/456'));
        assert.equal(config.withCredentials,true);
        assert.equal(config.headers.Authorization,'Bearer old-access');
        return response(config,200,{success:true,data:{orderId:456,totalAmount:69,currency:'KRW',items:[{price:100,quantity:2}]}});
    };
    const order=await orderApi.getOrder(456);
    assert.equal(orderAmount(order),'69원');
    respond=async config=>response(config,403,{success:false});
    await assert.rejects(orderApi.getOrder(999));
});

test('payment confirmation sends frontend string amount and keeps HTTP rejection unsuccessful',async()=>{
    fixture();const originalFetch=globalThis.fetch;
    try {
        globalThis.fetch=async(endpoint,config)=>{
            assert.equal(endpoint,url('payment/confirm'));assert.equal(config.method,'POST');
            assert.equal(config.credentials,'include');assert.equal(config.headers.Authorization,'Bearer old-access');
            assert.deepEqual(JSON.parse(config.body),{paymentKey:'synthetic-key',orderId:'mypetlog1234567890_456',amount:'200',orderStatus:'PAID'});
            return {ok:false,json:async()=>({success:false,code:'NO_PERMISSION'})};
        };
        const result=await paymentApi.confirmPayment({paymentKey:'synthetic-key',orderId:'mypetlog1234567890_456',amount:'200'},'PAID');
        assert.equal(result.ok,false);assert.equal(result.data.code,'NO_PERMISSION');
    } finally {globalThis.fetch=originalFetch;}
});

test('ambiguous payment network failure is not retried or treated as completion',async()=>{
    fixture();const originalFetch=globalThis.fetch;let calls=0;
    try {
        globalThis.fetch=async()=>{calls++;throw new Error('Synthetic connection loss');};
        const result=await paymentApi.confirmPayment({paymentKey:'synthetic-key',orderId:'mypetlog1234567890_456',amount:'200'},'payReceive');
        assert.equal(calls,1);assert.equal(result.ok,false);assert.equal(result.data.code,'PAYMENT_REVIEW_REQUIRED');
        assert.match(result.data.message,/결제 내역 확인/);
    } finally {globalThis.fetch=originalFetch;}
});

test('payment failure guidance uses the registered route and preserves encoded text',()=>{
    const message='상태 확인 & 문의? order=123 #보존';
    const target=new URL(paymentResult.paymentFailurePath({message,code:'PAYMENT_REVIEW_REQUIRED'},'mypetlog1234567890_456'),window.location.origin);
    assert.equal(target.pathname,'/toss/fail');assert.equal(target.searchParams.get('message'),message);
    assert.equal(target.searchParams.get('code'),'PAYMENT_REVIEW_REQUIRED');assert.equal(target.hash,'');
    assert.equal(target.searchParams.get('orderId'),'mypetlog1234567890_456');
});

test('concurrent browser confirmations share one in-flight request',async()=>{
    fixture();const originalFetch=globalThis.fetch;let calls=0;let release;
    try {
        globalThis.fetch=async()=>{calls++;return new Promise(resolve=>{release=resolve;});};
        const data={paymentKey:'synthetic-dedup-key',orderId:'mypetlog1234567890_456',amount:'200'};
        const first=paymentApi.confirmPayment(data,'payReceive');const second=paymentApi.confirmPayment(data,'payReceive');
        assert.equal(calls,1);release({ok:true,json:async()=>({processed:true})});
        const result=await Promise.all([first,second]);assert.ok(result.every(value=>value.ok));
    } finally {globalThis.fetch=originalFetch;}
});
test('HTTP success without processed payment is not completion',async()=>{
    fixture();const originalFetch=globalThis.fetch;
    try {globalThis.fetch=async()=>({ok:true,json:async()=>({processed:false,status:'APPROVAL_PENDING'})});
        assert.equal((await paymentApi.confirmPayment({paymentKey:'synthetic-pending-key',orderId:'mypetlog1234567890_456',amount:'200'})).ok,false);
    } finally {globalThis.fetch=originalFetch;}
});
test('progress and reconciliation requests keep credentials without calling approval',async()=>{
    fixture();const seen=[];respond=async config=>{assert.equal(config.headers.Authorization,'Bearer old-access');assert.equal(config.withCredentials,true);seen.push(config);return response(config,200,{status:'APPROVAL_REVIEW',processed:false});};
    await paymentApi.getPaymentProgress('mypetlog1234567890_456');await paymentApi.reconcilePayment('mypetlog1234567890_456');
    assert.deepEqual(seen.map(config=>config.method),['get','post']);assert.ok(seen[0].url.endsWith('/456/status') || seen[0].url.endsWith('_456/status'));assert.ok(seen[1].url.endsWith('_456/reconcile'));
});

test('anonymous public catalogue and board reads never send Bearer null',async()=>{
    fixture();auth.clearAuthentication();let calls=0;
    respond=async config=>{calls++;assert.equal(config.headers.Authorization,undefined);return response(config,200,{success:true,data:[]});};
    await productApi.getProductsByParents(null,{page:1,size:10});await boardApi.getPopularList();
    assert.equal(calls,2);assert.equal(getAccessToken(),null);
});

test('review mutations reject logical failure and malformed creation before treating it as saved',async()=>{
    fixture();respond=async config=>response(config,200,{success:false,message:'리뷰 거절'});
    await assert.rejects(reviewApi.createReview({userId:1,rating:5}),/리뷰 거절/);
    await assert.rejects(reviewApi.updateReview(1,1,{rating:4}),/리뷰 거절/);
    await assert.rejects(reviewApi.deleteReview(1,1),/리뷰 거절/);
    respond=async config=>response(config,200,{success:true,data:{}});
    await assert.rejects(reviewApi.createReview({userId:1,rating:5}));
});

test('review creation keeps credentials and preserves server eligibility rejection without refresh',async()=>{
    fixture();let calls=0;
    respond=async config=>{calls++;assert.equal(config.headers.Authorization,'Bearer old-access');assert.equal(config.withCredentials,true);return response(config,409,{success:false,message:'배송 완료한 상품만 리뷰를 작성할 수 있습니다.'});};
    await assert.rejects(reviewApi.createReview({userId:1,rating:5}));assert.equal(calls,1);
});


test('market public search keeps paging and keyword without anonymous credentials', async () => {
    useUserStore.getState().clearUser();
    respond = async config => {
        assert.equal(config.url,url('market/products/search'));
        assert.equal(config.params.page,2);
        assert.equal(config.params.keyword,'이동장 & 가방');
        assert.ok(!config.headers.Authorization);
        return response(config,200,{success:true,data:{content:[],totalPages:0}});
    };
    assert.equal((await marketApi.listMarket('all',{page:2,size:12,keyword:'이동장 & 가방'})).content.length,0);
});
test('market comments and trade notes preserve raw UTF-8 strings and authenticated requests', async () => {
    fixture();
    respond = async config => {
        assert.equal(config.headers.Authorization,'Bearer old-access');
        assert.equal(config.headers.getContentType(),'text/plain; charset=utf-8');
        assert.equal(config.data,'직거래 문의 & 약속');
        return response(config,200,{success:true,data:config.url.includes('/comments/')?{id:3}:{transactionId:4}});
    };
    assert.equal((await marketApi.addMarketComment(2,'직거래 문의 & 약속')).id,3);
    assert.equal((await marketApi.requestMarketTrade(2,'직거래 문의 & 약속')).transactionId,4);
});
test('market rejects logical and malformed success, preserves state conflicts and supports no-content delete', async () => {
    fixture();
    respond = async config => response(config,200,{success:false,message:'거래 중에는 변경할 수 없습니다.'});
    await assert.rejects(()=>marketApi.saveMarketProduct(null,{title:'Synthetic'}),/거래 중/);
    respond = async config => response(config,200,{success:true,data:{}});
    await assert.rejects(()=>marketApi.saveMarketProduct(null,{}),/저장 결과/);
    await assert.rejects(()=>marketApi.requestMarketTrade(2,''),/저장 결과/);
    await assert.rejects(()=>marketApi.listMarket('all',{page:1}),/목록 응답/);
    respond = async config => response(config,409,{success:false,message:'이미 예약된 상품입니다.'});
    await assert.rejects(()=>marketApi.changeMarketTrade(4,'CONFIRMED'),error=>error.response.status===409);
    respond = async config => {assert.equal(config.method,'delete');return response(config,204,'');};
    assert.equal(await marketApi.deleteMarketProduct(2),null);
});
test('market private views use scoped routes and image selection rejects empty or excessive batches', async () => {
    fixture();
    for(const [view,path] of [['mine','products/my-products'],['favorites','favorites/my'],['buying','transactions/my'],['selling','transactions/selling']]) {
        respond = async config => {assert.equal(config.url,url('market/'+path));return response(config,200,{success:true,data:{content:[],totalPages:0}});};
        await marketApi.listMarket(view,{page:1,size:12});
    }
    respond = async () => {throw new Error('Must not reach HTTP');};
    await assert.rejects(()=>marketApi.uploadMarketImages(2,[]),/1~5개/);
    await assert.rejects(()=>marketApi.uploadMarketImages(2,Array(6).fill({})),/1~5개/);
});

test('community photo replacement sends one authenticated PUT and preserves server failures', async () => {
    fixture();
    const photo = new File(['synthetic'], 'photo.png', {type:'image/png'});
    respond = async config => {
        assert.equal(config.method, 'put');
        assert.equal(config.url, url('boards/601/files'));
        assert.equal(config.headers.Authorization, 'Bearer old-access');
        assert.equal(config.data.getAll('files').length, 1);
        assert.equal(config.data.get('files').name, 'photo.png');
        return response(config, 200, [{fileName:'new.png'}]);
    };
    assert.equal((await boardApi.replaceBoardImages(601, [photo]))[0].fileName, 'new.png');
    respond = async config => response(config,403,{success:false,message:'권한이 없습니다.'});
    await assert.rejects(() => boardApi.replaceBoardImages(601,[photo]), error => error.response.status === 403);
});

test('coupon and product previews preserve exact fractional percentages and reject foreign currency',()=>{
    const coupon={discountType:'PERCENT',discountValue:{amount:2.3,currency:'KRW'},minOrderAmount:1000};
    assert.equal(getCouponDiscount(coupon,3000),69);
    assert.equal(getWholeWonPercentageDiscount(3000,2.3),69);
    assert.equal(getWholeWonPercentageDiscount(20000,33.3333),6666);
    assert.equal(getWholeWonPercentageDiscount(Number.MAX_SAFE_INTEGER,100),Number.MAX_SAFE_INTEGER);
    assert.equal(getWholeWonPercentageDiscount(3000,1e-7),0);
    assert.equal(getCouponDiscount({...coupon,discountValue:{amount:2.3,currency:'USD'}},3000),0);
    assert.equal(isCouponEligible({...coupon,discountValue:{amount:2.3}},3000),false);
});

test('clearing a coupon omits its ID and recomputes the usable points in the submitted order',()=>{
    const coupon={id:7,discountType:'PERCENT',discountValue:{amount:10,currency:'KRW'},minOrderAmount:18000};
    assert.deepEqual(buildPaymentOptions(coupon,18000,20000,'18000'),{usedPoints:16000,couponId:7});
    const cleared=buildPaymentOptions(undefined,18000,20000,'18000');
    assert.deepEqual(cleared,{usedPoints:18000,couponId:undefined});
    assert.equal(Object.hasOwn(JSON.parse(JSON.stringify(cleared)),'couponId'),false);
    assert.equal(buildPaymentOptions({...coupon,minOrderAmount:19000},18000,20000,'1000'),null);
});

test('clear cart accepts the real unwrapped summary and rejects logical or malformed results', async()=>{
    fixture();
    const summary={items:[],totalQuantity:0,totalAmount:{amount:0,currency:'KRW'}};
    respond=async config=>response(config,200,summary);
    assert.deepEqual(await cartApi.removeAllFromCart(123),{success:true,data:summary});
    for(const invalid of [{success:false,...summary},{success:true},{...summary,items:null},{...summary,totalQuantity:-1},{...summary,totalAmount:{amount:0,currency:'USD'}}]){
        respond=async config=>response(config,200,invalid);
        await assert.rejects(()=>cartApi.removeAllFromCart(123),/장바구니 비우기 결과/);
    }
});
