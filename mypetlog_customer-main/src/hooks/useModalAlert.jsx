import { useState } from "react";

export function useModalAlert() {
    const [isOpen, setIsOpen] = useState(false);
    const [message, setMessage] = useState("");

    const showAlert = (msg) => {
        setMessage(msg);
        setIsOpen(true);
    };

    const AlertModal = () => {
        if (!isOpen) return null;
        return (
            <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50">
                <div className="bg-white p-6 rounded-lg shadow-lg w-80">
                    <p className="text-gray-800 mb-4">{message}</p>
                    <div className="flex justify-end">
                        <button
                            onClick={() => setIsOpen(false)}
                            className="px-4 py-2 bg-indigo-500 text-white rounded hover:bg-indigo-600"
                        >
                            확인
                        </button>
                    </div>
                </div>
            </div>
        );
    };

    return { showAlert, AlertModal };
}
