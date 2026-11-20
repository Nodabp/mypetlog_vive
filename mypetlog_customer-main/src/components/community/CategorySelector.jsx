export default function CategorySelector({categories,selectedCategory,setSelectedCategory}) {
 return <div className="pg-filter-chips" role="group" aria-label="이야기 분류"><button type="button" aria-pressed={selectedCategory === null} onClick={()=>setSelectedCategory(null)}>전체</button>{categories.filter(category=>category.petTypeId!==null).map(category=><button key={category.petTypeId} type="button" aria-pressed={selectedCategory === category.petTypeId} onClick={()=>setSelectedCategory(category.petTypeId)}>{category.label}</button>)}</div>;
}
