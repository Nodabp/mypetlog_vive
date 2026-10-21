export const toThumbnailUrl = (originalUrl) => {
    try {
        const parts = originalUrl.split('/');
        let fileName = parts.pop(); // 마지막 파일명
        fileName = fileName.replace(/\.[^/.]+$/, '.jpg'); // 확장자를 .jpg로 변경
        parts.push('thumbs', fileName);
        return parts.join('/');
    } catch (error) {
        console.error('썸네일 URL 변환 실패', error);
        return originalUrl;
    }
};