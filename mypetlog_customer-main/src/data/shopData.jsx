import { FaPaw, FaEllipsisH } from "react-icons/fa";
import { MdCookie, MdToys } from "react-icons/md";
import { Bubbles, HatGlasses } from "lucide-react";

const categoryUI = [
    { id: null, label: "전체", icon: <FaPaw className="text-yellow-700 text-3xl" />, bg: "bg-red-100" },
    { id: 1, label: "사료", icon: <MdCookie className="text-amber-600 text-3xl" />, bg: "bg-yellow-100" },
    { id: 2, label: "장난감", icon: <MdToys className="text-gray-600 text-3xl" />, bg: "bg-gray-100" },
    { id: 3, label: "위생용품", icon: <Bubbles className="text-blue-400 text-3xl" />, bg: "bg-blue-100" },
    { id: 4, label: "패션", icon: <HatGlasses className="text-green-600 text-3xl" />, bg: "bg-green-100" },
    { id: 5, label: "기타", icon: <FaEllipsisH className="text-gray-700 text-3xl" />, bg: "bg-gray-100" },
];
export default categoryUI;