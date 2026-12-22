package ba.unze.battlecards.service;

import ba.unze.battlecards.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Service
public class ProfileAvatarService {
    public static final int MAX_UPLOAD_BYTES = 5 * 1024 * 1024;
    private static final int AVATAR_SIZE = 192;
    private static final int MAX_IMAGE_PIXELS = 25_000_000;

    private final UserAccountRepository accounts;

    public ProfileAvatarService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional
    public void save(String username, byte[] encoded) {
        byte[] avatar = normalize(encoded);
        accounts.findForUpdate(username).orElseThrow().setAvatar(avatar);
    }

    @Transactional
    public void remove(String username) {
        accounts.findForUpdate(username).orElseThrow().setAvatar(null);
    }

    private static byte[] normalize(byte[] encoded) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(encoded))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("Choose a valid JPG or PNG image.");

            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) {
                    throw new IllegalArgumentException("Choose a JPG or PNG image.");
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (Math.max(width, height) > 8192 || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new IllegalArgumentException("Choose an image under 25 megapixels and 8192 pixels per side.");
                }

                int side = Math.min(width, height);
                var options = reader.getDefaultReadParam();
                options.setSourceRegion(new Rectangle((width - side) / 2, (height - side) / 2, side, side));
                int sample = Math.max(1, side / (AVATAR_SIZE * 2));
                options.setSourceSubsampling(sample, sample, 0, 0);
                return resize(reader.read(0, options));
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("This image could not be read. Choose another JPG or PNG.", e);
        }
    }

    private static byte[] resize(BufferedImage source) throws IOException {
        var square = new BufferedImage(AVATAR_SIZE, AVATAR_SIZE, BufferedImage.TYPE_INT_RGB);
        var graphics = square.createGraphics();
        try {
            graphics.setColor(new Color(35, 28, 44));
            graphics.fillRect(0, 0, AVATAR_SIZE, AVATAR_SIZE);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, 0, 0, AVATAR_SIZE, AVATAR_SIZE, null);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(square, "JPEG", output);
        return output.toByteArray();
    }
}
