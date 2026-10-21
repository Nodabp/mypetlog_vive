import { useState } from "react";

export default function DeleteUserModal({ isOpen, onClose, onConfirm }) {
    const [password, setPassword] = useState("");

    if (!isOpen) return null;

    return (
        <div
            className="fixed inset-0 bg-black/50 flex items-center justify-center z-50"
            onClick={onClose}
        >
            <div
                className="bg-white p-6 rounded-lg shadow-lg w-80"
                onClick={(e) => e.stopPropagation()}
            >
                {/* 블록 요소만 사용, <p> 안에 div 없음 */}
                <div className="flex flex-col gap-3 text-gray-700 mb-4">
                    <div>정말로 회원 탈퇴하시겠습니까?</div>
                    <input
                        type="password"
                        placeholder="현재 비밀번호"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        className="border border-gray-300 rounded px-2 py-1 w-full"
                    />
                </div>

                <div className="flex justify-end gap-2">
                    <button
                        onClick={onClose}
                        className="px-4 py-2 border rounded hover:bg-gray-100"
                    >
                        취소
                    </button>
                    <button
                        onClick={() => onConfirm(password)}
                        className="px-4 py-2 bg-red-500 text-white rounded hover:bg-red-600"
                    >
                        탈퇴
                    </button>
                </div>
            </div>
        </div>
    );
}
