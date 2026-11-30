import {useState} from 'react';
import {PawPrint} from 'lucide-react';

/** 채팅 목록·방 헤더용 작은 상품 썸네일. 이미지가 없거나 깨지면 아이콘을 보여준다. */
export default function ChatThumb({src, size = 'w-16 h-16'}) {
    const [failed, setFailed] = useState(null);
    return <span className={size + ' shrink-0 rounded-xl overflow-hidden bg-[var(--pg-soft)] flex items-center justify-center text-[var(--pg-primary)]'}>
        {src && failed !== src
            ? <img src={src} alt="" className="w-full h-full object-cover" loading="lazy" onError={() => setFailed(src)}/>
            : <PawPrint size={22} aria-hidden="true"/>}
    </span>;
}
