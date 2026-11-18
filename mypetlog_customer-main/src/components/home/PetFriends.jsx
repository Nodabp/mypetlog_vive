export default function PetFriends() {
    return <div className="pg-pet-scene" role="img" aria-label="나란히 앉아 있는 크림색 강아지와 웜그레이 고양이">
        <div className="pg-scene-orbit"/><span className="pg-scene-label" aria-hidden="true">we’re better<br/>together!</span><span className="pg-scene-heart" aria-hidden="true">♥</span>
        {['dog','cat'].map(animal=><div key={animal} className={`pg-pet pg-${animal}`} aria-hidden="true"><div className="pg-pet-body"/><div className="pg-pet-head"><span className="pg-ear pg-ear-left"/><span className="pg-ear pg-ear-right"/><span className="pg-eyes"/><span className="pg-cheeks"/><span className="pg-nose"/><span className="pg-muzzle"/></div><span className="pg-collar"/></div>)}
        <span className="pg-scene-pill" aria-hidden="true">오늘도, 너랑 나랑.</span>
    </div>;
}
