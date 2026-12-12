package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.service.MediaQueryService;
import com.aydog4nn.library.storage.AuthorPhotoStorage;
import com.aydog4nn.library.storage.CoverStorage;
import com.aydog4nn.library.storage.StoredImage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MediaQueryServiceImpl implements MediaQueryService {
    private final BookRepository books;
    private final AuthorRepository authors;
    private final CoverStorage covers;
    private final AuthorPhotoStorage photos;

    public MediaQueryServiceImpl(BookRepository books, AuthorRepository authors,
                                 CoverStorage covers, AuthorPhotoStorage photos) {
        this.books = books;
        this.authors = authors;
        this.covers = covers;
        this.photos = photos;
    }

    @Override
    public StoredImage bookCover(Integer id) {
        validateId(id);
        String filename = books.findVisibleCoverPathById(id).orElseThrow(this::notFound);
        return covers.read(filename);
    }

    @Override
    public StoredImage authorPhoto(Integer id) {
        validateId(id);
        String filename = authors.findVisiblePhotoPathById(id).orElseThrow(this::notFound);
        return photos.read(filename);
    }

    private void validateId(Integer id) {
        if (id == null || id < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kimlik pozitif olmalı.");
        }
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Resim bulunamadı.");
    }
}
