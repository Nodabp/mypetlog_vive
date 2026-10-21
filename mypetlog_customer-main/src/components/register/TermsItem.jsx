function TermsItem({ label, content, checked, onToggle, isOpen, onToggleSection }) {
    return (
        <div>
            <label className="flex items-center gap-3">
                <input
                    type="checkbox"
                    checked={checked}
                    onChange={onToggle}
                    className="w-5 h-5"
                />
                <span className="text-base">{label}</span>
                <button
                    onClick={onToggleSection}
                    className="bg-indigo-500 text-white px-1 py-0.5 rounded text-sm"
                >
                    {isOpen ? "닫기" : "보기"}
                </button>
            </label>
            {isOpen && (
                <div className="mt-4 p-4 bg-gray-100 rounded text-sm leading-relaxed max-h-[300px] overflow-y-auto">
                    {content}
                </div>
            )}
        </div>
    );
}

export default TermsItem;