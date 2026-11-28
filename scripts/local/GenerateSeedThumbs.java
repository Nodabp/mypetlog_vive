import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;

/**
 * Generates a 300x300 center-cropped JPEG thumbnail (quality 0.85) matching ThumbnailConfig defaults.
 * Usage: java GenerateSeedThumbs.java <srcImage> <destThumbJpg> [width] [height]
 */
public class GenerateSeedThumbs {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: GenerateSeedThumbs <src> <dest> [w] [h]");
        }
        Path srcPath = Path.of(args[0]);
        Path destPath = Path.of(args[1]);
        int targetW = args.length >= 3 ? Integer.parseInt(args[2]) : 300;
        int targetH = args.length >= 4 ? Integer.parseInt(args[3]) : 300;

        BufferedImage src = ImageIO.read(srcPath.toFile());
        if (src == null) {
            throw new IOException("Unsupported or unreadable image: " + srcPath);
        }

        int sw = src.getWidth();
        int sh = src.getHeight();
        double targetRatio = (double) targetW / targetH;
        double srcRatio = (double) sw / sh;

        int cropW = sw;
        int cropH = sh;
        int cropX = 0;
        int cropY = 0;
        if (srcRatio > targetRatio) {
            cropW = Math.max(1, (int) Math.round(sh * targetRatio));
            cropX = (sw - cropW) / 2;
        } else if (srcRatio < targetRatio) {
            cropH = Math.max(1, (int) Math.round(sw / targetRatio));
            cropY = (sh - cropH) / 2;
        }

        BufferedImage thumb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = thumb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, targetW, targetH);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(src, 0, 0, targetW, targetH, cropX, cropY, cropX + cropW, cropY + cropH, null);
        } finally {
            g.dispose();
        }

        if (destPath.getParent() != null) {
            Files.createDirectories(destPath.getParent());
        }
        writeJpeg(thumb, destPath.toFile(), 0.85f);
    }

    private static void writeJpeg(BufferedImage img, File out, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            throw new IOException("No JPEG ImageWriter available");
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(quality);
            }
            writer.write(null, new IIOImage(img, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
