import {PawPrint} from 'lucide-react';
export default function Error({errorCode='404',textContent}) {
 return <div className="pg-error-page"><PawPrint size={48} aria-hidden="true"/><p className="pg-eyebrow">{errorCode}</p><h1>잠시 길을 잃었어요</h1><p>{textContent || '요청한 화면을 찾거나 불러오지 못했어요.'}</p><a href="/" className="pg-button">홈으로 돌아가기</a></div>;
}
