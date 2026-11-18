import { useLayoutEffect } from "react";
import { Outlet, useLocation, useNavigationType } from "react-router-dom";

// Each history entry has its own position, including repeated visits to one URL.
const positions = new Map();

export default function RouteScrollRestoration() {
    const location = useLocation();
    const navigationType = useNavigationType();

    useLayoutEffect(() => {
        const previous = window.history.scrollRestoration;
        window.history.scrollRestoration = "manual";
        return () => { window.history.scrollRestoration = previous; };
    }, []);

    useLayoutEffect(() => {
        const saved = navigationType === "POP" ? positions.get(location.key) : undefined;
        let lastPosition = saved || { x: 0, y: 0 };
        let restoring = true;
        let observer;
        let timer;

        const remember = () => {
            if (!restoring) lastPosition = { x: window.scrollX, y: window.scrollY };
        };
        const finish = () => {
            restoring = false;
            observer?.disconnect();
            window.clearTimeout(timer);
            remember();
        };
        const restore = () => {
            if (!restoring) return;
            if (saved) {
                window.scrollTo({ left: saved.x, top: saved.y, behavior: "instant" });
                // A same-component query change can briefly keep the old list,
                // then replace it with a spinner. Keep observing that resize
                // even if the first attempt already reached the saved offset.
                return;
            }
            if (location.hash) {
                let id;
                try { id = decodeURIComponent(location.hash.slice(1)); } catch { id = location.hash.slice(1); }
                const target = document.getElementById(id);
                if (target) {
                    target.scrollIntoView({ behavior: "instant" });
                    finish();
                }
                return;
            }
            window.scrollTo({ left: 0, top: 0, behavior: "instant" });
            finish();
        };
        const onKeyDown = (event) => {
            if (["ArrowUp", "ArrowDown", "PageUp", "PageDown", "Home", "End", " "].includes(event.key)) finish();
        };

        // API-driven pages initially render a short loading state. Retry only
        // while content is growing, and never fight the user's own scrolling.
        observer = new ResizeObserver(restore);
        observer.observe(document.body);
        timer = window.setTimeout(finish, 10000);
        if (!saved) window.scrollTo({ left: 0, top: 0, behavior: "instant" });
        restore();
        window.addEventListener("scroll", remember, { passive: true });
        window.addEventListener("wheel", finish, { passive: true });
        window.addEventListener("touchstart", finish, { passive: true });
        window.addEventListener("pointerdown", finish, { passive: true });
        window.addEventListener("keydown", onKeyDown);

        return () => {
            observer.disconnect();
            window.clearTimeout(timer);
            window.removeEventListener("scroll", remember);
            window.removeEventListener("wheel", finish);
            window.removeEventListener("touchstart", finish);
            window.removeEventListener("pointerdown", finish);
            window.removeEventListener("keydown", onKeyDown);
            positions.set(location.key, lastPosition);
            if (positions.size > 100) positions.delete(positions.keys().next().value);
        };
    }, [location.key, location.hash, navigationType]);

    return <Outlet />;
}
