import { FaUser } from "react-icons/fa";
import { BiEditAlt } from "react-icons/bi";
import { Link, useNavigate } from "react-router-dom";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import dayjs from "dayjs";
import { useEffect, useState } from "react";
import { getUserAddress } from "../../api/myPageApi/UserAddressApi.js";
import { unRegisterUser } from "../../api/myPageApi/MyPageApi.js";
import Modal from "../community/Modal.jsx";
import {DeleteUserModal} from "./DeleteUserModal.jsx";
import defaultProfile from '../../assets/react.svg';

export function UserSection() {
    const user = useUserStore().user;
    const [address, setAddress] = useState('등록된 주소 없음');
    const [phone, setPhone] = useState('');
    const [isModalOpen, setIsModalOpen] = useState(false);

    // ✅ 공통 알림 모달 상태
    const [modalState, setModalState] = useState({
        isOpen: false,
        message: "",
        onClose: () => setModalState({ ...modalState, isOpen: false }),
    });

    const navigate = useNavigate();

    const formatDate = (dateString) =>
        dateString ? dayjs(dateString).format("YYYY.MM.DD") : "";

    const formatPhone = (phone) => {
        if (!phone) return "";
        const digits = phone.replace(/\D/g, "");
        if (digits.length === 11)
            return `${digits.slice(0, 3)}-${digits.slice(3, 7)}-${digits.slice(7, 11)}`;
        if (digits.length === 10)
            return `${digits.slice(0, 3)}-${digits.slice(3, 6)}-${digits.slice(6, 10)}`;
        return phone;
    };

    useEffect(() => {
        if (!user) return;

        const fetchAddress = async () => {
            try {
                const res = await getUserAddress(user.id);

                const defaultAddr = res.find((addr) => addr.isDefault);

                if (defaultAddr) {
                    const add =
                        defaultAddr.state +
                        " " +
                        defaultAddr.city +
                        " " +
                        defaultAddr.street;
                    setAddress(add);
                    setPhone(defaultAddr.receiverPhone);
                } else {
                    setAddress('등록된 기본 주소 없음');
                    setPhone('');
                }
            } catch {
                setAddress("주소 정보를 불러오지 못했습니다.");
                setPhone('');
            }
        };

        fetchAddress();
    }, [user]);

    // 회원 탈퇴 처리
    const handleUnRegister = async (password) => {
        if (!password) {
            setModalState({
                isOpen: true,
                message: "비밀번호를 입력해주세요.",
                onClose: () => setModalState({ ...modalState, isOpen: false }),
            });
            return;
        }

        try {
            await unRegisterUser({ userId: user.id, currentPassword: password });
            setIsModalOpen(false);

            setModalState({
                isOpen: true,
                message: "회원 탈퇴가 완료되었습니다.",
                onClose: () => {
                    setModalState({ ...modalState, isOpen: false });
                    navigate("/logout"); // ✅ 탈퇴 후 로그아웃 이동
                },
            });
        } catch (err) {
            console.error(err);
            setModalState({
                isOpen: true,
                message: "탈퇴 실패: 비밀번호를 확인해주세요.",
                onClose: () => setModalState({ ...modalState, isOpen: false }),
            });
        }
    };

    return (
        <div className="flex-col mb-6">
            <div className="flex items-center gap-1 text-2xl font-bold text-gray-700 mb-2 pl-2">
                <FaUser className="text-2xl" />
                <span>USER</span>
            </div>

            {!user ? (
                <div>정보를 불러오는 중입니다...</div>
            ) : (
                <div
                    key={user.id}
                    className="flex flex-col md:flex-row w-full gap-6 border border-indigo-100 p-4 md:p-6 mb-6 rounded-2xl shadow-md"
                >
                    {/* 프로필 이미지 & 기본 정보 */}
                    <div className="flex flex-col items-center gap-4 pr-0 md:pr-6 pt-4 flex-shrink-0 md:w-1/4">
                        <div className="w-32 md:w-40 h-32 md:h-40 rounded-full border-4 border-indigo-300 overflow-hidden">
                            <img
                                src={user.profileImageUrl || defaultProfile}
                                alt="프로필"
                                className="w-full h-full object-cover rounded-full"
                            />
                        </div>
                        <div className="text-center pb-4">
                            <p className="font-semibold text-gray-600 text-lg">
                                {user.nickname}
                            </p>
                            <p className="text-gray-400 text-sm md:text-base break-words">
                                {user.email}
                            </p>
                        </div>
                    </div>

                    {/* My Information */}
                    <div className="flex flex-col flex-1 px-0 md:px-6 mt-4 md:mt-0 min-w-[220px]">
                        <div className="flex items-center justify-between mb-2">
                            <div className="text-indigo-400 font-semibold text-lg">
                                My Information
                            </div>
                            <div className="flex items-center gap-4">
                                <Link to={`/mypage/modifymyinfo/${user.id}`} aria-label="내 정보 수정">
                                    <BiEditAlt className="text-3xl text-gray-500 cursor-pointer" />
                                </Link>

                                {/* 회원 탈퇴 버튼 */}
                                <button
                                    className="px-2 py-0.5 bg-red-500 text-white rounded-lg hover:bg-red-600 transition cursor-pointer"
                                    onClick={() => setIsModalOpen(true)}
                                >
                                    회원 탈퇴
                                </button>
                            </div>
                        </div>

                        <hr className="w-full border-dashed border-indigo-200 mb-4" />

                        <div className="flex flex-col gap-3 text-gray-600">
                            <div className="flex justify-between flex-wrap">
                                <span className="font-bold">Phone</span>
                                <span className="font-medium break-words">
                                    {formatPhone(phone)}
                                </span>
                            </div>
                            <div className="flex justify-between flex-wrap">
                                <span className="font-bold">Birth</span>
                                <span className="font-medium break-words">
                                    {formatDate(user.birthDate)}
                                </span>
                            </div>
                            <div className="flex justify-between flex-wrap">
                                <span className="font-bold">Address</span>
                                <span className="font-medium break-words">{address}</span>
                            </div>
                            <div className="flex justify-between flex-wrap">
                                <span className="font-bold">Created At</span>
                                <span className="font-medium break-words">
                                    {formatDate(user.createdAt)}
                                </span>
                            </div>
                            <Link to={`/mypage/deliveryInfo/${user.id}`}>
                                <div className="flex justify-end">
                                    <button className="bg-indigo-400 text-white rounded-md px-1 py-0.5 hover:bg-indigo-500 cursor-pointer">
                                        배송지 정보
                                    </button>
                                </div>
                            </Link>
                        </div>
                    </div>
                </div>
            )}

            {/* 탈퇴 모달 */}
            <DeleteUserModal
                isOpen={isModalOpen}
                onClose={() => setIsModalOpen(false)}
                onConfirm={handleUnRegister}
            />

            {/* ✅ 공통 알림 모달 */}
            <Modal
                isOpen={modalState.isOpen}
                message={modalState.message}
                onClose={modalState.onClose}
            />
        </div>
    );
}
