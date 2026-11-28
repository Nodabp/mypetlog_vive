import {useState} from "react";
import {useQuery} from "@tanstack/react-query";
import {Link, useLocation, useParams} from "react-router-dom";
import {useUserStore} from "../../hooks/store/useUserStore.js";
import {getInsuranceRecommendation} from "../../api/insuranceApi/insuranceApi.js";
import "./insurance.css";

// 문구 기준: docs/INSURANCE_COPY_GUIDE_2026-11-28.md (§1 안내, §2 요소별 문구)
const IMPORTANCE = {HIGH: "우선 확인", MEDIUM: "함께 확인", LOW: "참고 항목"};
const NOTICE_SHORT = "본 화면은 반려동물 보장 항목을 참고할 수 있도록 공시 자료를 정리한 정보 제공 서비스이며, 특정 보험 상품의 가입 권유·중개·판매를 하지 않습니다.";
const NOTICE_LONG = "본 화면은 특정 보험 상품의 가입을 권유하거나 중개하지 않으며, 수익이나 제휴 없이 공개 공시 자료를 기준으로 참고 정보를 제공합니다. 표시되는 보장 항목과 상품 목록은 사전에 정의된 규칙에 따라 정리되며, 설명 문구 생성 시 반려동물의 이름·연락처·건강 기록 원문은 외부 AI에 전송하지 않고 종·품종·나이 구간 등 일반 파생 정보만 사용합니다. 게시된 정보는 확인일 기준 공시 자료를 요약한 것이므로 최신 내용과 차이가 있을 수 있습니다. 정확한 가입 가능 여부와 보장 조건은 반드시 해당 보험사의 공식 안내 페이지와 약관을 직접 확인하시기 바랍니다.";
const EXPLANATION = {
    LLM: {label: "규칙 근거 AI 요약", note: "사전 정의된 규칙으로 정리된 공시 정보를 바탕으로 AI가 작성한 참고 설명입니다."},
    FALLBACK: {label: "규칙 기반 요약", note: "현재 규칙 근거를 바탕으로 자동 생성된 기본 요약이 표시되고 있습니다."},
};
const ERRORS = {
    401: {title: "로그인이 필요합니다", body: "로그인 후 보장 가이드를 확인하실 수 있습니다."},
    403: {title: "해당 반려동물 정보에 접근할 수 없습니다", body: "본인 계정에 등록된 반려동물의 보장 가이드만 조회할 수 있습니다."},
    404: {title: "등록된 반려동물이 없습니다", body: "반려동물 정보를 먼저 등록하시면 종과 나이에 맞는 참고 보장 항목과 공시 상품 정보를 확인하실 수 있습니다."},
    429: {title: "요청이 많아 잠시 대기 중입니다", body: "안정적인 서비스 제공을 위해 단시간 요청 횟수가 제한되어 있습니다. 잠시 후 다시 확인해 주세요."},
    default: {title: "보장 가이드 정보를 불러오지 못했습니다", body: "일시적인 통신 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."},
};
const HISTORY_NOTE = "켜면 등록된 진료 기록에서 서버가 보장 항목만 분류해 반영합니다. 병명·치료 내용 원문은 화면 응답과 외부 AI 전송에 포함되지 않습니다.";
const SOURCE_LABEL = {HEALTH_HISTORY: "진료 기록 반영"};
const CHECK = "약관 확인 필요";
const buttonClass = "pg-button pg-button-secondary";

const won = (money) => money ? `공시 기준 월 ${Number(money.amount).toLocaleString("ko-KR")}원부터` : CHECK;

function safeUrl(url) {
    try {
        const parsed = new URL(url);
        return ["http:", "https:"].includes(parsed.protocol) ? parsed.href : null;
    } catch {
        return null;
    }
}

function NoticeBox() {
    return <aside className="ins-disclaimer" role="note">
        <p><strong>안내</strong>{NOTICE_SHORT}</p>
        <details><summary>자세히 보기</summary><p>{NOTICE_LONG}</p></details>
    </aside>;
}

function ReadError({error, retry}) {
    const location = useLocation();
    const status = error?.response?.status;
    const msg = ERRORS[status] || ERRORS.default;
    return <div role="alert" className="ins-state">
        <h2>{msg.title}</h2>
        <p>{msg.body}</p>
        {status === 401 ? <Link to="/login" state={{from: location.pathname + location.search}} className={buttonClass}>로그인</Link>
            : [403, 404].includes(status) ? <Link to="/mypage" className={buttonClass}>{status === 403 ? "내 반려동물 목록으로 이동" : "반려동물 등록하기"}</Link>
            : <button type="button" className={buttonClass} onClick={retry}>{status === 429 ? "잠시 후 다시 시도" : "다시 시도"}</button>}
    </div>;
}

function ProductCard({product, needNames}) {
    const url = safeUrl(product.sourceUrl);
    const matched = product.matchedCoverageCodes || [];
    return <article className="ins-product">
        <h3>{product.providerName} · {product.name}</h3>
        <p className="ins-matched"><span>조건과 일치하는 보장 항목</span>{matched.length ? matched.map(code => needNames[code] || code).join(", ") : "해당 없음"}</p>
        <dl className="ins-facts">
            <div><dt>대표 보험료</dt><dd>{won(product.monthlyPremiumFrom)}</dd></div>
            <div><dt>보장비율</dt><dd>{product.coverageRatePercent != null ? `${product.coverageRatePercent}%` : CHECK}</dd></div>
            <div><dt>자기부담금</dt><dd>{CHECK}</dd></div>
            <div><dt>대기기간</dt><dd>{CHECK}</dd></div>
        </dl>
        <p className="ins-source">
            <span>출처: {product.providerName} 공식 공시 · 확인일: {product.sourceCheckedAt}</span>
            {product.staleSource && <span className="ins-stale">정보 갱신 필요</span>}
        </p>
        {product.staleSource && <p className="ins-stale-note">확인일({product.sourceCheckedAt})로부터 180일 이상 경과한 정보입니다. 현재 판매 여부와 보장 조건이 변경되었을 수 있으니 보험사 공식 페이지에서 최신 약관을 확인해 주세요.</p>}
        {url && <a className={`${buttonClass} ins-official`} href={url} target="_blank" rel="noopener noreferrer">{product.providerName} 공식 안내 보기 (새 탭)</a>}
        <p className="ins-card-note">공시 자료 요약이며, 실제 가입 조건과 면책 사항은 공식 약관과 다를 수 있습니다.</p>
    </article>;
}

export default function InsuranceGuide() {
    const location = useLocation();
    const {petId: rawId} = useParams();
    const petId = /^[1-9][0-9]{0,17}$/.test(rawId || "") ? rawId : null;
    const userId = useUserStore(state => state.user?.id);
    const [useHealthHistory, setUseHealthHistory] = useState(false);
    const query = useQuery({
        queryKey: ["insurance-recommendation", userId, petId, useHealthHistory],
        queryFn: () => getInsuranceRecommendation(petId, useHealthHistory),
        enabled: !!userId && !!petId, retry: false, gcTime: 0,
    });
    const data = query.data;
    const explain = EXPLANATION[data?.explanation?.source] || EXPLANATION.FALLBACK;
    const history = data?.healthHistory;
    const needNames = Object.fromEntries((data?.coverageNeeds || []).map(n => [n.code, n.name]));

    return <div className="pg-page pg-form-page space-y-6 ins-page">
        <Link to="/mypage">← 내 정보</Link>
        <h1>펫보험 보장 가이드</h1>
        <NoticeBox/>
        {!!userId && !!petId && <div className="ins-history-toggle">
            <label><input type="checkbox" checked={useHealthHistory} onChange={e => setUseHealthHistory(e.target.checked)}/> <strong>진료 기록 반영</strong></label>
            <p className="ins-card-note">{HISTORY_NOTE}</p>
        </div>}
        {!userId ? <Link to="/login" state={{from: location.pathname + location.search}}>로그인 후 확인하세요.</Link>
            : !petId ? <p role="alert">올바르지 않은 반려동물 번호입니다.</p>
            : query.isPending ? <p role="status">보장 가이드 정보를 불러오는 중입니다.</p>
            : query.isError ? <ReadError error={query.error} retry={query.refetch}/>
            : <>
                <section aria-labelledby="ins-needs"><h2 id="ins-needs">참고할 보장 항목 <span className="ins-source-tag">규칙 기반</span></h2>
                    {useHealthHistory && (history?.tags?.length ? <div className="ins-history">
                        <ul className="ins-chips" aria-label="반영된 진료 기록">{history.tags.map(t =>
                            <li key={t.code} className="ins-chip">{t.label} 관련 진료 · 최근 {t.latestVisitMonth}</li>)}</ul>
                        {history.caution && history.cautionText && <p className="ins-stale-note" role="note">{history.cautionText}</p>}
                    </div> : <p className="ins-card-note">반영할 최근 진료 기록이 없어 기본 결과를 보여 드립니다.</p>)}
                    {data.coverageNeeds.length ? <ul className="ins-needs">{data.coverageNeeds.map(need =>
                        <li key={need.code}><span className={`ins-badge ins-${String(need.importance).toLowerCase()}`}>{IMPORTANCE[need.importance] || need.importance}</span>
                            <div><h3>{need.name}{SOURCE_LABEL[need.source] && <span className="ins-chip ins-chip-inline">{SOURCE_LABEL[need.source]}</span>}</h3><p>{need.reason}</p></div></li>)}</ul>
                        : <p>현재 규칙에서 확인된 참고 보장 항목이 없습니다.</p>}
                    <p className="ins-card-note">일반적인 품종·연령 통계 기반 참고 정보이며, 개별 반려동물의 건강 상태를 진단하지 않습니다.</p>
                </section>

                <section aria-labelledby="ins-products"><h2 id="ins-products">조건에 맞는 공시 상품 (참고)</h2>
                    {data.products.length ? <div className="ins-products">{data.products.map(p => <ProductCard key={p.productId} product={p} needNames={needNames}/>)}</div>
                        : <div className="ins-empty"><h3>조건에 맞는 공시 상품이 아직 없습니다</h3>
                            <p>입력하신 반려동물의 종·나이 기준에 해당하는 검수 완료 공시 상품이 현재 등록되어 있지 않습니다. 참고할 보장 항목을 먼저 확인하거나, 각 보험사 공식 안내 페이지에서 최신 상품 정보를 확인해 보실 수 있습니다.</p></div>}
                </section>

                <section aria-labelledby="ins-explain"><h2 id="ins-explain">참고 설명</h2>
                    <p><span className="ins-source-tag">{explain.label}</span>{data.explanation?.source === "LLM" && <span className="ins-source-tag ins-ai-tag">AI 분석</span>}</p>
                    <p className="ins-card-note">{explain.note}</p>
                    <p className="pg-prose">{data.explanation?.text}</p>
                </section>
                <p className="ins-meta">규칙 버전 {data.ruleVersion} · 생성 {String(data.generatedAt).replace("T", " ").slice(0, 16)}</p>
            </>}
    </div>;
}
