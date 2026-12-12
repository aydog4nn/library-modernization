package com.aydog4nn.library.storage;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

public interface CoverStorage {
    ValidatedCover validate(MultipartFile file);
    String store(ValidatedCover cover);
    void delete(String filename) throws IOException;
    StoredImage read(String filename);
}
