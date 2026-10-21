import {useState} from "react";
import {AiOutlineClose} from "react-icons/ai";
import {PiStarFill} from "react-icons/pi";

export default function ReviewForm({onSubmit}) {
    const [newReview, setNewReview] = useState({
        rating: 5,
        comment: "",
        image: null,
        file: null,
        fileName: null,
    });

    const handleReviewChange = (e) => {
        const {name, value} = e.target;
        setNewReview((prev) => ({...prev, [name]: value}));
    };
    const handleImageChange = (e) => {
        const file = e.target.files?.[0];
        if (file) {
            setNewReview((prev) => ({
                ...prev, image: URL.createObjectURL(file),
                file, fileName: file.name,
            }));
        }
    };
    const removeImage = () => {
        setNewReview((prev) => ({...prev, image: null, file: null, fileName: null}));
    };
    const handleStarClick = (num) => {
        setNewReview((prev) => ({...prev, rating: num}));
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        const ok = await onSubmit(newReview);
        if (ok) {
            setNewReview({ rating: 5,
                comment: "",
                image: null,
                file: null,
                fileName: null });
        }
    };

    return (
        <form onSubmit={handleSubmit} className="mt-10 border border-gray-300 p-4 rounded shadow-md" encType="multipart/form-data" >
            <h2 className="font-bold text-lg mb-4">리뷰 작성하기</h2>

            <div className="flex items-center mb-3">
                {Array.from({length: 5}, (_, i) => (
                    <PiStarFill
                        key={i}
                        onClick={() => handleStarClick(i + 1)}
                        className={`cursor-pointer ${i < newReview.rating ? "text-yellow-500" : "text-gray-300"}`}
                    />
                ))}
            </div>

            <textarea
                name="comment"
                placeholder="리뷰를 입력하세요"
                value={newReview.comment}
                onChange={handleReviewChange}
                className="border border-gray-400 rounded p-2 w-full mb-3"
                rows={3}
            />

            <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center mb-3 gap-4">
                <div className="flex flex-col sm:flex-row sm:items-center gap-3 w-full sm:w-[200px]">
                    <label
                        className="inline-block text-indigo-500 border-2 border-indigo-500 bg-white px-3 py-2 rounded cursor-pointer hover:bg-indigo-50 text-center w-full">
                        파일 선택
                        <input type="file"
                               accept="image/*"
                               onChange={handleImageChange}
                               className="hidden"

                        />
                    </label>
                    {/*{newReview.fileName && (*/}
                    {/*    <span className="text-indigo-600 truncate max-w-full sm:max-w-xs">{newReview.fileName}</span>*/}
                    {/*)}*/}
                </div>

                {newReview.image && (
                    <div className="relative w-32 h-32 sm:w-48 sm:h-48 mt-2 sm:mt-0">
                        <img
                            src={newReview.image}
                            alt="미리보기"
                            className="w-full h-full object-cover rounded border border-gray-300"
                        />
                        <button
                            type="button"
                            onClick={removeImage}
                            className="absolute top-0 right-0 bg-black bg-opacity-50 text-white w-6 h-6 flex items-center justify-center rounded-full hover:bg-red-500"
                        >
                            <AiOutlineClose/>
                        </button>
                    </div>
                )}

                <button
                    type="submit"
                    className="bg-indigo-500 text-white px-6 py-2 rounded hover:bg-indigo-600 mt-2 sm:mt-0 sm:ml-auto flex-shrink-0 w-full sm:w-auto text-center"
                >
                    등록하기
                </button>
            </div>
        </form>
    );
}
