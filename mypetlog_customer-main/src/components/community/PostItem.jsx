import {Link} from 'react-router-dom';
import {Heart, MessageCircle, UserRound} from 'lucide-react';
import dayjs from 'dayjs';
import ShopMedia from '../shop/ShopMedia.jsx';

export default function PostItem({post,postImages,categoryMap}) {
 return <article className="pg-story-row"><div className="pg-story-copy"><p className="pg-eyebrow">{categoryMap[post.petTypesId] || '함께 사는 이야기'}</p><h2><Link to={`/community/board/${post.id}`}>{post.title}</Link></h2><p className="pg-story-excerpt">{post.content}</p><div className="pg-story-meta"><span><UserRound size={15} aria-hidden="true"/>{post.authorNickname}</span><span aria-label={`좋아요 ${post.likeCount ?? 0}개`}><Heart size={15} aria-hidden="true"/>{post.likeCount ?? 0}</span><span aria-label={`댓글 ${post.commentCount ?? 0}개`}><MessageCircle size={15} aria-hidden="true"/>{post.commentCount ?? 0}</span><time>{dayjs(post.createdAt).format('YYYY.MM.DD')}</time></div></div><Link to={`/community/board/${post.id}`} className="pg-story-image" aria-label={`${post.title} 사진과 본문 보기`}><ShopMedia src={postImages[post.id]} name=""/></Link></article>;
}
