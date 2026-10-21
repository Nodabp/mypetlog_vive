import { TbArrowBadgeLeft, TbArrowBadgeRight } from "react-icons/tb";

const ShopPagination = ({ pageInfo, onPageChange }) => (
    <div className="flex justify-center mt-10 gap-2">
        {pageInfo.hasPrev && (
            <button onClick={() => onPageChange(pageInfo.page - 10)} className="px-3 py-2 bg-white border rounded hover:bg-gray-100 cursor-pointer">
                <TbArrowBadgeLeft className="text-xl" />
            </button>
        )}
        {Array.from({ length: pageInfo.totalPages }, (_, i) => (
            <button
                key={i}
                onClick={() => onPageChange(i+1)}
                className={`px-3 py-2 border rounded cursor-pointer ${
                    pageInfo.page === i ? "bg-indigo-500 text-white" : "bg-white hover:bg-gray-100"
                }`}
            >
                {i + 1}
            </button>
        ))}
        {pageInfo.hasNext && (
            <button onClick={() => onPageChange(pageInfo.page + 10)} className="px-3 py-2 bg-white border rounded hover:bg-gray-100 cursor-pointer">
                <TbArrowBadgeRight className="text-xl" />
            </button>
        )}
    </div>
);

export default ShopPagination;