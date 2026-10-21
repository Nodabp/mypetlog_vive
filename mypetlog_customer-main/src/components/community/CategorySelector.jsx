import React from "react";

export default function CategorySelector({categories, selectedCategory, setSelectedCategory}) {
    return (
        <>
            {categories.map(cat => (
                <label
                    key={cat.petTypeId}
                    className="relative cursor-pointer select-none flex flex-col items-center"
                >
                    <input
                        type="radio"
                        name="category"
                        className="peer hidden"
                        checked={selectedCategory === cat.petTypeId}
                        onChange={() => setSelectedCategory(cat.petTypeId)}
                    />
                    <div
                        className={`w-20 h-20 rounded-full flex items-center justify-center mb-2 ${cat.bg} transition-transform transform peer-checked:scale-120`}
                    >
                        {cat.icon}
                    </div>
                    <span className="font-bold text-base text-gray-700">{cat.label}</span>
                </label>
            ))}
        </>
    );
}
