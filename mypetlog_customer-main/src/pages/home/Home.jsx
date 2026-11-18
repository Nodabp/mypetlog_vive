import {Link} from 'react-router-dom';
import {useQuery} from '@tanstack/react-query';
import {ArrowUpRight, Heart, MessageCircle, MessagesSquare, PawPrint} from 'lucide-react';
import {getPopularList} from '../../api/communityApi/boardApi.jsx';
import {useBestItems} from '../../hooks/useBestItems.js';
import {CATEGORY_MAP} from '../../data/CommunityData.jsx';
import {ActionLink, SectionHeading, SectionState} from '../../components/common/Playground.jsx';
import PetFriends from '../../components/home/PetFriends.jsx';
import HomeProductCard from '../../components/home/HomeProductCard.jsx';

export default function Home() {
    const products = useBestItems();
    const stories = useQuery({queryKey:['home','popular-stories'],queryFn:async()=>{
        const response=await getPopularList();
        if(!response.success||!Array.isArray(response.data))throw new Error('Invalid popular response');
        return response.data;
    },retry:false});
    const storyStatus=stories.isPending?'loading':stories.isError?'error':'ready';
    return <div className="pg-home pg-container">
        <section className="pg-hero" aria-labelledby="pg-hero-title"><div className="pg-hero-copy"><p className="pg-eyebrow">LITTLE PAWS, BIG LOVE</p><h1 id="pg-hero-title">같이 사는 하루,<br/>더 사랑스럽게.</h1><p className="pg-hero-description">작은 발자국으로 채워지는 일상.<br/>우리 아이의 이야기가 시작되는 곳.</p><ActionLink to="/shop">우리 아이 취향 찾기</ActionLink><p className="pg-hero-footnote">기록하고, 나누고, 함께 고르세요.</p></div><PetFriends/></section>
        <section className="pg-home-section" aria-labelledby="pg-products-title"><SectionHeading eyebrow="FOR YOUR LITTLE FRIEND" title={<span id="pg-products-title">작은 취향을 모았어요</span>} to="/shop" linkLabel="펫샵 둘러보기"/><div className="pg-product-intro"><span><PawPrint size={15} aria-hidden="true"/> 모든 친구를 위한 발견</span><p>잘 먹고, 잘 놀고, 오래 함께 걷기.</p></div><SectionState status={products.status} empty={!products.items.length} to="/shop" action="펫샵에서 둘러보기"><div className="pg-product-grid">{products.items.map((product,index)=><HomeProductCard key={product.id} product={product} index={index}/>)}</div></SectionState></section>
        <section className="pg-home-section pg-community" aria-labelledby="pg-stories-title"><div className="pg-story-intro"><div className="pg-story-mark"><MessagesSquare size={24} aria-hidden="true"/></div><div><p className="pg-eyebrow">OUR LITTLE STORIES</p><h2 id="pg-stories-title">별일 없어도, 함께라서 좋은 날</h2><p>우리 집의 작은 행복을 나눠요.</p></div><Link to="/community" className="pg-icon-link" aria-label="커뮤니티 둘러보기"><ArrowUpRight size={25} aria-hidden="true"/></Link></div><SectionState status={storyStatus} empty={!stories.data?.length} to="/community" action="커뮤니티 둘러보기"><div className="pg-story-list">{stories.data?.slice(0,3).map(post=><article key={post.id} className="pg-story"><p className="pg-eyebrow">{CATEGORY_MAP[post.petTypesId]||'반려생활'}</p><h3><Link to={`/community/board/${post.id}`}>{post.title}</Link></h3><p className="pg-story-author">{post.authorNickname||'우리의 이웃'}</p><div className="pg-story-meta"><span><Heart size={14} aria-label="좋아요"/>{post.likeCount??0}</span><span><MessageCircle size={14} aria-label="댓글"/>{post.commentCount??0}</span></div></article>)}</div></SectionState></section>
        <section className="pg-market-banner"><div><p className="pg-eyebrow">A LITTLE SECOND CHANCE</p><h2>좋았던 물건에, 새로운 친구를.</h2><p>우리 동네에서 이어가는 반려생활 이야기.</p></div><ActionLink to="/market" secondary>동네마켓 구경하기</ActionLink></section>
    </div>;
}
