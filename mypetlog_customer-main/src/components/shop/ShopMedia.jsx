import {useState} from 'react';
import {PawPrint} from 'lucide-react';

export default function ShopMedia({src, name, lazy = true}) {
    const [failedSource, setFailedSource] = useState(null);
    return src && failedSource !== src
        ? <img src={src} alt={name} loading={lazy ? 'lazy' : 'eager'} onError={() => setFailedSource(src)}/>
        : <div className="ps-image-empty"><PawPrint size={36} aria-hidden="true"/><span>사진을 준비하고 있어요</span></div>;
}
