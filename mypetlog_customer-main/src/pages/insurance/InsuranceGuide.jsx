import {useQuery} from "@tanstack/react-query";
import {Link, useLocation, useParams} from "react-router-dom";
import {useUserStore} from "../../hooks/store/useUserStore.js";
import {getInsuranceRecommendation} from "../../api/insuranceApi/insuranceApi.js";
import "./insurance.css";

const IMPORTANCE = {HIGH: "중요도 높음", MEDIUM: "중요도 보통", LOW: "중요도 낮음"};
const buttonClass = "pg-button pg-button-secondary";

const won = (money) => money ? `월 ${Number(money.amount).toLocaleString("ko-KR")}원부터` : "정보 없음";

function safeUrl(url) {
    try {
        const parsed = new URL(url);
        return ["http:", "https:"].includes(parsed.protocol) ? parsed.href : null;
    } catch {
        return null;
    }
}

function ReadError({error, retry}) {
    const location = useLocation();
    const status = error?.response?.status;
    const message = status === 401 ? "로그인이 필요합니다." : status === 403 ? "이 반려동물의 보험 가이드를 볼 수 없습니다."
        : status === 404 ? "반려동물을 찾을 수 없습니다." : "보험 보장 가이드를 불러오지 못했습니다.";
    return <div role="alert" className="ins-state">
        <p>{message}</p>
        {status === 401 ? <Link to="/login" state={{from: location.pathname + location.search}} className={buttonClass}>로그인</Link>
            : ![403, 404].includes(status) && <button type="button" className={buttonClass} onClick={retry}>다시 조회</button>}
    </div>;
}

function ProductCard({product, needNames}) {
    const url = safeUrl(product.sourceUrl);
    const matched = product.matchedCoverageCodes || [];
    return <article className="ins-product">
        <div className="ins-product-head">
            <div><p className="ins-provider">{product.providerName}</p><h3>{product.name}</h3></div>
            <p className="ins-score" aria-label={`적합도 점수 ${product.score}점`}><strong>{product.score}</strong><span>점</span></p>
        </div>
        <p className="ins-matched"><span>충족 보장</span>{matched.length ? matched.map(code => needNames[code] || code).join(", ") : "해당 없음"}</p>
        <dl className="ins-facts">
            <div><dt>대표 보험료</dt><dd>{won(product.monthlyPremiumFrom)}</dd></div>
            <div><dt>보장 비율</dt><dd>{product.coverageRatePercent != null ? `${product.coverageRatePercent}%` : "정보 없음"}</dd></div>
        </dl>
        <p className="ins-source">
            {url ? <a href={url} target="_blank" rel="noopener noreferrer">공시 출처 보기 (새 창)</a> : "출처 링크 없음"}
            <span> · 확인일 {product.sourceCheckedAt}</span>
            {product.staleSource && <span className="ins-stale">정보 갱신 필요</span>}
        </p>
    </article>;
}

export default function InsuranceGuide() {
    const location = useLocation();
    const {petId: rawId} = useParams();
    const petId = /^[1-9][0-9]{0,17}$/.test(rawId || "") ? rawId : null;
    const userId = useUserStore(state => state.user?.id);
    const query = useQuery({
        queryKey: ["insurance-recommendation", userId, petId],
        queryFn: () => getInsuranceRecommendation(petId),
        enabled: !!userId && !!petId, retry: false, gcTime: 0,
    });
    const data = query.data;
    const needNames = Object.fromEntries((data?.coverageNeeds || []).map(n => [n.code, n.name]));

    return <div className="pg-page pg-form-page space-y-6 ins-page">
        <Link to="/mypage">← 내 정보</Link>
        <h1>보험 보장 가이드</h1>
        {!userId ? <Link to="/login" state={{from: location.pathname + location.search}}>로그인 후 확인하세요.</Link>
            : !petId ? <p role="alert">올바르지 않은 반려동물 번호입니다.</p>
            : query.isPending ? <p role="status">보험 보장 가이드를 불러오는 중입니다.</p>
            : query.isError ? <ReadError error={query.error} retry={query.refetch}/>
            : <>
                <aside className="ins-disclaimer" role="note"><strong>안내</strong>{data.disclaimer}</aside>

                <section aria-labelledby="ins-needs"><h2 id="ins-needs">필요한 보장 항목</h2>
                    {data.coverageNeeds.length ? <ul className="ins-needs">{data.coverageNeeds.map(need =>
                        <li key={need.code}><span className={`ins-badge ins-${String(need.importance).toLowerCase()}`}>{IMPORTANCE[need.importance] || need.importance}</span>
                            <div><h3>{need.name}</h3><p>{need.reason}</p></div></li>)}</ul>
                        : <p>현재 규칙에서 확인된 보장 항목이 없습니다.</p>}
                </section>

                <section aria-labelledby="ins-products"><h2 id="ins-products">참고할 만한 상품 정보</h2>
                    {data.products.length ? <div className="ins-products">{data.products.map(p => <ProductCard key={p.productId} product={p} needNames={needNames}/>)}</div>
                        : <p className="ins-empty">조건에 맞는 공시 상품 정보가 아직 없습니다.</p>}
                </section>

                <section aria-labelledby="ins-explain"><h2 id="ins-explain">안내 문단</h2>
                    <p className="ins-source-tag">{data.explanation?.source === "FALLBACK" ? "규칙 기반 안내" : "AI 생성 안내"}</p>
                    <p className="pg-prose">{data.explanation?.text}</p>
                </section>
                <p className="ins-meta">규칙 버전 {data.ruleVersion} · 생성 {String(data.generatedAt).replace("T", " ").slice(0, 16)}</p>
            </>}
    </div>;
}
