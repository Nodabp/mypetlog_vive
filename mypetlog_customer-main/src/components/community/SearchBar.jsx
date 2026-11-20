import {Search} from 'lucide-react';

export default function SearchBar({keyword,setKeyword,setDebouncedKeyword}) {
 return <form className="pg-search" onSubmit={event=>{event.preventDefault();setDebouncedKeyword(keyword.trim());}}>
  <label className="sr-only" htmlFor="community-search">이야기 검색</label>
  <Search size={20} aria-hidden="true"/><input id="community-search" value={keyword} onChange={event=>setKeyword(event.target.value)} placeholder="어떤 이야기를 찾고 있나요?"/>
  <button type="submit" className="pg-button">검색</button>
 </form>;
}
