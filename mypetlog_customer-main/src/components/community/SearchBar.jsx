import { FaSearch } from "react-icons/fa";

export default function SearchBar({ keyword, setKeyword, setDebouncedKeyword }) {
    const handleSearch = () => setDebouncedKeyword(keyword);

    return (
        <div className="flex w-full">
            <input
                type="text"
                placeholder="검색어를 입력하세요"
                value={keyword}
                onChange={(e) => setKeyword(e.target.value)}
                onKeyDown={(e) => e.key === "Enter" && handleSearch()}
                className="flex-1 py-2 pl-4 pr-4 border border-gray-300 rounded-l-lg focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
            />
            <button
                onClick={handleSearch}
                className="bg-indigo-500 hover:bg-indigo-600 text-white px-4 rounded-r-lg flex items-center justify-center"
            >
                <FaSearch />
            </button>
        </div>
    );
}
