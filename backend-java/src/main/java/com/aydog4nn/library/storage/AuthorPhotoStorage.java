package com.aydog4nn.library.storage;

import com.aydog4nn.library.exception.ApiException;
import java.io.IOException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class AuthorPhotoStorage {
    private final FileSystemCoverStorage files;

    public AuthorPhotoStorage(@Value("${library.author-photo-directory}") String directory) {
        this.files = new FileSystemCoverStorage(directory);
    }

    public ValidatedCover validate(MultipartFile photo) {
        try {
            return files.validate(photo);
        } catch (ApiException failure) {
            String detail = failure.getErrors().getOrDefault("cover", failure.getMessage())
                    .replace("Kapak dosyası", "Fotoğraf dosyası");
            throw new ApiException(failure.getStatus(), "Yazar fotoğrafını kontrol edin.", Map.of("photo", detail));
        }
    }

    public String store(ValidatedCover photo) {
        return files.store(photo);
    }

    public void delete(String filename) throws IOException {
        files.delete(filename);
    }

    public StoredImage read(String filename) {
        return files.read(filename);
    }
}
