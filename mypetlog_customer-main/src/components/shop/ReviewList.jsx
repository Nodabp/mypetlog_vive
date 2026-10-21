import {FaCircleUser} from "react-icons/fa6";
import {PiStarFill} from "react-icons/pi";

export default function ReviewList({reviews}) {
    return (
        <div className="space-y-4">
            {reviews.map((r) => (
                <div key={r.id} className="border-b border-gray-300 p-4">
                    <div className="flex flex-col sm:flex-row sm:justify-between items-start sm:items-center">
            <span className="flex items-center gap-1 pb-2">
              <FaCircleUser className="text-gray-400"/>
              <span className="text-gray-600">{r.user}</span>
            </span>
                        <span className="text-sm text-gray-500">{r.date}</span>
                    </div>
                    <div className="flex items-center gap-1 text-yellow-500 mt-1">
                        {Array.from({length: r.rating || 0}, (_, i) => (
                            <PiStarFill key={i}/>
                        ))}
                    </div>
                    {r.image && (
                        <img
                            src={r.image}
                            alt="리뷰 이미지"
                            className="mt-2 w-32 h-32 sm:w-48 sm:h-48 object-cover rounded border border-gray-300"
                        />
                    )}
                    <p className="mt-2 whitespace-pre-wrap">{r.comment}</p>
                </div>
            ))}
        </div>
    );
}
