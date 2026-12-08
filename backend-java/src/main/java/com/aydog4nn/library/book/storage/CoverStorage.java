package com.aydog4nn.library.book.storage;

import com.aydog4nn.library.common.ApiException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class CoverStorage {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 20_000_000;
    private final Path directory;

    public CoverStorage(@Value("${library.upload-directory}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public ValidatedCover validate(MultipartFile file) {
        if (file == null) {
            return null;
        }
        if (file.isEmpty()) {
            if (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
                return null; // An unselected browser file input.
            }
            throw invalid("Kapak dosyası boş olamaz.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw invalid("Kapak dosyası en fazla 5 MiB olabilir.");
        }
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!Set.of("jpg", "jpeg", "png", "gif").contains(extension)) {
            throw invalid("JPG, JPEG, PNG veya GIF dosyası seçin.");
        }
        try (var input = file.getInputStream()) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) {
                throw invalid("Kapak dosyası en fazla 5 MiB olabilir.");
            }
            try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(imageInput);
                if (!readers.hasNext()) {
                    throw invalid("Dosya geçerli bir resim değil.");
                }
                ImageReader reader = readers.next();
                try {
                    reader.setInput(imageInput);
                    String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                    String expected = extension.equals("jpg") ? "jpeg" : extension;
                    if (!format.equals(expected)) {
                        throw invalid("Dosyanın içeriği uzantısıyla eşleşmiyor.");
                    }
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                        throw invalid("Resim en fazla 20 megapiksel olabilir.");
                    }
                    BufferedImage decoded = reader.read(0);
                    if (decoded == null) {
                        throw invalid("Resim okunamadı.");
                    }
                } finally {
                    reader.dispose();
                }
            }
            return new ValidatedCover(bytes, extension);
        } catch (IOException exception) {
            throw invalid("Kapak dosyası okunamadı.");
        }
    }

    public String store(ValidatedCover cover) {
        String filename = UUID.randomUUID() + "." + cover.extension;
        Path destination = directory.resolve(filename);
        try {
            Files.createDirectories(directory);
            try {
                Files.write(destination, cover.bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (IOException writeFailure) {
                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupFailure) {
                    writeFailure.addSuppressed(cleanupFailure);
                }
                throw writeFailure;
            }
            return filename;
        } catch (IOException exception) {
            throw new java.io.UncheckedIOException("Kapak dosyası kaydedilemedi.", exception);
        }
    }

    public void delete(String filename) throws IOException {
        Path target = directory.resolve(filename).normalize();
        if (!target.getParent().equals(directory)) {
            throw new IOException("Geçersiz dosya yolu.");
        }
        Files.deleteIfExists(target);
    }

    private ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Kapak dosyasını kontrol edin.", Map.of("cover", message));
    }
}
