import {DeliveryInfoCard} from '../../components/member/DeliveryInfoCard.jsx';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {useCallback,useEffect,useState} from 'react';
import {deleteAddress,getUserAddress,setDefaultAddress} from '../../api/myPageApi/UserAddressApi.js';
import {Link,Navigate,useParams} from 'react-router-dom';
import {toast} from 'react-toastify';

export default function DeliveryInfo() {
    const user=useUserStore(state=>state.user);
    const currentUserId=user?.id;
    const {userId}=useParams();
    const ownsPage=!!user && String(user.id)===userId;
    const [addresses,setAddresses]=useState([]);
    const [loading,setLoading]=useState(true);
    const [failed,setFailed]=useState(false);
    const [busy,setBusy]=useState(false);
    const fetchAddresses=useCallback(async()=>{
        if (!ownsPage) return;
        setLoading(true);setFailed(false);
        try {
            const rows=await getUserAddress(currentUserId);
            setAddresses([...rows].sort((a,b)=>Number(b.isDefault)-Number(a.isDefault)||a.id-b.id));
        } catch { setFailed(true);throw new Error('Address reload failed'); }
        finally { setLoading(false); }
    },[currentUserId,ownsPage]);
    useEffect(()=>{fetchAddresses().catch(()=>{});},[fetchAddresses]);
    async function mutate(addressId,remove) {
        if (busy || loading || failed) return;
        setBusy(true);let changed=false;
        try {
            if (remove) await deleteAddress(user.id,addressId);
            else await setDefaultAddress(user.id,addressId);
            changed=true;
            await fetchAddresses();
            toast.success(remove?'배송지가 삭제되었습니다.':'기본 배송지가 변경되었습니다.');
        } catch {
            toast.error(changed?'변경은 완료됐지만 목록을 불러오지 못했습니다. 다시 불러와 주세요.':'배송지 변경에 실패했습니다. 다시 시도해주세요.');
        } finally { setBusy(false); }
    }
    if (!user) return <Navigate to="/login" replace/>;
    if (!ownsPage) return <div role="alert">본인의 배송지만 조회할 수 있습니다. <Link to="/mypage">마이페이지로</Link></div>;
    return <div className="container mx-auto px-4 sm:px-6 lg:px-50 mb-10 pt-10">
        <h1 className="text-4xl font-extrabold text-center mb-8">배송지 정보</h1>
        <div className="flex justify-end mb-4"><Link to="/mypage/adddelivery" className="bg-indigo-400 text-white px-4 py-2 rounded-md">배송지 추가</Link></div>
        {loading && <p role="status">배송지를 불러오는 중입니다.</p>}
        {failed && <div role="alert">배송지를 불러오지 못했습니다. <button onClick={()=>fetchAddresses().catch(()=>{})}>다시 불러오기</button></div>}
        {!loading && !failed && addresses.length===0 && <p className="text-center text-gray-500">등록된 배송지가 없습니다.</p>}
        {!failed && addresses.map(address=><DeliveryInfoCard key={address.id} address={address} busy={busy||loading}
            onDelete={id=>mutate(id,true)} onSetDefault={id=>mutate(id,false)}/>)}
        <Link to="/mypage">마이페이지로</Link>
    </div>;
}
