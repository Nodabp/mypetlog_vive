export default function ConfirmModal({isOpen, onClose, onConfirm, title, message, confirmText = "확인", cancelText = "취소"}) {
    /* 공용 ConfirmModal */
    if (!isOpen) return null;
    return (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50" onClick={onClose}>
            <div className="bg-white p-6 rounded-lg shadow-lg w-80" onClick={(e) => e.stopPropagation()}>
                <h2 className="font-bold text-lg mb-4">{title}</h2>
                <p className="text-gray-600 mb-6">{message}</p>
                <div className="flex justify-end gap-2">
                    <button onClick={onClose}
                            className="px-4 py-2 border border-gray-300 rounded hover:bg-gray-100">{cancelText}</button>
                    <button onClick={onConfirm}
                            className="px-4 py-2 bg-indigo-500 text-white rounded hover:bg-indigo-600">{confirmText}</button>
                </div>
            </div>
        </div>
    );
}