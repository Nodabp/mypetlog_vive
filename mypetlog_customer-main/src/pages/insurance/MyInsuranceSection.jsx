import {useState} from "react";
import {useMutation, useQuery, useQueryClient} from "@tanstack/react-query";
import {
    createInsurancePolicy,
    endInsurancePolicy,
    getInsurancePolicies,
    updateInsurancePolicy,
} from "../../api/insuranceApi/insuranceApi.js";

// 문구 기준: docs/INSURANCE_COPY_GUIDE_2026-11-28.md. 가입 권유 표현 없이 포함 여부와 확인 안내만 쓴다.
const PRIVACY_NOTE = "직접 입력한 보험사·상품 이름은 이 화면에만 표시되며 외부 AI에 전송되지 않습니다. 설명 생성에는 보장 항목 이름과 포함 여부만 사용합니다.";
const GAP_STATUS = {
    UNCOVERED: {label: "등록한 보험에 포함되지 않음", className: "ins-gap-uncovered"},
    WAITING: {label: "대기기간 중", className: "ins-gap-waiting"},
    COVERED: {label: "등록한 보험에 포함", className: "ins-gap-covered"},
};

const todayString = () => {
    const d = new Date();
    const pad = (n) => String(n).padStart(2, "0");
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
};

function saveError(error) {
    const status = error?.response?.status;
    if (status === 409) return "이미 종료된 보험은 수정할 수 없습니다.";
    if (status === 403 || status === 401) return "본인 계정에 등록된 반려동물의 보험만 관리할 수 있습니다.";
    if (status === 404) return "등록한 보험을 찾을 수 없습니다. 목록을 새로 불러와 주세요.";
    if (status === 400) return "입력 내용을 확인해 주세요. 보험 이름과 시작일(오늘 이전)이 필요합니다.";
    return "저장하지 못했습니다. 잠시 후 다시 시도해 주세요.";
}

function policyTitle(p) {
    return [p.insurerName, p.productName].filter(Boolean).join(" · ") || "이름 없는 보험";
}

function waitingText(p) {
    if (p.status !== "ACTIVE") return null;
    if (p.waitingUnknown) return "대기기간을 알 수 없음 (약관 확인 필요)";
    if (p.inWaitingPeriod) return `${p.waitingEndsOn}까지 대기기간`;
    return null;
}

function PolicyForm({petId, policy, options, onDone, onCancel}) {
    const {productOptions = [], coverageOptions = []} = options;
    const [source, setSource] = useState(policy ? (policy.registeredProduct ? "product" : "free") : (productOptions.length ? "product" : "free"));
    const [productId, setProductId] = useState(policy?.productId ? String(policy.productId) : "");
    const [insurerName, setInsurerName] = useState(policy && !policy.registeredProduct ? policy.insurerName || "" : "");
    const [productName, setProductName] = useState(policy && !policy.registeredProduct ? policy.productName || "" : "");
    const [startDate, setStartDate] = useState(policy?.startDate || "");
    const [codes, setCodes] = useState(() => new Set((policy?.coverages || []).map(c => c.code)));
    const [error, setError] = useState(null);

    const mutation = useMutation({
        mutationFn: (payload) => policy ? updateInsurancePolicy(petId, policy.id, payload) : createInsurancePolicy(petId, payload),
        onSuccess: () => onDone(policy ? "등록한 보험을 수정했습니다." : "보험을 등록했습니다."),
        onError: (err) => setError(saveError(err)),
    });

    const chooseProduct = (value) => {
        setProductId(value);
        const found = productOptions.find(p => String(p.productId) === value);
        // 공시 상품을 고르면 그 상품의 보장 항목이 기본값으로 채워지고, 이후 직접 바꿀 수 있다.
        if (found) setCodes(new Set(found.coverageCodes || []));
    };
    const toggle = (code) => setCodes(prev => {
        const next = new Set(prev);
        if (next.has(code)) next.delete(code); else next.add(code);
        return next;
    });
    const selectedProduct = productOptions.find(p => String(p.productId) === productId);

    const submit = (e) => {
        e.preventDefault();
        setError(null);
        if (!startDate) return setError("보장 시작일을 입력해 주세요.");
        if (source === "product" && !productId) return setError("공시 상품을 선택해 주세요.");
        if (source === "free" && !productName.trim()) return setError("상품 이름을 입력해 주세요.");
        const base = {startDate, coverageCodes: [...codes]};
        mutation.mutate(source === "product"
            ? {...base, productId: Number(productId)}
            : {...base, insurerName: insurerName.trim() || null, productName: productName.trim()});
    };

    return <form className="ins-review-form ins-policy-form" onSubmit={submit} aria-label={policy ? "등록한 보험 수정" : "보험 등록"}>
        <fieldset className="ins-policy-source">
            <legend>보험 정보</legend>
            <label><input type="radio" name="ins-policy-source" checked={source === "product"} disabled={!productOptions.length}
                          onChange={() => setSource("product")}/> 공시 상품에서 선택</label>
            <label><input type="radio" name="ins-policy-source" checked={source === "free"}
                          onChange={() => setSource("free")}/> 직접 입력</label>
        </fieldset>
        {source === "product" ? <div className="ins-review-field">
            <label htmlFor="ins-policy-product">공시 상품</label>
            <select id="ins-policy-product" value={productId} onChange={e => chooseProduct(e.target.value)}>
                <option value="">선택해 주세요</option>
                {productOptions.map(p => <option key={p.productId} value={p.productId}>{p.providerName} · {p.name}</option>)}
            </select>
            {selectedProduct && <span className="ins-card-note">
                {selectedProduct.waitingPeriodDays != null ? `공시 기준 대기기간 ${selectedProduct.waitingPeriodDays}일` : "대기기간은 약관 확인 필요"}
                · 보장 항목은 공시 자료로 채워지며 아래에서 바꿀 수 있습니다.
            </span>}
        </div> : <>
            <div className="ins-review-field">
                <label htmlFor="ins-policy-insurer">보험사 이름 (선택)</label>
                <input id="ins-policy-insurer" type="text" maxLength={100} value={insurerName} onChange={e => setInsurerName(e.target.value)}/>
            </div>
            <div className="ins-review-field">
                <label htmlFor="ins-policy-name">상품 이름</label>
                <input id="ins-policy-name" type="text" maxLength={100} value={productName} onChange={e => setProductName(e.target.value)}/>
            </div>
            <p className="ins-card-note">직접 입력한 보험은 대기기간을 알 수 없어 약관 확인이 필요하다고 표시됩니다.</p>
        </>}
        <div className="ins-review-field">
            <label htmlFor="ins-policy-start">보장 시작일</label>
            <input id="ins-policy-start" type="date" max={todayString()} value={startDate} onChange={e => setStartDate(e.target.value)}/>
        </div>
        <fieldset className="ins-policy-codes">
            <legend>보장 항목 (해당하는 항목을 선택)</legend>
            <div className="ins-policy-checks">
                {coverageOptions.map(c => <label key={c.code}>
                    <input type="checkbox" checked={codes.has(c.code)} onChange={() => toggle(c.code)}/> {c.name}
                </label>)}
            </div>
        </fieldset>
        {error && <p role="alert" className="ins-review-error">{error}</p>}
        <div className="ins-policy-actions">
            <button type="submit" className="pg-button pg-button-primary" disabled={mutation.isPending}>
                {mutation.isPending ? "저장 중..." : policy ? "수정 저장" : "보험 등록"}
            </button>
            <button type="button" className="pg-button pg-button-secondary" onClick={onCancel}>취소</button>
        </div>
    </form>;
}

function PolicyItem({policy, onEdit, onEnd, confirming, setConfirming, ending}) {
    const waiting = waitingText(policy);
    return <li className="ins-policy">
        <div className="ins-policy-head">
            <strong>{policyTitle(policy)}</strong>
            <span className={`ins-chip${policy.status === "ENDED" ? " ins-chip-ended" : ""}`}>{policy.status === "ACTIVE" ? "유지 중" : "종료됨"}</span>
            {policy.registeredProduct && <span className="ins-chip">공시 상품</span>}
        </div>
        <p className="ins-card-note">
            보장 시작일 {policy.startDate}{policy.endedOn ? ` · 종료일 ${policy.endedOn}` : ""}{waiting ? ` · ${waiting}` : ""}
        </p>
        <p className="ins-policy-covers">{policy.coverages.length ? policy.coverages.map(c => c.name).join(", ") : "선택한 보장 항목 없음"}</p>
        {policy.status === "ACTIVE" && <div className="ins-policy-actions">
            <button type="button" className="pg-button pg-button-secondary" onClick={() => onEdit(policy)}>수정</button>
            {confirming ? <>
                <span className="ins-card-note">종료하면 보장 공백 계산에서 제외됩니다.</span>
                <button type="button" className="pg-button pg-button-secondary" disabled={ending} onClick={() => onEnd(policy)}>종료 확인</button>
                <button type="button" className="pg-button pg-button-secondary" onClick={() => setConfirming(null)}>취소</button>
            </> : <button type="button" className="pg-button pg-button-secondary" onClick={() => setConfirming(policy.id)}>종료 처리</button>}
        </div>}
    </li>;
}

/** 내 보험: 이미 가지고 있는 보험을 등록·수정·종료한다. 보장 공백은 추천 응답의 coverageGap으로 보여 준다. */
export function MyInsuranceSection({petId, userId, gap}) {
    const queryClient = useQueryClient();
    const [editor, setEditor] = useState(null);
    const [confirmingId, setConfirmingId] = useState(null);
    const [feedback, setFeedback] = useState(null);
    const query = useQuery({
        queryKey: ["insurance-policies", userId, petId],
        queryFn: () => getInsurancePolicies(petId),
        retry: false, gcTime: 0,
    });

    const refresh = () => {
        queryClient.invalidateQueries({queryKey: ["insurance-policies", userId, petId]});
        // 보험이 바뀌면 보장 공백과 설명이 달라지므로 추천 결과도 다시 불러온다.
        queryClient.invalidateQueries({queryKey: ["insurance-recommendation", userId, petId]});
    };
    const endMutation = useMutation({
        mutationFn: (policy) => endInsurancePolicy(petId, policy.id),
        onSuccess: () => {setFeedback({type: "success", text: "보험을 종료 처리했습니다."}); setConfirmingId(null); refresh();},
        onError: (err) => {setFeedback({type: "error", text: saveError(err)}); setConfirmingId(null);},
    });
    const done = (text) => {setEditor(null); setFeedback({type: "success", text}); refresh();};

    const data = query.data;
    const policies = data?.policies || [];
    const active = policies.filter(p => p.status === "ACTIVE");
    const ended = policies.filter(p => p.status !== "ACTIVE");

    return <section aria-labelledby="ins-mine">
        <h2 id="ins-mine">내 보험</h2>
        <p className="ins-card-note">이미 가지고 있는 보험을 등록하면, 참고할 보장 항목 중 등록한 보험에 포함되지 않은 항목을 확인할 수 있습니다.</p>
        <p className="ins-card-note">{PRIVACY_NOTE}</p>
        {feedback && <p role={feedback.type === "error" ? "alert" : "status"}
                        className={feedback.type === "error" ? "ins-review-error" : "ins-review-success"}>{feedback.text}</p>}
        {query.isPending ? <p role="status" className="ins-card-note">등록한 보험을 불러오는 중입니다.</p>
            : query.isError ? <div role="alert"><p className="ins-card-note">등록한 보험을 불러오지 못했습니다.</p>
                <button type="button" className="pg-button pg-button-secondary" onClick={() => query.refetch()}>다시 시도</button></div>
            : <>
                {active.length ? <ul className="ins-policies" aria-label="유지 중인 보험">{active.map(p =>
                    editor?.id === p.id ? <li key={p.id}><PolicyForm petId={petId} policy={p} options={data} onDone={done} onCancel={() => setEditor(null)}/></li>
                        : <PolicyItem key={p.id} policy={p} onEdit={(x) => {setEditor(x); setFeedback(null);}}
                                      confirming={confirmingId === p.id} setConfirming={setConfirmingId}
                                      ending={endMutation.isPending} onEnd={(x) => endMutation.mutate(x)}/>)}</ul>
                    : <p className="ins-card-note">유지 중인 보험이 등록되어 있지 않습니다.</p>}
                {editor === "new" ? <PolicyForm petId={petId} options={data} onDone={done} onCancel={() => setEditor(null)}/>
                    : <button type="button" className="pg-button pg-button-secondary" onClick={() => {setEditor("new"); setFeedback(null);}}>보험 등록하기</button>}
                {ended.length > 0 && <details className="ins-policy-ended"><summary>종료한 보험 {ended.length}건</summary>
                    <ul className="ins-policies">{ended.map(p => <PolicyItem key={p.id} policy={p} onEdit={() => {}} confirming={false}
                                                                         setConfirming={() => {}} ending={false} onEnd={() => {}}/>)}</ul></details>}
            </>}

        {gap?.hasActivePolicy && <div className="ins-gap" aria-labelledby="ins-gap-title">
            <h3 id="ins-gap-title">보장 공백 <span className="ins-source-tag">규칙 기반</span></h3>
            <p className="ins-card-note">
                참고할 보장 항목 {gap.items.length}개 중 등록한 보험에 포함되지 않은 항목 {gap.uncoveredCount}개
                {gap.waitingCount > 0 ? `, 대기기간 중인 항목 ${gap.waitingCount}개` : ""}입니다.
            </p>
            <ul className="ins-gap-list">{gap.items.map(item => {
                const s = GAP_STATUS[item.status] || GAP_STATUS.UNCOVERED;
                return <li key={item.code} className={s.className}>
                    <strong>{item.name}</strong>
                    <span className="ins-chip">{s.label}</span>
                    {item.status === "WAITING" && item.waitingEndsOn && <span className="ins-card-note">{item.waitingEndsOn}까지</span>}
                    {item.status === "COVERED" && item.waitingUnknown && <span className="ins-card-note">대기기간 확인 불가 · 약관 확인 필요</span>}
                </li>;
            })}</ul>
            {gap.waitingUnknown && <p className="ins-card-note">직접 입력한 보험은 대기기간을 알 수 없어 약관에서 확인해야 합니다.</p>}
            {gap.note && <p className="ins-card-note">{gap.note}</p>}
        </div>}
    </section>;
}
