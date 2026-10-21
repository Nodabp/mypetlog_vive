export default function PostImages({ images }) {
    if (!images || images.length === 0) return null;

    return (
        <div className="flex-col mt-6">
            {images.map(img => (
                <img
                    key={img.id}
                    src={img.publicUrl}
                    alt={img.alt || ""}
                    className="w-full md:w-1/3 h-auto mb-4"
                />
            ))}
        </div>
    );
}
