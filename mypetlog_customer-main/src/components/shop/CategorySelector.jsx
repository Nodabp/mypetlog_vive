const CategorySelector = ({ categories, activeCat, onSelect }) => (
    <div className="flex justify-center flex-wrap gap-6">
        {categories.map((cat) => (
            <button
                key={cat.label}
                onClick={() => onSelect(cat.label)}
                className="flex flex-col items-center w-24 mb-4 focus:outline-none cursor-pointer"
            >
                <div
                    className={`w-20 h-20 rounded-full flex items-center justify-center mb-3 ${cat.bg} transition-transform duration-200`}
                    style={{ transform: activeCat === cat.label ? "scale(1.2)" : "scale(1)" }}
                >
                    {cat.icon}
                </div>
                <span className={`font-bold text-base text-gray-700 ${activeCat === cat.label ? "text-indigo-500" : ""}`}>
          {cat.label}
        </span>
            </button>
        ))}
    </div>
);

export default CategorySelector;
