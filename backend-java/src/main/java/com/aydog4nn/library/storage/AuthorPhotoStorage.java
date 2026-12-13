package com.aydog4nn.library.storage;

import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class AuthorPhotoStorage {
    private final FileSystemCoverStorage files;

    public AuthorPhotoStorage(@Value("${library.author-photo-directory}") String directory) {
        this.files = new FileSystemCoverStorage(directory, ImagePurpose.AUTHOR_PHOTO);
    }

    public ValidatedCover validate(MultipartFile photo) {
        return files.validate(photo);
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
