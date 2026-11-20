import {useEffect,useState} from 'react';
import {Link,useSearchParams} from 'react-router-dom';
import {useQuery} from '@tanstack/react-query';
import {getListByPetTypeId,getPopularList,getBoardImage} from '../../api/communityApi/boardApi.jsx';
import {toThumbnailUrl} from '../../util/fileUtil.js';
import {CATEGORIES,CATEGORY_MAP} from '../../data/CommunityData.jsx';
import SearchBar from '../../components/community/SearchBar.jsx';
import CategorySelector from '../../components/community/CategorySelector.jsx';
import PostList from '../../components/community/PostList.jsx';
import {useUserStore} from '../../hooks/store/useUserStore.js';

const positive=(value,fallback,max=100000)=>Number.isSafeInteger(Number(value))&&Number(value)>0&&Number(value)<=max?Number(value):fallback;
export default function Community(){
 const [params,setParams]=useSearchParams();
 const user=useUserStore(state=>state.user);
 const keyword=params.get('keyword') || '';
 const category=CATEGORIES.some(item=>item.petTypeId===Number(params.get('category')))?Number(params.get('category')):null;
 const page=positive(params.get('page'),1),size=positive(params.get('size'),10,100);
 const sortBy=['id','createdAt','updatedAt','title','viewCount','likeCount','commentCount'].includes(params.get('sortBy'))?params.get('sortBy'):'id';
 const asc=params.get('asc')==='true';
 const [draft,setDraft]=useState(keyword);
 const [images,setImages]=useState({});
 useEffect(()=>setDraft(keyword),[keyword]);
 const list=useQuery({queryKey:['community',category,page,size,sortBy,asc,keyword],queryFn:async()=>{
  const result=await getListByPetTypeId(category,1,{page,size,sortBy,asc,keyword});
  if(!result.success||!Array.isArray(result.data?.content))throw new Error('Invalid community response');
  return result.data;
 },retry:false});
 const popular=useQuery({queryKey:['community-popular'],queryFn:async()=>{
  const result=await getPopularList();if(!result.success||!Array.isArray(result.data))throw new Error('Invalid popular response');return result.data;
 },retry:false});
 const posts=list.data?.content;
 useEffect(()=>{
  let active=true;setImages({});
  Promise.allSettled((posts??[]).map(async post=>{const photos=await getBoardImage(post.id);return [post.id,photos?.[0]?.publicUrl?toThumbnailUrl(photos[0].publicUrl):null];}))
   .then(results=>{if(active)setImages(Object.fromEntries(results.filter(result=>result.status==='fulfilled').map(result=>result.value)));});
  return ()=>{active=false;};
 },[posts]);
 const update=changes=>{const next=new URLSearchParams(params);Object.entries(changes).forEach(([key,value])=>next.set(key,String(value??'')));setParams(next);};
 return <div className="pg-page"><header className="pg-page-heading"><div><p className="pg-eyebrow">LIFE WITH LITTLE FRIENDS</p><h1>함께 사는 이야기</h1><p>별일 없는 하루도, 나누면 특별해지니까.</p></div>{user?.id&&<Link className="pg-button" to="/community/addpage">이야기 쓰기</Link>}</header>
  <section className="pg-popular" aria-label="인기 이야기"><h2>지금 나누는 이야기</h2>{popular.isPending?<p role="status">인기 이야기를 불러오고 있어요.</p>:popular.isError?<p role="alert">인기 이야기를 불러오지 못했어요. <button onClick={()=>popular.refetch()}>다시 조회</button></p>:popular.data.length?<div className="pg-popular-grid">{popular.data.slice(0,3).map(post=><Link key={post.id} to={`/community/board/${post.id}`}><span>{CATEGORY_MAP[post.petTypesId] || '반려생활'}</span><strong>{post.title}</strong></Link>)}</div>:<p>아직 인기 이야기가 없어요.</p>}</section>
  <SearchBar keyword={draft} setKeyword={setDraft} setDebouncedKeyword={value=>update({keyword:value,page:1})}/>
  <div className="pg-community-filters"><CategorySelector categories={CATEGORIES} selectedCategory={category} setSelectedCategory={value=>update({category:value,page:1})}/></div>
  {list.isPending?<div className="ps-state" role="status">이야기를 불러오고 있어요.</div>:list.isError?<div className="ps-state" role="alert"><p>이야기를 불러오지 못했어요.</p><button className="pg-button" onClick={()=>list.refetch()}>다시 조회</button></div>:!posts.length?<div className="ps-state"><h2>아직 나눌 이야기가 없어요</h2><p>검색 조건을 바꾸거나 첫 이야기를 남겨 주세요.</p><button className="pg-button pg-button-secondary" onClick={()=>setParams({})}>전체 이야기</button></div>:<PostList posts={posts} postImages={images} categoryMap={CATEGORY_MAP}/>}
  {list.isSuccess&&list.data.totalPages>1&&<nav className="ps-pagination" aria-label="이야기 페이지"><button disabled={page<=1} onClick={()=>update({page:page-1})}>이전</button><span>{page} / {list.data.totalPages}</span><button disabled={page>=list.data.totalPages} onClick={()=>update({page:page+1})}>다음</button></nav>}
 </div>;
}
