import {Link} from 'react-router-dom';
import {ArrowUpRight, PawPrint} from 'lucide-react';

export function ActionLink({to, children, secondary = false}) {
    return <Link to={to} className={`pg-action${secondary ? ' pg-action-secondary' : ''}`}>{children}<ArrowUpRight size={17} aria-hidden="true"/></Link>;
}

export function SectionHeading({eyebrow, title, to, linkLabel}) {
    return <div className="pg-section-heading"><div><p className="pg-eyebrow">{eyebrow}</p><h2>{title}</h2></div>{to && <Link className="pg-text-link" to={to}>{linkLabel}<ArrowUpRight size={16} aria-hidden="true"/></Link>}</div>;
}

export function SectionState({status, empty, children, to, action}) {
    if (status === 'loading') return <div className="pg-section-state" role="status"><div className="pg-skeleton-row" aria-hidden="true"><span/><span/><span/></div><p>작은 취향을 불러오고 있어요.</p></div>;
    if (status === 'error') return <div className="pg-section-state" role="alert"><PawPrint aria-hidden="true"/><p>지금은 정보를 불러오지 못했어요.</p>{to && <Link className="pg-text-link" to={to}>{action}</Link>}</div>;
    if (empty) return <div className="pg-section-state"><PawPrint aria-hidden="true"/><p>곧 새로운 이야기를 채워갈게요.</p>{to && <Link className="pg-text-link" to={to}>{action}</Link>}</div>;
    return children;
}
