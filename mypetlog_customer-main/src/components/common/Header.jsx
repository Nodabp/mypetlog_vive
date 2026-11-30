import {useEffect, useRef, useState} from 'react';
import {Link, NavLink, useLocation} from 'react-router-dom';
import {Menu, PawPrint, ShoppingBag, UserRound, X} from 'lucide-react';
import {useUserStore} from '../../hooks/store/useUserStore.js';

const links = [{to:'/',label:'홈',end:true},{to:'/shop',label:'펫샵'},{to:'/community',label:'커뮤니티'},{to:'/market',label:'동네마켓'}];

function HeaderContent() {
    const user = useUserStore(state=>state.user);
    const [open,setOpen] = useState(false);
    const header = useRef(null);
    const toggle = useRef(null);
    useEffect(()=>{
        if (!open) return;
        const keydown = event=>{if(event.key==='Escape'){setOpen(false);toggle.current?.focus();}};
        const outside = event=>{if(!header.current?.contains(event.target))setOpen(false);};
        document.addEventListener('keydown',keydown);
        document.addEventListener('pointerdown',outside);
        return ()=>{document.removeEventListener('keydown',keydown);document.removeEventListener('pointerdown',outside);};
    },[open]);
    return <header className="pg-header" ref={header}>
        <div className="pg-header-inner pg-container">
            <Link to="/" className="pg-brand" aria-label="MyPetLog 홈"><PawPrint size={24} aria-hidden="true"/>mypetlog.</Link>
            <nav className="pg-desktop-nav" aria-label="주 메뉴">{links.map(item=><NavLink key={item.to} to={item.to} end={item.end}>{item.label}</NavLink>)}</nav>
            <div className="pg-header-actions"><Link to="/shop/cart" className="pg-icon-link" aria-label="장바구니"><ShoppingBag size={21} aria-hidden="true"/></Link><Link to={user?'/mypage':'/login'} className="pg-account-link" aria-label={user?'내 정보':'로그인'}><UserRound size={19} aria-hidden="true"/><span>{user?'내 정보':'로그인'}</span></Link>{user&&<Link className="pg-desktop-logout" to="/logout">로그아웃</Link>}<button ref={toggle} type="button" className="pg-menu-toggle" onClick={()=>setOpen(value=>!value)} aria-expanded={open} aria-controls="pg-mobile-navigation" aria-label={open?'메뉴 닫기':'메뉴 열기'}>{open?<X aria-hidden="true"/>:<Menu aria-hidden="true"/>}</button></div>
        </div>
        <nav id="pg-mobile-navigation" className="pg-mobile-navigation pg-container" aria-label="모바일 메뉴" hidden={!open}>{links.map(item=><NavLink key={item.to} to={item.to} end={item.end} onClick={()=>setOpen(false)}>{item.label}</NavLink>)}<Link to="/contact" onClick={()=>setOpen(false)}>고객센터</Link>{user&&<Link to="/mypage/orders" onClick={()=>setOpen(false)}>주문 내역</Link>}{user&&<Link to="/market/chats" onClick={()=>setOpen(false)}>채팅</Link>}{user&&<Link to="/logout" onClick={()=>setOpen(false)}>로그아웃</Link>}</nav>
    </header>;
}

export default function Header() {
    const location = useLocation();
    const userId = useUserStore(state=>state.user?.id);
    return <HeaderContent key={`${location.pathname}:${location.search}:${userId ?? 'guest'}`}/>;
}
