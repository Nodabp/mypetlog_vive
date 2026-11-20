import {PHOTO_ACCEPT, photoSelectionError} from '../../components/common/photoPolicy.js';
import { useEffect, useState } from "react";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { getPetByPetId, updatePetById } from "../../api/petApi/PetApi.jsx";
import { uploadPetImage } from "../../api/petApi/PetImgApi.jsx";
import { Link, Navigate, useNavigate, useParams } from "react-router-dom";
import Modal from "../../components/community/Modal.jsx";

export default function ModifyPetInfo() {
    const user = useUserStore().user;
    const { petId: petIdStr } = useParams();
    const petId = Number(petIdStr);
    const navigate = useNavigate();

    const [pet, setPet] = useState({
        id: null,
        name: "",
        birthDate: "",
        gender: "",
        microchipNumber: "",
        notes: "",
        photoUrl: "",
        breedId: 0,
        newPhoto: null,
    });

    const [loadingData, setLoadingData] = useState(true);
    const [loading, setLoading] = useState(false);
    const [previewImage, setPreviewImage] = useState(null);
    const [loadFailed,setLoadFailed]=useState(false);
    const [reload,setReload]=useState(0);

    const [modal, setModal] = useState({
        isOpen: false,
        message: "",
        onConfirm: null,
        confirmMode: false,
    });

    const genders = ["수컷", "암컷"];

    const showModal = (message, onConfirm = null, confirmMode = false) => {
        setModal({ isOpen: true, message, onConfirm, confirmMode });
    };

    // ---------------------------
    // 1️⃣ 기존 펫 정보 불러오기
    // ---------------------------
    useEffect(() => {
        if (!user?.id) return;
        if(!Number.isSafeInteger(petId)||petId<=0){setLoadFailed(true);setLoadingData(false);return;}

        const fetchPet = async () => {
            setLoadingData(true);
            setLoadFailed(false);
            try {
                const res = await getPetByPetId(petId);
                const p = res.success ? res.data : null;

                if (p) {
                    setPet({
                        id: p.id,
                        name: p.name || "",
                        birthDate: p.birthDate || "",
                        gender: p.gender || "",
                        microchipNumber: p.microchipNumber || "",
                        notes: p.notes || "",
                        photoUrl: p.photoUrl && p.photoUrl !== "NULL" ? p.photoUrl : null,
                        breedId: p.breedId || 0,
                        newPhoto: null,
                    });
                    setPreviewImage(p.photoUrl && p.photoUrl !== "NULL" ? p.photoUrl : null);
                } else {
                    setLoadFailed(true);
                    showModal("펫 정보를 불러오는 중 오류가 발생했습니다.");
                }
            } catch {
                setLoadFailed(true);
            } finally {
                setLoadingData(false);
            }
        };

        fetchPet();
    }, [petId, user?.id,reload]);

    useEffect(()=>()=>{if(previewImage?.startsWith('blob:'))URL.revokeObjectURL(previewImage);},[previewImage]);

    // ---------------------------
    // 2️⃣ 이미지 선택 시 미리보기
    // ---------------------------
    const handleImageChange = (e) => {
        const file = e.target.files[0];
        e.target.value = '';
        if (file) {
            const error = photoSelectionError([file], 1);
            if (error) { showModal(error); e.target.value = ''; return; }
            setPreviewImage(URL.createObjectURL(file));
            setPet((prev) => ({ ...prev, newPhoto: file }));
        }
    };

    // ---------------------------
    // 3️⃣ 저장 버튼 클릭
    // ---------------------------
    const handleSubmit = async () => {
        if(loading || loadingData || loadFailed)return;
        if (!pet.name.trim() || pet.name.trim().length>100 || !pet.birthDate || !pet.gender || pet.microchipNumber.length>100 || pet.notes.length>255) {
            showModal("이름, 생일, 성별은 필수 입력 사항입니다.");
            return;
        }

        if (!pet.id || !user?.id) {
            showModal("펫 정보를 불러오는 중입니다. 잠시 후 다시 시도해주세요.");
            return;
        }

        setLoading(true);
        let saved=false;

        try {
            await updatePetById(pet.id,{name:pet.name.trim(),gender:pet.gender,birthDate:pet.birthDate,
                microchipNumber:pet.microchipNumber,notes:pet.notes,breedId:pet.breedId});
            saved=true;

            if (pet.newPhoto) {
                const imageFormData = new FormData();
                imageFormData.append("file", pet.newPhoto);
                await uploadPetImage(pet.id, imageFormData);
            }

            // 수정 성공 후
            showModal("펫 정보가 수정되었습니다!", () => navigate("/mypage"), true);

        } catch {
            showModal(saved?'기본 정보는 저장됐지만 이미지 처리에 실패했습니다. 최신 정보를 다시 확인해주세요.':"펫 정보 수정 중 오류가 발생했습니다.");
        } finally {
            setLoading(false);
        }
    };

    if(!user)return <Navigate to="/login" replace/>;
    if(loadFailed)return <div role="alert">펫 정보를 불러오지 못했습니다. 본인 소유인지 확인해주세요.
        <button onClick={()=>setReload(value=>value+1)}>다시 불러오기</button><Link to="/mypage">마이페이지로</Link></div>;
    if (loadingData) {
        return (
            <div className="pg-page pg-form-page">
                펫 정보를 불러오는 중...
            </div>
        );
    }

    return (
        <div className="pg-page">
            <h1 className="text-3xl font-bold mb-10 inline-block pb-2">펫 정보 수정</h1>

            {/* 이름 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">이름</h2>
                <input aria-label="펫의 이름을 입력하세요"
                    type="text"
                    placeholder="펫의 이름을 입력하세요"
                    value={pet.name}
                    onChange={(e) => setPet({ ...pet, name: e.target.value })}
                    className="w-full max-w-md p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none"
                />
            </section>

            {/* 생일 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">생일</h2>
                <input aria-label="생일"
                    type="date"
                    value={pet.birthDate}
                    onChange={(e) => setPet({ ...pet, birthDate: e.target.value })}
                    className="w-full p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none"
                />
            </section>

            {/* 성별 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">성별</h2>
                <div className="flex gap-6">
                    {genders.map((g) => (
                        <label
                            key={g}
                            className={`flex items-center gap-2 px-6 py-3 rounded-xl border-2 cursor-pointer transition-all ${
                                (pet.gender === "MALE" && g === "수컷") ||
                                (pet.gender === "FEMALE" && g === "암컷")
                                    ? "bg-[var(--pg-primary)] border-[var(--pg-primary)] text-white shadow-none scale-105"
                                    : "bg-white border-gray-300 text-gray-700 hover:bg-[var(--pg-soft)]"
                            }`}
                        >
                            <input
                                type="radio"
                                name="petGender"
                                value={g}
                                checked={
                                    (pet.gender === "MALE" && g === "수컷") ||
                                    (pet.gender === "FEMALE" && g === "암컷")
                                }
                                onChange={() =>
                                    setPet({ ...pet, gender: g === "수컷" ? "MALE" : "FEMALE" })
                                }
                                className="sr-only"
                            />
                            <span className="font-medium">{g}</span>
                        </label>
                    ))}
                </div>
            </section>

            {/* 마이크로칩 번호 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">마이크로칩 번호</h2>
                <input aria-label="마이크로칩 번호를 입력하세요"
                    type="text"
                    placeholder="마이크로칩 번호를 입력하세요"
                    value={pet.microchipNumber}
                    onChange={(e) => setPet({ ...pet, microchipNumber: e.target.value })}
                    className="w-full p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none"
                />
            </section>

            {/* 자기소개 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">자기소개</h2>
                <textarea aria-label="펫에 대해 소개해주세요"
                    placeholder="펫에 대해 소개해주세요"
                    value={pet.notes}
                    onChange={(e) => setPet({ ...pet, notes: e.target.value })}
                    rows="4"
                    className="w-full p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none resize-none"
                />
            </section>

            {/* 이미지 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">이미지</h2>
                <input aria-label="사진 선택"
                    type="file"
                    accept={PHOTO_ACCEPT}
                    onChange={handleImageChange}
                    className="block w-full text-sm text-gray-600 file:mr-4 file:py-2 file:px-4 file:rounded-lg file:border-0 file:text-sm file:font-semibold file:bg-[var(--pg-primary)] file:text-white hover:file:bg-[var(--pg-primary)]"
                />
                {previewImage && (
                    <div className="mt-4">
                        <img
                            src={previewImage}
                            alt="미리보기"
                            className="w-40 h-40 object-cover rounded-xl border-2 shadow"
                        />
                    </div>
                )}
            </section>

            {/* 저장 버튼 */}
            <div className="text-center mt-12">
                <button
                    onClick={handleSubmit}
                    disabled={loading}
                    className={`px-10 py-3 bg-[var(--pg-primary)] text-white font-semibold rounded-xl shadow-none hover:bg-[var(--pg-primary)] transition-all cursor-pointer ${loading ? "opacity-50 cursor-not-allowed" : ""}`}
                >
                    {loading ? "저장 중..." : "저장하기"}
                </button>
            </div>

            {/* 모달 */}
            <Modal
                isOpen={modal.isOpen}
                message={modal.message}
                onClose={() => setModal({ ...modal, isOpen: false })}
                onConfirm={modal.onConfirm}
                confirmMode={modal.confirmMode}
            />
        </div>
    );
}
