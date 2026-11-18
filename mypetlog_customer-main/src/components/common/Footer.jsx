import {Link} from 'react-router-dom';
export default function Footer() {
    return <footer className="pg-footer"><div className="pg-container pg-footer-inner"><div><Link to="/" className="pg-brand">mypetlog.</Link><p>작은 발자국으로 채워가는, 함께하는 하루.</p><p className="pg-portfolio-note">반려생활 서비스 포트폴리오 프로젝트</p></div><nav aria-label="하단 메뉴"><Link to="/about">서비스 소개</Link><Link to="/contact">고객센터</Link><Link to="/terms">이용약관</Link><Link to="/privacy">개인정보처리방침</Link></nav><small>© {new Date().getFullYear()} MyPetLog</small></div></footer>;
}
