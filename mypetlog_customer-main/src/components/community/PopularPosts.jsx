import { Link } from "react-router-dom";
import { ImFire } from "react-icons/im";
import { FaCircleUser, FaCommentDots } from "react-icons/fa6";
import { IoHeart } from "react-icons/io5";

export default function PopularPosts({ popularPosts, categoryMap, loading = false, error = false }) {
    if (loading) {
        return <div role="status" className="text-center text-gray-500 py-6">인기글 데이터를 불러오는 중입니다...</div>;
    }
    if (error) {
        return <div role="alert" className="text-center text-gray-500 py-6">인기글을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.</div>;
    }
    if (!popularPosts || popularPosts.length === 0) {
        return <div className="text-center text-gray-500 py-6">아직 인기글이 없습니다.</div>;
    }

    return (
        <>
            {/* 데스크탑 */}
            <div className="hidden sm:block border border-gray-300 rounded-lg p-4 shadow-sm">
                <h1 className="font-extrabold text-xl flex items-center gap-2">
                    <ImFire className="text-red-400" /> 인기글
                </h1>
                <table className="w-full mt-4 border-collapse">
                    <tbody>
                    {popularPosts.map((post, index) => (
                        <tr key={post.id} className="border-b border-gray-200">
                            <td className="py-2 pr-4 text-center w-10">
                                <span className="inline-block px-2 py-1 bg-gray-600 text-white rounded-md text-xs font-medium">{index + 1}</span>
                            </td>
                            <td className="py-2 max-w-[250px] truncate" style={{ fontSize: 'clamp(12px, 2vw, 16px)' }} title={post.title}>
                                <Link to={`/community/board/${post.id}`} className="hover:text-indigo-400">{post.title}</Link>
                            </td>
                            <td className="py-2 text-center">
                                <span className="px-2 py-1 bg-indigo-500 text-gray-200 rounded text-xs">{categoryMap[post.petTypesId]}</span>
                            </td>
                            <td className="py-2 text-center">
                                <div className="flex items-center justify-center gap-1">
                                    <FaCircleUser className="text-gray-400 text-xl" />
                                    <span className="text-gray-500">{post.authorNickname}</span>
                                </div>
                            </td>
                            <td className="py-2 flex items-center">
                                <IoHeart className="text-red-400 text-xl mr-1" /> {post.likeCount}
                            </td>
                            <td className="py-2 text-right">
                                    <span className="flex items-center">
                                        <FaCommentDots className="mr-1" /> {post.commentCount}
                                    </span>
                            </td>
                        </tr>
                    ))}
                    </tbody>
                </table>
            </div>

            {/* 모바일 */}
            <div className="sm:hidden mt-4">
                <h1 className="font-extrabold text-xl flex items-center gap-2 mb-2">
                    <ImFire className="text-red-400" /> 인기글
                </h1>
                <div className="grid grid-cols-1 gap-4">
                    {popularPosts.map((post, index) => (
                        <div key={post.id} className="bg-gradient-to-br from-indigo-50 to-white rounded-2xl shadow-md p-4 hover:shadow-xl transition cursor-pointer">
                            <div className="flex justify-between items-center">
                                <span className="px-2 py-1 bg-gray-700 text-white rounded text-xs font-medium">{index + 1}</span>
                                <span className="px-2 py-1 bg-indigo-500 text-white rounded text-xs">{categoryMap[post.petTypesId]}</span>
                            </div>
                            <p className="mt-2 font-semibold text-gray-800 truncate" style={{ fontSize: "clamp(14px, 2.5vw, 18px)" }} title={post.title}>
                                <Link to={`/community/board/${post.id}`} className="hover:text-indigo-400">{post.title}</Link>
                            </p>
                            <div className="flex justify-start items-center gap-4 mt-3 text-gray-600 text-sm">
                                <span className="flex items-center gap-1">
                                    <FaCircleUser className="text-gray-400" /> {post.authorNickname}
                                </span>
                                <span className="flex items-center gap-1">
                                    <IoHeart className="text-red-400" /> {post.likeCount}
                                </span>
                                <span className="flex items-center gap-1">
                                    <FaCommentDots /> {post.commentCount}
                                </span>
                            </div>
                        </div>
                    ))}
                </div>
            </div>
        </>
    );
}
