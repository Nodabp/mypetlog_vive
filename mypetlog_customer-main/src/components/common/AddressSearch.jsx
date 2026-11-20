import {useState} from 'react';
export default function AddressSearch({onComplete}) {
    const [error,setError]=useState('');
    const handleSearch=()=>{
        if(!window.daum?.Postcode){setError('주소 검색을 불러오지 못했어요. 연결을 확인하고 다시 시도해 주세요.');return;}
        setError('');
        new window.daum.Postcode({oncomplete:data=>onComplete({fullAddress:data.roadAddress||data.jibunAddress,zipCode:data.zonecode})}).open();
    };
    return <div className="min-w-0"><button type="button" onClick={handleSearch} className="pg-button">주소 검색</button>{error&&<p role="alert" className="mt-3 text-sm text-red-700">{error}</p>}</div>;
}
