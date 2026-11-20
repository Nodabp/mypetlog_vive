import {PHOTO_ACCEPT, photoSelectionError} from '../../components/common/photoPolicy.js';
import { useEffect, useState } from "react";
import { getPetTypeBreed } from "../../api/petApi/PetTypeNBreed.jsx";
import { addPet } from "../../api/petApi/PetApi.jsx";
import { uploadPetImage } from "../../api/petApi/PetImgApi.jsx";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { Navigate, useNavigate } from "react-router-dom";
import Modal from "../../components/community/Modal.jsx";

export default function AddPet() {
    const user = useUserStore().user;
    const navigate = useNavigate();

    const [petTypes, setPetTypes] = useState([]);
    const [category, setCategory] = useState(null);
    const [breed, setBreed] = useState(null);
    const [gender, setGender] = useState("");
    const [name, setName] = useState("");
    const [birthDate, setBirthDate] = useState("");
    const [microchipNumber, setMicrochipNumber] = useState("");
    const [notes, setNotes] = useState("");
    const [previewImage, setPreviewImage] = useState(null);
    const [imageFile, setImageFile] = useState(null);
    const [loading, setLoading] = useState(false);
    const [typesFailed,setTypesFailed]=useState(false);
    const [reload,setReload]=useState(0);
    const [createdPetId,setCreatedPetId]=useState(null);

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

    useEffect(() => {
        const fetchPetTypes = async () => {
            try {
                const res = await getPetTypeBreed();
                setPetTypes(res.data || []);
                setTypesFailed(false);
            } catch {
                setTypesFailed(true);
            }
        };
        fetchPetTypes();
    }, [reload]);

    useEffect(()=>()=>{if(previewImage)URL.revokeObjectURL(previewImage);},[previewImage]);

    const handleImageChange = (e) => {
        const file = e.target.files[0];
        e.target.value = '';
        if (file) {
            const error = photoSelectionError([file], 1);
            if (error) { showModal(error); e.target.value = ''; return; }
            setPreviewImage(URL.createObjectURL(file));
            setImageFile(file);
        } else {
            setPreviewImage(null);
            setImageFile(null);
        }
    };

    const handleSubmit = async () => {
        if(loading)return;
        if(createdPetId){navigate(`/mypage/modifypetinfo/${createdPetId}`);return;}
        if (!user?.id) {
            showModal("로그인 정보가 없습니다.");
            return;
        }
        if (!category || !breed || !gender) {
            showModal("카테고리, 품종, 성별을 선택해주세요.");
            return;
        }
        if (!name.trim() || name.trim().length>100 || !birthDate || microchipNumber.length>100 || notes.length>255) {
            showModal("이름과 생일은 필수 입력 사항입니다.");
            return;
        }

        setLoading(true);
        let registeredId=null;

        try {
            // 1️⃣ 펫 정보 등록
            const petInfo = {
                name:name.trim(),
                gender: gender === "수컷" ? "MALE" : "FEMALE",
                birthDate,
                microchipNumber,
                notes,
                breedId: breed,
            };

            const res = await addPet(user.id, [petInfo]);
            const petId = Array.isArray(res) ? res[0]?.id : res?.id;

            if (!petId) throw new Error("펫 등록 후 petId를 받을 수 없습니다.");
            registeredId=petId;setCreatedPetId(petId);

            // 2️⃣ 이미지 업로드
            if (imageFile) {
                const formData = new FormData();
                formData.append("file", imageFile);
                await uploadPetImage(petId, formData);
            }

            // 3️⃣ 완료 모달
            showModal("펫 등록이 완료되었습니다!", () => navigate("/mypage"), true);
        } catch {
            if(registeredId)showModal('기본 정보는 등록됐지만 이미지 처리에 실패했습니다. 수정 화면에서 다시 시도해주세요.',()=>navigate(`/mypage/modifypetinfo/${registeredId}`),true);
            else showModal("펫 등록 중 오류가 발생했습니다.");
        } finally {
            setLoading(false);
        }
    };

    if(!user)return <Navigate to="/login" replace/>;
    return (
        <div className="pg-page pg-form-page">
            <h1 className="text-3xl font-bold mb-10 inline-block pb-2">펫 등록</h1>
            {typesFailed && <div role="alert">품종을 불러오지 못했습니다. <button onClick={()=>setReload(value=>value+1)}>다시 불러오기</button></div>}

            {/* 카테고리 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">카테고리</h2>
                <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-6 gap-3">
                    {petTypes.map((type) => (
                        <label
                            key={type.typeId}
                            className={`flex justify-center items-center gap-2 px-4 py-2 rounded-xl border-2 cursor-pointer transition-all
                                ${
                                category === type.typeId
                                    ? "bg-[var(--pg-primary)] border-[var(--pg-primary)] text-white shadow-none scale-105"
                                    : "bg-white border-gray-300 text-gray-700 hover:bg-[var(--pg-soft)]"
                            }`}
                        >
                            <input
                                type="radio"
                                name="petCategory"
                                checked={category === type.typeId}
                                onChange={() => {
                                    setCategory(type.typeId);
                                    setBreed(null);
                                }}
                                className="sr-only"
                            />
                            <span className="font-medium">{type.typeName}</span>
                        </label>
                    ))}
                </div>
            </section>

            {/* 품종 */}
            {category && (
                <section className="mb-10">
                    <h2 className="text-xl font-semibold mb-4 text-gray-700">품종</h2>
                    <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6 gap-3">
                        {petTypes
                            .find((t) => t.typeId === category)
                            ?.breeds.map((b) => (
                                <label
                                    key={b.breedId}
                                    className={`flex justify-center items-center gap-2 px-4 py-2 rounded-xl border-2 cursor-pointer transition-all
                                        ${
                                        breed === b.breedId
                                            ? "bg-[var(--pg-primary)] border-[var(--pg-primary)] text-white shadow-none scale-105"
                                            : "bg-white border-gray-300 text-gray-700 hover:bg-[var(--pg-soft)]"
                                    }`}
                                >
                                    <input
                                        type="radio"
                                        name="petBreed"
                                        checked={breed === b.breedId}
                                        onChange={() => setBreed(b.breedId)}
                                        className="sr-only"
                                    />
                                    <span className="font-medium">{b.name}</span>
                                </label>
                            ))}
                    </div>
                </section>
            )}

            {/* 이름 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">이름</h2>
                <input aria-label="펫의 이름을 입력하세요"
                    type="text"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="펫의 이름을 입력하세요"
                    className="w-full max-w-md p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none"
                />
            </section>

            {/* 생일 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">생일</h2>
                <input aria-label="생일"
                    type="date"
                    value={birthDate}
                    onChange={(e) => setBirthDate(e.target.value)}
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
                            className={`flex items-center gap-2 px-6 py-3 rounded-xl border-2 cursor-pointer transition-all
                                ${
                                gender === g
                                    ? "bg-[var(--pg-primary)] border-[var(--pg-primary)] text-white shadow-none scale-105"
                                    : "bg-white border-gray-300 text-gray-700 hover:bg-[var(--pg-soft)]"
                            }`}
                        >
                            <input
                                type="radio"
                                name="petGender"
                                checked={gender === g}
                                onChange={() => setGender(g)}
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
                    value={microchipNumber}
                    onChange={(e) => setMicrochipNumber(e.target.value)}
                    placeholder="마이크로칩 번호를 입력하세요"
                    className="w-full p-3 border-2 border-[var(--pg-primary)] rounded-xl focus:ring-2 focus:ring-[var(--pg-primary)] outline-none"
                />
            </section>

            {/* 자기소개 */}
            <section className="mb-10">
                <h2 className="text-xl font-semibold mb-4 text-gray-700">자기소개</h2>
                <textarea aria-label="펫에 대해 소개해주세요"
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    placeholder="펫에 대해 소개해주세요"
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
                    className="block w-full text-sm text-gray-600 file:mr-4 file:py-2 file:px-4
                               file:rounded-lg file:border-0
                               file:text-sm file:font-semibold
                               file:bg-[var(--pg-primary)] file:text-white
                               hover:file:bg-[var(--pg-primary)]"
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

            {/* 등록 버튼 */}
            <div className="text-center mt-12">
                <button
                    onClick={handleSubmit}
                    disabled={loading}
                    className={`px-10 py-3 bg-[var(--pg-primary)] text-white font-semibold rounded-xl shadow-none hover:bg-[var(--pg-primary)] transition-all cursor-pointer ${
                        loading ? "opacity-50 cursor-not-allowed" : ""
                    }`}
                >
                    {loading ? "등록 중..." : "등록하기"}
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
