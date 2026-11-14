export const PHOTO_ACCEPT = '.jpg,.jpeg,.png,.gif';
export const PHOTO_HINT = '사진만 첨부할 수 있습니다. JPG · PNG · GIF, 장당 최대 10MB';

export function photoSelectionError(files, maxCount = 5) {
    if (files.length > maxCount) return `사진은 한 번에 ${maxCount}개까지 선택해 주세요.`;
    for (const file of files) {
        if (!/\.(jpe?g|png|gif)$/i.test(file.name) ||
            (file.type && !/^image\/(jpeg|png|gif)$/i.test(file.type))) {
            return '사진 파일만 선택해 주세요. 문서·동영상·SVG는 첨부할 수 없습니다.';
        }
        if (!file.size) return '빈 사진 파일은 첨부할 수 없습니다.';
        if (file.size > 10 * 1024 * 1024) return '사진은 장당 10MB 이하로 선택해 주세요.';
    }
    return '';
}
