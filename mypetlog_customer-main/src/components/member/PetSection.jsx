import { FaPaw } from "react-icons/fa6";
import { BiEditAlt } from "react-icons/bi";
import { AiOutlineCloseCircle } from "react-icons/ai";
import { Link } from "react-router-dom";
import { useEffect, useState } from "react";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { deletePetById, getPetByUserId } from "../../api/petApi/PetApi.jsx";
import Modal from "../community/Modal.jsx";

export function PetSection() {
    const user = useUserStore().user;
    const [pets, setPets] = useState([]);
    const [loading, setLoading] = useState(true);

    // 모달 상태
    const [modalOpen, setModalOpen] = useState(false);
    const [modalMessage, setModalMessage] = useState("");
    const [confirmMode, setConfirmMode] = useState(false);
    const [targetPetId, setTargetPetId] = useState(null);

    // 펫 정보 불러오기
    useEffect(() => {
        if (!user) return;

        const fetchPets = async () => {
            try {
                setLoading(true);
                const data = await getPetByUserId(user.id);
                setPets(data || []);
            } catch (error) {
                console.error("펫 정보 불러오기 실패:", error);
                setPets([]);
            } finally {
                setLoading(false);
            }
        };

        fetchPets();
    }, [user]);

    // 삭제 클릭 시 모달 열기
    const handleDeleteClick = (petId) => {
        setTargetPetId(petId);
        setModalMessage("정말로 이 펫 정보를 삭제하시겠습니까?");
        setConfirmMode(true);
        setModalOpen(true);
    };

    // 삭제 실행
    const handleConfirmDelete = async () => {
        if (!targetPetId) return;
        try {
            await deletePetById(targetPetId);
            setPets((prevPets) => prevPets.filter((pet) => pet.id !== targetPetId));

            // 성공 모달
            setModalMessage("펫 정보가 성공적으로 삭제되었습니다.");
            setConfirmMode(false);
            setModalOpen(true);
        } catch (error) {
            console.error("펫 삭제 실패:", error);

            // 실패 모달
            setModalMessage("펫 삭제 중 오류가 발생했습니다.");
            setConfirmMode(false);
            setModalOpen(true);
        } finally {
            setTargetPetId(null);
        }
    };

    return (
        <div className="flex-col">
            <div className="flex items-center justify-between gap-1 text-2xl font-bold text-gray-700 mb-2 pl-2">
                <div className="flex items-center gap-1">
                    <FaPaw className="text-2xl" />
                    <span>PET</span>
                </div>
                <Link to="/mypage/addpet">
                    <button className="bg-indigo-400 text-white px-2 py-1 text-sm rounded-sm mr-2 hover:bg-indigo-500 cursor-pointer">
                        펫 등록
                    </button>
                </Link>
            </div>

            {pets.length === 0 ? (
                <div className="flex justify-center items-center bg-indigo-50 p-6 rounded-2xl shadow-md text-gray-500 font-semibold mb-10">
                    등록된 펫이 없습니다. 먼저 펫을 등록해주세요.
                </div>
            ) : (
                pets.map((pet) => (
                    <div
                        key={pet.id}
                        className="flex flex-col md:flex-row w-full gap-6 bg-indigo-50 p-4 md:p-6 mb-6 rounded-2xl shadow-md"
                    >
                        {/* 프로필 이미지 + 이름 */}
                        <div className="flex flex-col items-center gap-2 w-full md:w-1/4 flex-shrink-0">
                            <div className="bg-white w-32 md:w-40 h-32 md:h-40 rounded-full border-4 border-indigo-300 flex justify-center items-center overflow-hidden shadow-inner">
                                <img
                                    src={pet.photoUrl ? pet.photoUrl : "/placeholder-pet.png"}
                                    alt="펫 프로필"
                                    className="w-full h-full object-cover rounded-full"
                                />
                            </div>
                            <p className="font-bold text-gray-600 text-lg md:text-base">Name</p>
                            <p className="text-lg text-gray-600">{pet.name}</p>
                        </div>

                        {/* Pet 정보 */}
                        <div className="flex flex-col flex-1 md:flex-none md:w-3/4 px-0 md:px-6 mt-4 md:mt-0 min-w-[220px]">
                            <div className="flex items-center justify-between mb-2">
                                <div className="text-indigo-400 font-semibold text-lg">Pet Information</div>
                                <div className="flex gap-3">
                                    <Link to={`/mypage/modifypetinfo/${pet.id}`}>
                                        <BiEditAlt className="text-2xl text-gray-500 cursor-pointer hover:text-indigo-500" />
                                    </Link>
                                    <AiOutlineCloseCircle
                                        className="text-2xl text-gray-500 cursor-pointer hover:text-red-500"
                                        onClick={() => handleDeleteClick(pet.id)}
                                    />
                                </div>
                            </div>

                            <hr className="w-full border-dashed border-indigo-200 mb-4" />

                            <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-gray-600">
                                <div>
                                    <p className="font-bold">Birth</p>
                                    <p>{pet.birthDate}</p>
                                </div>
                                <div>
                                    <p className="font-bold">Breed</p>
                                    <p>{user.nickname}</p>
                                </div>
                                <div>
                                    <p className="font-bold">Gender</p>
                                    <p>{pet.gender}</p>
                                </div>
                                <div>
                                    <p className="font-bold">Microchip Number</p>
                                    <p>{pet.microchipNumber}</p>
                                </div>
                                <div className="col-span-1 md:col-span-2 break-words">
                                    <p className="font-bold">Note</p>
                                    <p>{pet.notes}</p>
                                </div>
                            </div>
                        </div>
                    </div>
                ))
            )}

            {/* ✅ 모달 */}
            <Modal
                isOpen={modalOpen}
                message={modalMessage}
                confirmMode={confirmMode}
                onClose={() => setModalOpen(false)}
                onConfirm={handleConfirmDelete}
            />
        </div>
    );
}
