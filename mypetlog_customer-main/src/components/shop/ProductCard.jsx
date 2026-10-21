import { Link } from "react-router-dom";
import { ShoppingCart } from "lucide-react";

const ProductCard = ({ product}) => (
    <div className="border border-indigo-100 rounded-sm shadow-md p-4 w-[23%] flex flex-col min-h-80 min-w-64">
        <Link to={`/shop/product/${product.id}`}>
            <div className="w-full h-56 flex items-center justify-center bg-indigo-500 text-white rounded-2xl overflow-hidden">
                <img
                    src={product.imageUrls?.[0]}
                    alt={product.name}
                    className="object-cover h-full w-full"
                />
            </div>
        </Link>
        <div className="mt-4 flex-1 flex flex-col justify-between">
            <Link to={`/shop/product/${product.id}`}>
                <div className="flex justify-between items-center">
                    <h1 className="font-medium text-lg">{product.name}</h1>
                    <div className="inline-block bg-indigo-500 text-gray-100 rounded px-1 py-0.5 text-xs">
                        {product.categoryName}
                    </div>
                </div>
            </Link>
            <hr className="text-indigo-100 my-2" />
            <div className="flex justify-between items-center">
                {product.discountAmount ? (
                    <>
                        <h1 className="font-extrabold text-lg text-red-600">
                            {product.finalPrice.toLocaleString()}원
                        </h1>
                        <h1 className="text-gray-400 line-through text-base">
                            {product.price.toLocaleString()}원
                        </h1>
                    </>
                ) : (
                    <h1 className="font-extrabold text-lg">
                        {product.price.toLocaleString()}원
                    </h1>
                )}
                <ShoppingCart className="text-xl" />
            </div>
        </div>
    </div>
);

export default ProductCard;