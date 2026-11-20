import {useId} from 'react';
export default function TermsItem({label,content,checked,onToggle,isOpen,onToggleSection}) {
 const id=useId();
 return <div className="pg-terms-item"><div className="flex items-center justify-between gap-4"><label className="flex items-center gap-3"><input type="checkbox" checked={checked} onChange={onToggle} className="w-5 h-5"/><span>{label}</span></label><button type="button" aria-expanded={isOpen} aria-controls={id} onClick={onToggleSection} className="pg-button pg-button-secondary">{isOpen?'닫기':'보기'}</button></div>{isOpen&&<div id={id} className="pg-terms-content">{content}</div>}</div>;
}
