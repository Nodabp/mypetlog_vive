import {PHOTO_ACCEPT, PHOTO_HINT, photoSelectionError} from '../../components/common/photoPolicy.js';
import {useEffect, useState} from 'react';
import {Link, Navigate, useParams} from 'react-router-dom';
import {toast} from 'react-toastify';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {getUserAddress} from '../../api/myPageApi/UserAddressApi.js';
import {updateUser} from '../../api/myPageApi/MyPageApi.js';
import {uploadProfileImage} from '../../api/myPageApi/ProfileImageApi.js';
import {loginMe} from '../../api/authApi/LoginApi.jsx';
import AddressSearch from '../../components/common/AddressSearch.jsx';

export default function ModifyMyInfo() {
    const user = useUserStore(state => state.user);
    const {userId} = useParams();
    const ownsPage = !!user && String(user.id) === userId;
    const [form, setForm] = useState({nickname:'',birthDate:'',profileImage:null});
    const [address, setAddress] = useState(null);
    const [detail, setDetail] = useState('');
    const [preview, setPreview] = useState(null);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [reload, setReload] = useState(0);

    useEffect(() => {
        if (user) setForm({nickname:user.nickname || '',birthDate:user.birthDate || '',profileImage:null});
    }, [user]);

    useEffect(() => {
        if (!ownsPage) return;
        let active = true;
        setLoading(true); setLoadError(false);
        getUserAddress(user.id).then(rows => {
            if (!active) return;
            const saved = rows.find(row => row.isDefault);
            if (saved) {
                const [street, ...rest] = (saved.street || '').split(',');
                setAddress({...saved,street}); setDetail(rest.join(',').trim());
            } else { setAddress(null); setDetail(''); }
        }).catch(() => { if (active) setLoadError(true); })
            .finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [user?.id, ownsPage, reload]);

    useEffect(() => () => { if (preview) URL.revokeObjectURL(preview); }, [preview]);

    async function handleSubmit(event) {
        event.preventDefault();
        if (submitting || loading || loadError || !ownsPage) return;
        if (!form.nickname.trim() || form.nickname.trim().length > 60) {
            toast.error('닉네임은 1~60자로 입력해주세요.'); return;
        }
        if (address && !/^01[016789]-\d{3,4}-\d{4}$/.test(address.receiverPhone)) {
            toast.error('휴대폰 번호 형식을 확인해주세요.'); return;
        }
        setSubmitting(true);
        let saved = false;
        try {
            // Upload already updates the server profile. Keep the previous image until upload succeeds.
            if (form.profileImage) {
                const uploaded = await uploadProfileImage(user.id, form.profileImage);
                if (!uploaded.success || !uploaded.data) throw new Error('Profile upload failed');
                setForm(prev => ({...prev,profileImage:null}));
                setPreview(null);
            }
            await updateUser({user:{userId:user.id,nickname:form.nickname.trim(),birthDate:form.birthDate,
                ...(address ? {city:address.city,country:address.country,state:address.state,
                    street:detail ? `${address.street}, ${detail}` : address.street,
                    zipCode:address.zipCode,receiverPhone:address.receiverPhone} : {})}});
            saved = true;
            const me = await loginMe();
            if (!me.data?.success || !me.data.data?.user) throw new Error('User reload failed');
            useUserStore.getState().setUser(me.data.data.user,localStorage.getItem('rememberMe') === 'true');
            setReload(value => value + 1);
            toast.success('내 정보가 수정되었습니다!');
        } catch {
            toast.error(saved ? '저장은 완료됐지만 최신 정보를 불러오지 못했습니다. 새로고침해 주세요.' : '회원 정보 수정에 실패했습니다. 입력값과 연결 상태를 확인해주세요.');
        } finally { setSubmitting(false); }
    }

    if (!user) return <Navigate to="/login" replace/>;
    if (!ownsPage) return <div role="alert">본인의 정보만 수정할 수 있습니다. <Link to="/mypage">마이페이지로</Link></div>;
    const inputClass='w-full min-w-0 max-w-full p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none';
    return <div className="pg-page pg-form-page">
        <h1 className="text-3xl font-bold mb-10 inline-block pb-2">내 정보 수정</h1>
        {loadError && <div role="alert">주소 정보를 불러오지 못했습니다. <button onClick={() => setReload(value => value + 1)}>다시 불러오기</button></div>}
        {loading && <div role="status">주소 정보를 불러오는 중입니다.</div>}
        <form onSubmit={handleSubmit} className="border border-[var(--pg-line)] shadow-none rounded-lg p-6 space-y-6 bg-white">
            <fieldset disabled={loading || loadError || submitting} className="min-w-0 space-y-6">
                <div><label htmlFor="profileImage" className="block mb-2 font-bold text-[var(--pg-primary)]">프로필 이미지</label>
                    <div className="flex min-w-0 flex-col items-start gap-4 sm:flex-row sm:items-center">
                        <div className="w-32 h-32 shrink-0 rounded-full border-2 border-[var(--pg-primary)] overflow-hidden flex justify-center items-center bg-gray-100">
                            {preview || user.profileImageUrl ? <img src={preview || user.profileImageUrl} alt="프로필 미리보기" className="w-full h-full object-cover"/> : <span>이미지 없음</span>}
                        </div>
                        <input id="profileImage" type="file" accept={PHOTO_ACCEPT} aria-describedby="profile-photo-hint" className="block w-full min-w-0 max-w-full text-sm text-gray-600 file:mr-3 file:rounded-lg file:border-0 file:bg-[var(--pg-primary)] file:px-4 file:py-2 file:font-semibold file:text-white hover:file:bg-[var(--pg-primary)]" onChange={event => {
                            const file=event.target.files?.[0]; if (!file) return;
                            event.target.value = '';
                            const error=photoSelectionError([file],1); if(error){ toast.error(error); event.target.value=""; return; }
                            setForm(prev => ({...prev,profileImage:file})); setPreview(URL.createObjectURL(file));
                        }}/>
                    </div><p id="profile-photo-hint" className="mt-3 text-xs leading-5 text-gray-500">{PHOTO_HINT}</p></div>
                <div><label htmlFor="birthDate" className="block mb-2 font-bold text-[var(--pg-primary)]">생년월일</label>
                    <input id="birthDate" type="date" className={inputClass} value={form.birthDate} onChange={event => setForm(prev => ({...prev,birthDate:event.target.value}))}/></div>
                <div><label htmlFor="email" className="block mb-2 font-bold text-[var(--pg-primary)]">이메일</label>
                    <input id="email" type="email" readOnly value={user.email} className={inputClass + ' bg-gray-100'}/></div>
                <div><label htmlFor="nickname" className="block mb-2 font-bold text-[var(--pg-primary)]">닉네임</label>
                    <input id="nickname" required maxLength={60} className={inputClass} value={form.nickname} onChange={event => setForm(prev => ({...prev,nickname:event.target.value}))}/></div>
                {address ? <>
                    <div><label htmlFor="phone" className="block mb-2 font-bold text-[var(--pg-primary)]">휴대폰 번호</label>
                        <input id="phone" className={inputClass} value={address.receiverPhone || ''} onChange={event => setAddress(prev => ({...prev,receiverPhone:event.target.value}))} placeholder="010-1234-5678"/></div>
                    <AddressSearch onComplete={({fullAddress,zipCode}) => {
                        const [state,city,...rest]=fullAddress.split(' ');
                        setAddress(prev => ({...prev,country:'대한민국',state,city,street:rest.join(' '),zipCode}));
                    }}/>
                    <div><label htmlFor="street" className="block mb-2 font-bold text-[var(--pg-primary)]">도로명 주소</label>
                        <input id="street" readOnly value={[address.state,address.city,address.street].filter(Boolean).join(' ')} className={inputClass + ' bg-gray-100'}/></div>
                    <div><label htmlFor="zipCode" className="block mb-2 font-bold text-[var(--pg-primary)]">우편번호</label>
                        <input id="zipCode" readOnly value={address.zipCode || ''} className={inputClass + ' bg-gray-100'}/></div>
                    <div><label htmlFor="detail" className="block mb-2 font-bold text-[var(--pg-primary)]">상세 주소</label>
                        <input id="detail" className={inputClass} value={detail} onChange={event => setDetail(event.target.value)} placeholder="상세 주소 입력"/></div>
                </> : !loading && <p>기본 배송지가 없습니다. 주소·휴대폰 번호는 <Link to={`/mypage/deliveryinfo/${user.id}`}>배송지 정보</Link>에서 기본 배송지를 등록한 뒤 수정해주세요.</p>}
                <div className="text-center mt-12"><button type="submit" className="px-10 py-3 bg-[var(--pg-primary)] text-white font-semibold rounded-xl shadow-none hover:bg-[var(--pg-primary)]">{submitting ? '저장 중...' : '저장하기'}</button></div>
            </fieldset>
        </form>
        <Link to="/mypage">마이페이지로</Link>
    </div>;
}
