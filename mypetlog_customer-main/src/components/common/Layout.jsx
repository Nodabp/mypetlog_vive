import { Outlet, useLocation } from "react-router-dom";
import Header from "./Header";
import Footer from "./Footer";
import MobileNav from './MobileNav.jsx';
import './playground.css';

function Layout() {
    const {pathname} = useLocation();
    const purchase = /^\/shop\/(?:product\/|order(?:\/|$))|^\/toss(?:\/|$)/.test(pathname);
    return (
        <div className={`pg-shell${purchase ? '' : ' pg-shell-with-mobile-nav'}`}>
            <Header />
            <main className="pg-main">
                <Outlet />
            </main>
            <Footer />
            {!purchase && <MobileNav/>}
        </div>
    );
}

export default Layout;
