import {useLayoutEffect, useId, useRef} from 'react';

export default function PlaygroundDialog({title, onClose, busy = false, children}) {
    const dialog = useRef(null);
    const titleId = useId();
    useLayoutEffect(() => {
        const node = dialog.current;
        const opener = document.activeElement;
        node.showModal();
        return () => {
            node.close();
            if (opener instanceof HTMLElement && opener.isConnected) opener.focus();
        };
    }, []);
    return <dialog ref={dialog} className="pg-dialog" aria-labelledby={titleId} aria-busy={busy} onCancel={event => {event.preventDefault(); if (!busy) onClose();}}>
        <div className="pg-dialog-heading"><h2 id={titleId}>{title}</h2><button type="button" disabled={busy} onClick={onClose} aria-label="대화상자 닫기">닫기</button></div>
        {children}
    </dialog>;
}
