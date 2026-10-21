export default function QuantityInput({ quantity, setQuantity }) {
    const handleChange = (e) => {
        const val = e.target.value;
        if (val === "") setQuantity("");
        else {
            const num = parseInt(val, 10);
            if (!isNaN(num) && num >= 1) setQuantity(num);
        }
    };
    const handleBlur = () => {
        if (quantity === "" || quantity < 1) setQuantity(1);
    };

    return (
        <div className="flex items-center gap-2 mb-3 flex-wrap">
            <span className="font-bold min-w-[50px]">수량</span>
            <input
                type="number"
                value={quantity}
                onChange={handleChange}
                onBlur={handleBlur}
                className="w-20 sm:w-24 text-center border border-gray-400 rounded p-2 min-h-[40px] focus:outline-none focus:ring-2 focus:ring-indigo-300"
                min={1}
            />
        </div>
    );
}
