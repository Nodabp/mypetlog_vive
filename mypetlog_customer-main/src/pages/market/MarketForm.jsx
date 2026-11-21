import {useEffect, useRef, useState} from 'react';
import {Link, useNavigate, useParams} from 'react-router-dom';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {getMarketProduct, saveMarketProduct, uploadMarketImages, marketError} from '../../api/marketApi/marketApi.js';
import {PRODUCT_STATUS} from './marketFormat.js';
import PhotoPicker from '../../components/common/PhotoPicker.jsx';

export default function MarketForm() {
    const {id} = useParams();
    const user = useUserStore(state => state.user);
    return <MarketFormContent key={`${id || 'new'}:${user?.id || 'guest'}`} id={id} user={user}/>;
}

function MarketFormContent({id, user}) {
    const navigate = useNavigate();
    const [form, setForm] = useState({title: '', description: '', price: '', conditionGrade: 'USED', status: 'ACTIVE'});
    const [files, setFiles] = useState([]);
    const [loading, setLoading] = useState(Boolean(id));
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState('');
    const [ownerId, setOwnerId] = useState(null);
    const [allowed, setAllowed] = useState(!id);
    const [savedId, setSavedId] = useState(null);
    const lock = useRef(false);
    useEffect(() => {
        let active = true;
        if (!id || !user?.id) { setLoading(false); return; }
        setLoading(true); setAllowed(false); setError('');
        getMarketProduct(id).then(product => {
            if (!active) return;
            if (Number(product.sellerId) !== Number(user.id)) throw new Error('내 판매글만 수정할 수 있습니다.');
            setForm({title: product.title, description: product.description || '', price: String(product.price), conditionGrade: product.conditionGrade || 'USED', status: product.status});
            setOwnerId(product.sellerId); setAllowed(true);
        }).catch(reason => { if (active) setError(marketError(reason)); }).finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [id, user?.id]);
    const change = event => setForm(previous => ({...previous, [event.target.name]: event.target.value}));
    const submit = async event => {
        event.preventDefault();
        if (lock.current || !allowed || !user?.id || (id && Number(ownerId) !== Number(user.id))) return;
        lock.current = true;
        setBusy(true); setError('');
        try {
            const targetId = savedId || id;
            const data = await saveMarketProduct(targetId, {title: form.title.trim(), description: form.description, price: form.price, conditionGrade: form.conditionGrade,
                ...(targetId && ['ACTIVE', 'HIDDEN'].includes(form.status) ? {status: form.status} : {})});
            if (!data?.id) throw new Error('저장 결과를 확인할 수 없습니다.');
            setSavedId(data.id);
            if (files.length) {
                try { await uploadMarketImages(data.id, files); }
                catch (reason) {
                    setError('판매글은 저장됐지만 사진 등록에 실패했습니다. 선택한 사진을 유지했습니다. 사진을 확인한 뒤 다시 저장해 주세요. ' + marketError(reason));
                    return;
                }
            }
            navigate('/market/' + data.id);
        } catch (reason) { setError(marketError(reason)); }
        finally { lock.current = false; setBusy(false); }
    };
    if (!user?.id) return <div className="pg-page pg-form-page"><Link to="/login" className="text-[var(--pg-primary)] underline">로그인 후 판매글을 등록·수정할 수 있습니다.</Link></div>;
    return <div className="pg-page pg-form-page">
        <Link to={id ? '/market/' + id : '/market'} className="text-[var(--pg-primary)]">← 돌아가기</Link>
        <h1 className="text-3xl font-bold my-6">{id ? '판매글 수정' : '판매글 등록'}</h1>
        {error && <p role="alert" className="p-4 rounded-lg bg-red-50 text-red-800 mb-5">{error}</p>}
        {savedId && <p role="status" className="mb-5">판매글은 저장되어 있습니다. 다시 저장해도 같은 글을 수정합니다. <Link className="underline" to={'/market/' + savedId}>저장된 글 보기</Link></p>}
        {loading ? <p role="status">판매글을 불러오는 중입니다.</p> : allowed && (!id || Number(ownerId) === Number(user.id)) && <form onSubmit={submit} className="space-y-5">
            <fieldset disabled={busy} className="space-y-5">
            <label className="block font-medium">상품 제목<input name="title" required maxLength={150} value={form.title} onChange={change} className="block w-full border border-gray-300 rounded-lg p-3 mt-2"/></label>
            <label className="block font-medium">가격 (원)<input name="price" readOnly={Boolean(id) && ['RESERVED', 'SOLD'].includes(form.status)} type="number" min="0" max="999999999999999" step="1" required value={form.price} onChange={change} className="block w-full border border-gray-300 rounded-lg p-3 mt-2"/></label>
            <label className="block font-medium">상품 상태<select name="conditionGrade" value={form.conditionGrade} onChange={change} className="block w-full border border-gray-300 rounded-lg p-3 mt-2"><option value="NEW">새 상품</option><option value="LIKE_NEW">거의 새 상품</option><option value="USED">사용한 상품</option></select></label>
            <label className="block font-medium">상품 설명<textarea name="description" rows={7} maxLength={4000} value={form.description} onChange={change} className="block w-full border border-gray-300 rounded-lg p-3 mt-2"/></label>
            {id && (['ACTIVE', 'HIDDEN'].includes(form.status) ? <label className="block font-medium">공개 여부<select name="status" value={form.status} onChange={change} className="block w-full border border-gray-300 rounded-lg p-3 mt-2"><option value="ACTIVE">공개</option><option value="HIDDEN">숨김</option></select></label> : <p>{PRODUCT_STATUS[form.status]} 상품입니다. 예약·완료는 받은 요청 화면에서 처리해 주세요.</p>)}
            <PhotoPicker files={files} onChange={setFiles} disabled={busy} label="상품 사진"/>
            <button disabled={busy} className="bg-[var(--pg-primary)] text-white rounded-lg px-6 py-3 disabled:opacity-50">{busy ? '저장 중…' : savedId ? '저장 다시 시도' : '판매글 저장'}</button>
            </fieldset>
        </form>}
    </div>;
}
