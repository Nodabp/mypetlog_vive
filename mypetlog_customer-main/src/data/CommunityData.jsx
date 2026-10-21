import {FaPaw} from "react-icons/fa6";
import {FaCat, FaDog, FaDragon, FaEllipsisH, FaFeather, FaFish} from "react-icons/fa";

export const COMMUNITY_CATEGORY =  {null: "전체", 1: "강아지", 2: "고양이", 3: "조류", 4: "파충류", 5: "어류", 6: "기타"};

export const CATEGORIES = [
    {petTypeId: null, icon: <FaPaw className="text-red-400 text-3xl"/>, label: '전체', bg: 'bg-red-100'},
    {petTypeId: 1, icon: <FaDog className="text-yellow-600 text-3xl"/>, label: '강아지', bg: 'bg-yellow-100'},
    {petTypeId: 2, icon: <FaCat className="text-gray-600 text-3xl"/>, label: '고양이', bg: 'bg-gray-100'},
    {petTypeId: 3, icon: <FaFeather className="text-blue-400 text-3xl"/>, label: '조류', bg: 'bg-blue-100'},
    {petTypeId: 4, icon: <FaDragon className="text-green-600 text-3xl"/>, label: '파충류', bg: 'bg-green-100'},
    {petTypeId: 5, icon: <FaFish className="text-blue-500 text-3xl"/>, label: '어류', bg: 'bg-blue-100'},
    {petTypeId: 6, icon: <FaEllipsisH className="text-gray-500 text-3xl"/>, label: '기타', bg: 'bg-gray-100'},
];

export const CATEGORY_MAP = {
    1: "강아지",
    2: "고양이",
    3: "조류",
    4: "파충류",
    5: "어류",
    6: "기타"
};