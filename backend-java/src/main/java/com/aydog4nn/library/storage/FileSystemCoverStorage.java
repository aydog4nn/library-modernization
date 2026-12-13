package com.aydog4nn.library.storage;

import com.aydog4nn.library.exception.ApiException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class FileSystemCoverStorage implements CoverStorage {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 20_000_000;
    private final Path directory;
    private final ImagePurpose purpose;

    @Autowired
    public FileSystemCoverStorage(@Value("${library.upload-directory}") String directory) {
        this(directory, ImagePurpose.COVER);
    }

    FileSystemCoverStorage(String directory, ImagePurpose purpose) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.purpose = purpose;
    }

    @Override
    public ValidatedCover validate(MultipartFile file) {
        if (file == null || isUnselectedFile(file)) {
            return null;
        }
        if (file.isEmpty()) {
            throw invalid(purpose.label + " boş olamaz.");
        }
        validateSize(file.getSize());
        String extension = validateExtension(file.getOriginalFilename());
        byte[] bytes = readBytes(file);
        validateImage(bytes, extension);
        return new ValidatedCover(bytes, extension);
    }

    @Override
    public String store(ValidatedCover cover) {
        String filename = UUID.randomUUID() + "." + cover.extension;
        try {
            Files.createDirectories(directory);
            writeCover(directory.resolve(filename), cover.bytes);
            return filename;
        } catch (IOException exception) {
            throw new java.io.UncheckedIOException("Kapak dosyası kaydedilemedi.", exception);
        }
    }

    @Override
    public void delete(String filename) throws IOException {
        Path target = directory.resolve(filename).normalize();
        if (!target.getParent().equals(directory)) {
            throw new IOException("Geçersiz dosya yolu.");
        }
        Files.deleteIfExists(target);
    }

    @Override
    public StoredImage read(String filename) {
        if (filename == null || !filename.matches("(?i)[a-z0-9_-]+\\.(png|jpe?g|gif)")) {
            throw imageNotFound();
        }
        Path target = directory.resolve(filename).normalize();
        if (!target.getParent().equals(directory) || !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw imageNotFound();
        }
        // Son bileşende symlink takip edilmez; okuma boyutu da sınırlandırılır.
        try (var input = Files.newInputStream(target, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length == 0 || bytes.length > MAX_BYTES) {
                throw imageNotFound();
            }
            String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            String type = extension.equals("jpg") ? "jpeg" : extension;
            return new StoredImage(bytes, "image/" + type);
        } catch (IOException failure) {
            throw imageNotFound();
        }
    }

    private ApiException imageNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Resim bulunamadı.");
    }

    private boolean isUnselectedFile(MultipartFile file) {
        return file.isEmpty()
                && (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank());
    }

    private void validateSize(long size) {
        if (size > MAX_BYTES) {
            throw invalid(purpose.label + " en fazla 5 MiB olabilir.");
        }
    }

    private String validateExtension(String originalFilename) {
        String filename = originalFilename == null ? "" : originalFilename;
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!Set.of("jpg", "jpeg", "png", "gif").contains(extension)) {
            throw invalid("JPG, JPEG, PNG veya GIF dosyası seçin.");
        }
        return extension;
    }

    private byte[] readBytes(MultipartFile file) {
        try (var input = file.getInputStream()) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            validateSize(bytes.length);
            return bytes;
        } catch (IOException exception) {
            throw invalid(purpose.label + " okunamadı.");
        }
    }

    private void validateImage(byte[] bytes, String extension) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalid("Dosya geçerli bir resim değil.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                validateImageContent(reader, extension);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalid(purpose.label + " okunamadı.");
        }
    }

    private void validateImageContent(ImageReader reader, String extension) throws IOException {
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
    }

    private void writeCover(Path destination, byte[] bytes) throws IOException {
        try {
            Files.write(destination, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException writeFailure) {
            deletePartialCover(destination, writeFailure);
            throw writeFailure;
        }
    }

    private void deletePartialCover(Path destination, IOException originalFailure) {
        try {
            Files.deleteIfExists(destination);
        } catch (IOException cleanupFailure) {
            originalFailure.addSuppressed(cleanupFailure);
        }
    }

    private ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, purpose.summary, Map.of(purpose.field, message));
    }
}
