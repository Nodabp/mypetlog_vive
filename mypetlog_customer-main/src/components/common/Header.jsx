import {useEffect, useRef, useState} from "react";
import {Link} from "react-router-dom";
import {LogOut, Menu, ShoppingCartIcon, X} from "lucide-react";
import {useUserStore} from "../../hooks/store/useUserStore.js";

const navItems = [
    {path: "/", label: "홈"},
    {path: "/shop", label: "쇼핑몰"},
    {path: "/market", label: "중고거래"},
    {path: "/community", label: "커뮤니티"},
    {path: "/contact", label: "고객센터"}
];

export default function Header() {
    const [isOpen, setIsOpen] = useState(false);
    const [isModalOpen, setIsModalOpen] = useState(false);
    const modalRef = useRef(null);
    const user = useUserStore((state) => state.user);

    const toggleMenu = () => setIsOpen((prev) => !prev);
    const toggleModal = () => setIsModalOpen((prev) => !prev);

    // 모달 외부 클릭 시 닫기
    useEffect(() => {
        const handleClickOutside = (e) => {
            if (modalRef.current && !modalRef.current.contains(e.target)) {
                setIsModalOpen(false);
            }
        };
        document.addEventListener("mousedown", handleClickOutside);
        return () => document.removeEventListener("mousedown", handleClickOutside);
    }, []);

    return (
        <>
            <header className="bg-white shadow-md fixed top-0 left-0 right-0 z-50">
                <div
                    className="container mx-auto px-4 sm:px-6 md:px-10 lg:px-20 py-3 flex justify-between items-center">
                    {/* 로고 */}
                    <Link to="/" className="text-2xl font-extrabold text-indigo-600">
                        MyPetLog
                    </Link>

                    {/* PC 메뉴 */}
                    <nav className="hidden md:flex gap-6 items-center relative text-black">
                        {navItems.map((item) => (
                            <Link
                                key={item.path}
                                to={item.path}
                                className="hover:text-indigo-500 transition"
                            >
                                {item.label}
                            </Link>
                        ))}

                        {!user ? (
                            <Link to="/login">로그인</Link>
                        ) : (
                            <>
                                {/* 프로필 */}
                                <button
                                    onClick={toggleModal}
                                    className="flex flex-col items-center focus:outline-none"
                                >
                                    <div
                                        className="w-10 h-10 rounded-full overflow-hidden border-2 border-indigo-500 transition-transform duration-200 hover:scale-110 hover:shadow-lg">
                                        <img
                                            src={user.profileImageUrl}
                                            alt={user.nickname}
                                            className="w-full h-full object-cover"
                                        />
                                    </div>
                                </button>

                                {/* 모달 */}
                                {isModalOpen && (
                                    <div
                                        ref={modalRef}
                                        className="absolute top-14 right-0 bg-white border-2 border-gray-300 rounded-md shadow-lg p-4 w-60 z-50"
                                    >
                                        <Link
                                            to="/mypage"
                                            className="flex flex-col items-center mb-3"
                                        >
                                            <div
                                                className="w-12 h-12 rounded-full overflow-hidden border-2 border-indigo-500">
                                                <img
                                                    src={user.profileImageUrl}
                                                    alt={user.nickname}
                                                    className="w-full h-full object-cover"
                                                />
                                            </div>
                                            <span className="mt-1 font-medium">{user.nickname}</span>
                                        </Link>

                                        <Link to="/shop/cart" className="block py-1 hover:text-indigo-500">
                                            장바구니
                                        </Link>

                                        <Link to="/logout" className="block py-1 hover:text-indigo-500">
                                            로그아웃
                                        </Link>
                                    </div>
                                )}
                            </>
                        )}
                    </nav>

                    {/* 모바일 메뉴 버튼 */}
                    <button
                        className="md:hidden text-gray-600 focus:outline-none cursor-pointer"
                        onClick={toggleMenu}
                        aria-label={isOpen ? "메뉴 닫기" : "메뉴 열기"}
                        aria-expanded={isOpen}
                        aria-controls="mobile-navigation"
                    >
                        {isOpen ? <X size={28}/> : <Menu size={28}/>}
                    </button>
                </div>

                {/* 모바일 메뉴 드롭다운 */}
                <div
                    id="mobile-navigation"
                    hidden={!isOpen}
                    className={`md:hidden bg-white shadow-inner transition-all duration-300 overflow-hidden ${
                        isOpen ? "max-h-96 py-4" : "max-h-0"
                    }`}
                >
                    <nav className="flex flex-col gap-4 px-4 text-black">
                        {navItems.map((item) => (
                            <Link
                                key={item.path}
                                to={item.path}
                                className="hover:text-indigo-500 transition"
                                onClick={toggleMenu}
                            >
                                {item.label}
                            </Link>
                        ))}

                        {!user ? (
                            <Link to="/login" onClick={toggleMenu}>
                                로그인
                            </Link>
                        ) : (
                            <>
                                <hr className="border-gray-300 shadow-sm" />
                                <div className="flex items-center justify-between">
                                    {/* 왼쪽 : 프로필 + 닉네임 */}
                                    <div className="flex items-center gap-2">
                                        <Link to="/mypage">
                                        <div className="w-10 h-10 rounded-full overflow-hidden border-2 border-indigo-500">
                                            <img
                                                src={user.profileImageUrl}
                                                alt={user.nickname}
                                                className="w-full h-full object-cover"
                                            />
                                        </div>
                                        </Link>
                                        <span className="font-medium">{user.nickname}</span>
                                    </div>

                                    {/* 오른쪽 : 장바구니 + 로그아웃 */}
                                    <div className="flex items-center gap-3">
                                        <Link to="/shop/cart" onClick={toggleMenu}>
                                            <ShoppingCartIcon />
                                        </Link>
                                        <Link to="/logout" onClick={toggleMenu}>
                                            <LogOut size={18} />
                                        </Link>
                                    </div>
                                </div>

                            </>
                        )}
                    </nav>
                </div>
            </header>
            {/* 헤더 높이만큼 콘텐츠 패딩 */}
            <div className="h-[56px] md:h-[56px]"/>
        </>
    );
}
