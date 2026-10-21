package com.mypetlog.common.core.util;

import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class ThumbnailUtils {

    /*
     주어진 이미지를 썸네일 BufferedImage로 변환.
     참고: input은 호출자가 닫아야 합니다.
     */
    public static BufferedImage createThumbnail(
            InputStream input,
            int width,
            int height,
            double quality,
            boolean cropToFill,
            boolean useExifOrientation
    ) throws IOException {
        validateArgs(width, height, quality);

        Thumbnails.Builder<? extends InputStream> builder = Thumbnails.of(input)
                .useExifOrientation(useExifOrientation)
                .outputQuality(quality);

        if (cropToFill) {
            // 가운데 기준 크롭 후, 지정 크기에 맞춤
            builder.size(width, height)
                    .crop(Positions.CENTER);
        } else {
            // 비율 유지하여 긴 변 기준 맞춤
            builder.size(width, height)
                    .keepAspectRatio(true);
        }

        return builder.asBufferedImage();
    }

    public static void writeThumbnail(
            /*
     스트림으로 직접 썸네일을 기록.
     outputFormat 예: "jpg", "png", "webp" (의존 라이브러리 코덱 필요)
     참고: input/output은 호출자가 닫아야 합니다.
     */
            InputStream input,
            OutputStream output,
            int width,
            int height,
            double quality,
            boolean cropToFill,
            boolean useExifOrientation,
            String outputFormat // null이면 원본 포맷 추정에 의존
    ) throws IOException {
        validateArgs(width, height, quality);

        Thumbnails.Builder<? extends InputStream> builder = Thumbnails.of(input)
                .useExifOrientation(useExifOrientation)
                .outputQuality(quality);

        if (cropToFill) {
            builder.size(width, height)
                    .crop(Positions.CENTER);
        } else {
            builder.size(width, height)
                    .keepAspectRatio(true);
        }

        if (outputFormat != null && !outputFormat.isBlank()) {
            builder.outputFormat(outputFormat.toLowerCase());
        }
        builder.toOutputStream(output);
    }

    private static void validateArgs(int width, int height, double quality) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width/height는 1 이상이어야 합니다.");
        }
        if (quality <= 0.0 || quality > 1.0) {
            throw new IllegalArgumentException("quality는 (0.0, 1.0] 범위여야 합니다.");
        }
    }
}