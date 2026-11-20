import {useEffect, useId, useState} from 'react';
import {PHOTO_ACCEPT, PHOTO_HINT, photoSelectionError} from './photoPolicy.js';

export default function PhotoPicker({files, onChange, maxCount = 5, disabled = false, label = '사진 첨부'}) {
    const inputId = useId();
    const [error, setError] = useState('');
    const [previews, setPreviews] = useState([]);
    useEffect(() => {
        const next = files.map(file => ({file, url: URL.createObjectURL(file)}));
        setPreviews(next);
        return () => next.forEach(item => URL.revokeObjectURL(item.url));
    }, [files]);
    const select = event => {
        const incoming = Array.from(event.target.files || []);
        event.target.value = '';
        if (!incoming.length) return;
        const next = [...files, ...incoming];
        const message = photoSelectionError(next, maxCount);
        setError(message);
        if (!message) onChange(next);
    };
    return <section aria-label={label} className="rounded-2xl border border-gray-200 bg-gray-50 p-4 sm:p-5">
        <div className="flex items-center justify-between gap-3"><h3 className="font-semibold text-gray-900">{label}</h3><span className="text-sm text-gray-500" aria-live="polite">{files.length} / {maxCount}</span></div>
        <p id={inputId + '-hint'} className="mt-2 text-xs leading-5 text-gray-500">{PHOTO_HINT}</p>
        <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
            {previews.map(({file, url}, index) => <div key={url} className="relative overflow-hidden rounded-xl border border-gray-200 bg-white">
                <img src={url} alt={'선택한 사진 ' + (index + 1)} className="aspect-square w-full object-cover"/>
                <p className="truncate px-2 py-2 text-xs text-gray-600" title={file.name}>{file.name}</p>
                <button type="button" disabled={disabled} aria-label={file.name + ' 선택 취소'} onClick={() => { setError(''); onChange(files.filter((_, position) => position !== index)); }} className="absolute right-2 top-2 rounded-full bg-gray-900/80 px-3 py-2 text-xs text-white hover:bg-gray-900 focus-visible:ring-2 focus-visible:ring-[var(--pg-primary)] disabled:opacity-50">삭제</button>
            </div>)}
            {files.length < maxCount && <div className="relative flex aspect-square items-center justify-center rounded-xl border-2 border-dashed border-[var(--pg-line)] bg-white text-[var(--pg-primary)] hover:bg-[var(--pg-soft)] focus-within:ring-2 focus-within:ring-[var(--pg-primary)]">
                <label htmlFor={inputId} className="text-center"><span aria-hidden="true" className="block text-3xl font-light">+</span><span className="mt-1 block text-sm font-medium">사진 추가</span></label>
                <input id={inputId} type="file" accept={PHOTO_ACCEPT} multiple={maxCount > 1} disabled={disabled} onChange={select} aria-describedby={inputId + '-hint'} className="absolute inset-0 h-full w-full cursor-pointer opacity-0 disabled:cursor-wait"/>
            </div>}
        </div>
        {error && <p role="alert" className="mt-3 text-sm text-red-700">{error}</p>}
    </section>;
}
