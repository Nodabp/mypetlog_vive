import {useState} from "react";
import {useMutation, useQuery, useQueryClient} from "@tanstack/react-query";
import {Link, useLocation, useParams, useSearchParams} from "react-router-dom";
import {useUserStore} from "../../hooks/store/useUserStore.js";
import {getOrder, getUserOrders} from "../../api/shopApi/shopOrderApi.js";
import {getPaymentProgress} from "../../api/paymentApi/tossApi.jsx";
import {cancelOrder} from "../../api/shopApi/shopOrderItemApi.js";
import ConfirmModal from "../../components/common/ConfirmModal.jsx";
import {CANCEL_LOCKED_NOTICE, cancelErrorMessage, canonicalOrderId, orderAmount, orderCancelAvailability, orderDetailPath, orderShipment, orderStatus, orderTimestamp} from "./orderPresentation.js";

const buttonClass = "pg-button pg-button-secondary disabled:opacity-50";

function ReadError({error, retry}) {
    const location = useLocation();
    const status = error?.response?.status;
    return <div role="alert" className="my-4 space-y-3">
        <p>{status === 401 ? "로그인이 필요합니다." : status === 403 ? "이 주문에 접근할 수 없습니다." : status === 404 ? "주문을 찾을 수 없습니다." : "주문 정보를 불러오지 못했습니다."}</p>
        {status === 401 ? <Link to="/login" state={{from:location.pathname+location.search}} className={buttonClass}>로그인</Link> : ![403,404].includes(status) && <button type="button" className={buttonClass} onClick={retry}>다시 조회</button>}
    </div>;
}

function ShipmentInfo({order}) {
    const rows = orderShipment(order);
    if (!rows.length) return null;
    return <dl aria-label="배송 추적" className="text-sm space-y-1">
        {rows.map(row => <div key={row.label} className="flex gap-2"><dt className="font-medium">{row.label}</dt><dd className="break-all">{row.value}</dd></div>)}
    </dl>;
}

function CancelSection({order, userId, orderId}) {
    const queryClient = useQueryClient();
    const [confirming, setConfirming] = useState(false);
    const mutation = useMutation({
        mutationFn: () => cancelOrder(orderId),
        onSettled: () => Promise.all([
            queryClient.invalidateQueries({queryKey:["order",userId,orderId]}),
            queryClient.invalidateQueries({queryKey:["order-payment",userId,orderId]}),
            queryClient.invalidateQueries({queryKey:["orders",userId]}),
        ]),
    });
    const availability = orderCancelAvailability(order.status);
    const feedback = mutation.isError ? <p role="alert">{cancelErrorMessage(mutation.error)}</p> : mutation.isSuccess ? <p role="status">주문이 취소되었습니다.</p> : null;
    if (availability === "contact-support") return <section aria-label="주문 취소" className="space-y-2">{feedback}<p>{CANCEL_LOCKED_NOTICE}</p></section>;
    if (availability !== "cancelable") return feedback && <section aria-label="주문 취소">{feedback}</section>;
    return <section aria-label="주문 취소" className="space-y-2" aria-live="polite">
        {feedback}
        <button type="button" className={buttonClass} disabled={mutation.isPending} onClick={()=>setConfirming(true)}>{mutation.isPending ? "취소 처리 중…" : "주문 취소"}</button>
        <ConfirmModal isOpen={confirming} onClose={()=>setConfirming(false)} title="주문을 취소할까요?"
            message={order.status === "PAID" ? "결제가 전액 취소되고 사용한 쿠폰·포인트가 복원됩니다." : "결제 전 주문을 취소합니다."}
            confirmText="주문 취소" cancelText="닫기"
            onConfirm={()=>{setConfirming(false); if (!mutation.isPending) mutation.mutate();}}/>
    </section>;
}

export function Orders() {
    const location = useLocation();
    const userId = useUserStore(state => state.user?.id);
    const [params, setParams] = useSearchParams();
    const rawPage = Number(params.get("page") || 1);
    const page = Number.isSafeInteger(rawPage) && rawPage > 0 && rawPage <= 100000 ? rawPage : 1;
    const query = useQuery({queryKey:["orders",userId,page], queryFn:async () => {
        const response=await getUserOrders(userId,{page,size:10,sortBy:"createdAt",asc:false});
        if (!response?.success || !Array.isArray(response.data?.content) || !Number.isInteger(response.data.totalPages)) throw new Error("Invalid order list response");
        return response.data;
    }, enabled:!!userId, retry:false, gcTime:0});
    const data = query.data;
    return <div className="pg-page pg-form-page space-y-6">
        <Link to="/mypage">← 내 정보</Link><h1 className="text-2xl font-bold">주문 내역</h1>
        {!userId ? <Link to="/login" state={{from:location.pathname+location.search}}>로그인 후 주문 내역을 확인하세요.</Link> : query.isPending ? <p role="status">주문을 불러오는 중입니다.</p> : query.isError ? <ReadError error={query.error} retry={query.refetch}/> : <>
            {data?.content?.length ? data.content.map(order => <article key={order.orderId} className="border-b py-4 space-y-2">
                <p>{orderTimestamp(order.createdAt)} <span className="text-sm">(서버 기록 시각)</span> · 주문 #{order.orderId}</p>
                <p>{orderStatus(order.status)}</p><h2 className="font-semibold">{order.items?.[0]?.productName || "주문 상품"}{order.items?.length > 1 ? ` 외 ${order.items.length - 1}종` : ""}</h2>
                <p>{orderAmount(order)}</p><ShipmentInfo order={order}/><Link className={buttonClass} to={`${orderDetailPath(order.orderId)}?page=${page}`}>주문 상세 보기</Link>
            </article>) : <p>주문 내역이 없습니다.</p>}
            <nav aria-label="주문 페이지" className="flex gap-3 items-center">
                <button type="button" className={buttonClass} disabled={page<=1} onClick={()=>setParams({page:String(page-1)})}>이전</button>
                <span>{page} / {Math.max(data?.totalPages || 0,1)}</span>
                <button type="button" className={buttonClass} disabled={page >= (data?.totalPages || 0)} onClick={()=>setParams({page:String(page+1)})}>다음</button>
            </nav>
        </>}
    </div>;
}

export function OrderDetail() {
    const location = useLocation();
    const {orderId:rawId} = useParams();
    const orderId = canonicalOrderId(rawId);
    const userId = useUserStore(state => state.user?.id);
    const [params] = useSearchParams();
    const page = /^[1-9][0-9]{0,5}$/.test(params.get("page") || "") ? params.get("page") : "1";
    const query = useQuery({queryKey:["order",userId,orderId],queryFn:()=>getOrder(orderId),enabled:!!userId && !!orderId,retry:false,gcTime:0});
    const progress = useQuery({queryKey:["order-payment",userId,orderId],queryFn:()=>getPaymentProgress(orderId),enabled:!!userId && !!orderId && query.isSuccess,retry:false,gcTime:0});
    const order=query.data;
    return <div className="pg-page pg-form-page space-y-6">
        <Link to={`/mypage/orders?page=${page}`}>← 주문 내역</Link><h1 className="text-2xl font-bold">주문 상세</h1>
        {!userId ? <Link to="/login" state={{from:location.pathname+location.search}}>로그인 후 주문을 확인하세요.</Link> : !orderId ? <p role="alert">올바르지 않은 주문번호입니다.</p> : query.isPending ? <p role="status">주문을 불러오는 중입니다.</p> : query.isError ? <ReadError error={query.error} retry={query.refetch}/> : <>
            <p>주문 #{order.orderId} · {orderStatus(order.status)}</p><p>{orderTimestamp(order.createdAt)} (서버 기록 시각)</p>
            <section aria-label="결제 확인" className="bg-gray-50 p-4 space-y-2" aria-live="polite">
                <h2 className="font-semibold">결제 확인</h2>
                {progress.isPending ? <p>결제 상태 조회 중입니다.</p> : progress.isError ? <p>결제 상태를 불러오지 못했습니다. 결제 실패로 확정된 상태는 아닙니다.</p> : <p>{progress.data?.message}</p>}
                <button type="button" className={buttonClass} disabled={progress.isFetching} onClick={()=>progress.refetch()}>상태 새로고침</button>
                {!progress.isError && !progress.isFetching && progress.data?.canReconcile && <Link className={buttonClass} to={`/toss/fail?orderId=${orderId}`}>결제 결과 조회</Link>}
            </section>
            <section className="space-y-2"><h2 className="text-xl font-semibold">주문 상품</h2>{order.items?.map((item,index)=><article key={index} className="border-b py-3"><p>{item.productName}</p><p>{item.quantity}개</p>{item.optionName && <p className="break-words">{item.optionName}</p>}</article>)}</section>
            <section><h2 className="text-xl font-semibold">최종 주문 금액</h2><p>{orderAmount(order)}</p><p className="text-sm">할인·포인트가 반영된 서버 저장 금액입니다.</p></section>
            <section><h2 className="text-xl font-semibold">배송 정보</h2><p>{order.receiverName} · {order.receiverPhone}</p><p>{order.shippingAddress?.zipCode} {order.shippingAddress?.country} {order.shippingAddress?.state} {order.shippingAddress?.city} {order.shippingAddress?.street}</p><p>{order.deliveryMemo}</p><ShipmentInfo order={order}/></section>
            <CancelSection order={order} userId={userId} orderId={orderId}/>
        </>}
    </div>;
}
