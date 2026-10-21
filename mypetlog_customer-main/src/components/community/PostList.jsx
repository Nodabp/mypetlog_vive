// 게시글 리스트 전체 조회
import PostItem from "./PostItem.jsx";

export default function PostList({ posts, postImages, categoryMap }) {
    if (!posts || posts.length === 0) {
        return <div className="text-center text-gray-500 py-6">해당하는 데이터가 없습니다.</div>;
    }

    return (
        <div className="pt-4 space-y-8">
            {posts.map((post) => (
                <PostItem key={post.id} post={post} postImages={postImages} categoryMap={categoryMap} />
            ))}
        </div>
    );
}