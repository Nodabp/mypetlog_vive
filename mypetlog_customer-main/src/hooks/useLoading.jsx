import { useState } from "react";

export function useLoading(initial = true) {
    const [loading, setLoading] = useState(initial);

    const Spinner = () => (
        <div className="flex flex-col justify-center items-center py-12">
            <div className="w-16 h-16 rounded-full animate-spin shadow-lg border-4 border-gray-200
                border-t-indigo-500 border-r-indigo-400 border-b-indigo-300 border-l-indigo-600"></div>
            <div className="mt-3 text-lg font-bold text-transparent bg-clip-text bg-gradient-to-r from-indigo-500 via-indigo-400 to-indigo-600">
                Loading...
            </div>
        </div>
    );

    return { loading, setLoading, Spinner };
}
