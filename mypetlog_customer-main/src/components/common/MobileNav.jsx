import {NavLink} from 'react-router-dom';
import {House, ShoppingBag, MessagesSquare, UserRound} from 'lucide-react';

export default function MobileNav() {
    return <nav className="pg-mobile-bottom" aria-label="모바일 빠른 메뉴">
        <NavLink to="/" end><House size={20} aria-hidden="true"/><span>홈</span></NavLink>
        <NavLink to="/shop"><ShoppingBag size={20} aria-hidden="true"/><span>펫샵</span></NavLink>
        <NavLink to="/community"><MessagesSquare size={20} aria-hidden="true"/><span>이야기</span></NavLink>
        <NavLink to="/mypage"><UserRound size={20} aria-hidden="true"/><span>마이</span></NavLink>
    </nav>;
}
