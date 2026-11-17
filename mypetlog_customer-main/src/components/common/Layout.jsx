import { Outlet } from "react-router-dom";
import Header from "./Header";
import Footer from "./Footer";
import './playground.css';

function Layout() {
    return (
        <div className="pg-shell">
            <Header />
            <main className="pg-main">
                <Outlet />
            </main>
            <Footer />
        </div>
    );
}

export default Layout;
