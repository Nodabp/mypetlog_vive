import { FaFacebook, FaInstagram, FaTwitter } from "react-icons/fa";


export default function Footer() {
    return (
        <footer className="bg-gray-100 text-gray-600 dark:bg-gray-900 dark:text-gray-300">
            <div className="max-w-7xl mx-auto px-4 py-4 flex flex-col md:flex-row justify-between items-center border-t border-gray-300 dark:border-gray-700">
                {/* 왼쪽 */}
                <p className="text-sm text-center md:text-left">
                    &copy; 2025 MyPetLog. All rights reserved.
                </p>

                {/* 가운데: 링크 */}
                <div className="flex flex-col md:flex-row items-center gap-2 md:gap-6 mt-4 md:mt-0">
                    <a href="/terms" className="hover:text-indigo-500 dark:hover:text-white transition">
                        이용약관
                    </a>
                    <a href="/privacy" className="hover:text-indigo-500 dark:hover:text-white transition">
                        개인정보처리방침
                    </a>
                    <a href="/contact" className="hover:text-indigo-500 dark:hover:text-white transition">
                        고객센터
                    </a>
                </div>

                {/* 오른쪽: SNS 아이콘 */}
                <div className="flex gap-4 mt-4 md:mt-0">
                    <a href="https://facebook.com" target="_blank" rel="noopener noreferrer" className="hover:text-indigo-500 dark:hover:text-white transition">
                        <FaFacebook size={20} />
                    </a>
                    <a href="https://instagram.com" target="_blank" rel="noopener noreferrer" className="hover:text-indigo-500 dark:hover:text-white transition">
                        <FaInstagram size={20} />
                    </a>
                    <a href="https://twitter.com" target="_blank" rel="noopener noreferrer" className="hover:text-indigo-500 dark:hover:text-white transition">
                        <FaTwitter size={20} />
                    </a>
                </div>
            </div>
        </footer>
    );
}