import {Link} from 'react-router-dom';

export default function About(){
 return <div className="pg-page"><header className="pg-page-heading"><div><p className="pg-eyebrow">LITTLE PAWS, BIG LOVE</p><h1>같이 사는 하루를 기록해요</h1><p>반려동물과 나누는 평범한 순간, 취향, 그리고 이웃의 이야기.</p></div></header><div className="pg-about-grid"><section className="pg-panel"><h2>우리 아이의 작은 취향</h2><p>펫샵에서 상품을 살펴보고 옵션을 골라 장바구니에 담아 보세요.</p><Link className="pg-button" to="/shop">펫샵 둘러보기</Link></section><section className="pg-panel"><h2>함께 나누는 반려생활</h2><p>커뮤니티에서 일상을 나누고 동네마켓에서 이웃의 물건을 만나 보세요.</p><div className="flex gap-3 flex-wrap"><Link className="pg-button" to="/community">이야기 보기</Link><Link className="pg-button pg-button-secondary" to="/market">동네마켓</Link></div></section></div><section className="pg-about-note"><h2>포트폴리오 프로젝트</h2><p>mypetlog는 반려생활과 쇼핑 흐름을 담은 포트폴리오 프로젝트입니다. 결제와 계정 연동은 설정된 환경에 따라 이용 범위가 달라질 수 있어요.</p></section></div>;
}
