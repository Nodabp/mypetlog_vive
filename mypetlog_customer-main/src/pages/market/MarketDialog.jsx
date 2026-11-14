import {useEffect, useId, useRef} from 'react';

export default function MarketDialog({title, message, note, error, busy, onClose, onConfirm, children}) {
    const reference = useRef(null);
    const titleId = useId();
    useEffect(() => {
        const dialog = reference.current;
        if (!dialog.open) dialog.showModal();
        return () => dialog.close();
    }, []);
    const button = 'rounded-lg border border-gray-300 px-4 py-2 disabled:opacity-50';
    return <dialog ref={reference} aria-labelledby={titleId} onCancel={event => { event.preventDefault(); if (!busy) onClose(); }} className="m-auto rounded-xl p-6 w-[calc(100%-2rem)] max-w-sm backdrop:bg-black/50">
        <h2 id={titleId} className="font-bold text-xl">{title}</h2>
        {children}
        <p className="mt-4">{message}</p>
        {note && <p className="text-sm text-gray-600 mt-2">{note}</p>}
        {error && <p role="alert" className="text-red-800 bg-red-50 rounded-lg p-3 mt-3">{error}</p>}
        <div className="flex justify-end gap-3 mt-6"><button autoFocus disabled={busy} className={button} onClick={onClose}>닫기</button><button disabled={busy} className={button} onClick={onConfirm}>{busy ? '처리 중…' : '확인'}</button></div>
    </dialog>;
}
