package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.dto.author.AuthorCreateResult;
import com.aydog4nn.library.dto.author.AuthorDetailResponse;
import com.aydog4nn.library.dto.author.AuthorResponse;
import com.aydog4nn.library.dto.author.AuthorWriteRequest;
import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.service.AuthorService;
import com.aydog4nn.library.service.BookQueryService;
import com.aydog4nn.library.storage.AuthorPhotoStorage;
import com.aydog4nn.library.storage.ValidatedCover;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AuthorServiceImpl implements AuthorService {
    private static final Logger log = LoggerFactory.getLogger(AuthorServiceImpl.class);
    private final AuthorRepository authors;
    private final BookRepository books;
    private final BookQueryService bookQueries;
    private final Validator validator;
    private final AuthorPhotoStorage photos;
    private final TransactionTemplate transaction;

    public AuthorServiceImpl(AuthorRepository authors, BookRepository books,
                             BookQueryService bookQueries, Validator validator,
                             AuthorPhotoStorage photos, PlatformTransactionManager transactionManager) {
        this.authors = authors;
        this.books = books;
        this.bookQueries = bookQueries;
        this.validator = validator;
        this.photos = photos;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
    }

    @Override
    public AuthorCreateResult create(AuthorWriteRequest request) {
        return create(request, null);
    }

    @Override
    public AuthorCreateResult create(AuthorWriteRequest request, MultipartFile photoFile) {
        AuthorWriteRequest normalized = validate(request);
        ValidatedCover photo = photos.validate(photoFile);
        var existing = authors.findFirstVisibleByName(normalized.firstName(), normalized.lastName());
        if (existing.isPresent()) {
            return new AuthorCreateResult(toResponse(existing.get()), false);
        }
        return commitPhotoChange(photo, preparedPhoto -> createAuthor(normalized, preparedPhoto));
    }

    private PhotoChange<AuthorCreateResult> createAuthor(AuthorWriteRequest normalized, String preparedPhoto) {
        var existing = authors.findFirstVisibleByName(normalized.firstName(), normalized.lastName());
        if (existing.isPresent()) {
            return new PhotoChange<>(new AuthorCreateResult(toResponse(existing.get()), false), null, false);
        }
        Author author = new Author();
        applyChanges(author, normalized);
        replacePhoto(author, preparedPhoto);
        Author saved = authors.saveAndFlush(author);
        return new PhotoChange<>(new AuthorCreateResult(toResponse(saved), true), null, preparedPhoto != null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuthorResponse> list() {
        return authors.findVisibleSummaries();
    }

    @Override
    @Transactional(readOnly = true)
    public AuthorDetailResponse getById(Integer id, Integer page, Integer pageSize) {
        Author author = findVisibleAuthor(id);
        var bookPage = bookQueries.search(new BookSearchRequest(null, null, id, null, page, pageSize));
        return new AuthorDetailResponse(author.getId(), author.getFirstName(), author.getLastName(),
                author.getBiography(), author.getPhotoPath(), author.getCreateDate(), bookPage);
    }

    @Override
    public AuthorResponse update(Integer id, AuthorWriteRequest request) {
        return update(id, request, null);
    }

    @Override
    public AuthorResponse update(Integer id, AuthorWriteRequest request, MultipartFile photoFile) {
        AuthorWriteRequest normalized = validate(request);
        ValidatedCover photo = photos.validate(photoFile);
        findVisibleAuthor(id);
        return commitPhotoChange(photo, preparedPhoto -> updateAuthor(id, normalized, preparedPhoto));
    }

    private PhotoChange<AuthorResponse> updateAuthor(Integer id, AuthorWriteRequest normalized, String preparedPhoto) {
        Author author = findVisibleAuthor(id);
        // Kaynak uygulama güncellemede aynı ad-soyadı engellemez; kişi adı benzersiz kimlik değildir.
        applyChanges(author, normalized);
        String previousPhoto = replacePhoto(author, preparedPhoto);
        return new PhotoChange<>(toResponse(author), previousPhoto, preparedPhoto != null);
    }

    private String replacePhoto(Author author, String preparedPhoto) {
        if (preparedPhoto == null) {
            return null;
        }
        String previousPhoto = author.getPhotoPath();
        author.setPhotoPath(preparedPhoto);
        return previousPhoto;
    }

    private <T> T commitPhotoChange(ValidatedCover photo, Function<String, PhotoChange<T>> action) {
        String storedPhoto = null;
        PhotoChange<T> result;
        try {
            // Dosya yazımı DB transaction'ını ve bağlantısını meşgul etmez.
            storedPhoto = photo == null ? null : photos.store(photo);
            String preparedPhoto = storedPhoto;
            result = Objects.requireNonNull(transaction.execute(status -> action.apply(preparedPhoto)));
        } catch (RuntimeException failure) {
            cleanPhoto(storedPhoto, failure);
            if (failure instanceof UncheckedIOException) {
                log.error("Yazar fotoğrafı kaydedilemedi; işlem geri alındı", failure);
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Fotoğraf kaydedilemedi. İşlem geri alındı.");
            }
            throw failure;
        }
        // Ön kontrolden sonra başka bir istek aynı yazarı oluşturmuşsa hazırlanan dosya kullanılmaz.
        if (!result.photoUsed()) cleanPhoto(storedPhoto, null);
        cleanPhoto(result.previousPhoto(), null);
        return result.response();
    }

    private void cleanPhoto(String filename, RuntimeException originalFailure) {
        if (filename == null) {
            return;
        }
        try {
            photos.delete(filename);
        } catch (IOException | RuntimeException cleanupFailure) {
            if (originalFailure != null) {
                originalFailure.addSuppressed(cleanupFailure);
            }
            log.error("Yazar fotoğrafı temizlenemedi: {}", filename, cleanupFailure);
        }
    }

    private record PhotoChange<T>(T response, String previousPhoto, boolean photoUsed) { }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void delete(Integer id) {
        Author author = findVisibleAuthor(id);
        if (books.existsByAuthorIdAndActiveTrueAndDeletedFalse(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Aktif kitabı bulunan yazar silinemez.");
        }
        author.setDeleted(true);
        author.setActive(false);
    }

    private Author findVisibleAuthor(Integer id) {
        if (id == null || id < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Yazar kimliği pozitif olmalı.");
        }
        return authors.findByIdAndActiveTrueAndDeletedFalse(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Yazar bulunamadı."));
    }

    private AuthorWriteRequest validate(AuthorWriteRequest request) {
        var normalized = new AuthorWriteRequest(strip(request.firstName()), strip(request.lastName()),
                request.biography());
        var errors = new LinkedHashMap<String, String>();
        validator.validate(normalized).forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage()));
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Yazar bilgilerini kontrol edin.", errors);
        }
        return normalized;
    }

    private String strip(String value) {
        return value == null ? null : value.strip();
    }

    private void applyChanges(Author author, AuthorWriteRequest request) {
        author.setFirstName(request.firstName());
        author.setLastName(request.lastName());
        author.setBiography(request.biography());
    }

    private AuthorResponse toResponse(Author author) {
        return new AuthorResponse(author.getId(), author.getFirstName(), author.getLastName(),
                author.getBiography(), author.getPhotoPath(), author.getCreateDate(),
                books.countByAuthorIdAndActiveTrueAndDeletedFalse(author.getId()));
    }
}
