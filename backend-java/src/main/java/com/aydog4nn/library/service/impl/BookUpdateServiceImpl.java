package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.dto.book.BookListResponse;
import com.aydog4nn.library.dto.book.BookUpdateRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.mapper.BookMapper;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.BookUpdateService;
import com.aydog4nn.library.storage.CoverStorage;
import com.aydog4nn.library.storage.ValidatedCover;
import com.aydog4nn.library.validation.BookUpdateValidator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class BookUpdateServiceImpl implements BookUpdateService {
    private static final Logger log = LoggerFactory.getLogger(BookUpdateServiceImpl.class);
    private final BookUpdateValidator validator;
    private final BookRepository books;
    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final CoverStorage covers;
    private final TransactionTemplate transaction;

    public BookUpdateServiceImpl(BookUpdateValidator validator, BookRepository books,
                                 AuthorRepository authors, CategoryRepository categories,
                                 CoverStorage covers, PlatformTransactionManager transactionManager) {
        this.validator = validator;
        this.books = books;
        this.authors = authors;
        this.categories = categories;
        this.covers = covers;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
    }

    @Override
    public BookListResponse update(Integer id, BookUpdateRequest request) {
        return update(id, request, null);
    }

    @Override
    public BookListResponse update(Integer id, BookUpdateRequest request, MultipartFile coverFile) {
        validator.validate(request);
        ValidatedCover cover = covers.validate(coverFile);
        // Ön kontrol gereksiz dosya yazımını azaltır; transaction içinde kurallar tekrar doğrulanır.
        validateReferencesAndTitle(id, request);
        String storedCover = null;
        UpdateResult result;
        try {
            // Disk I/O kendi DB transaction'ımız başlamadan tamamlanır.
            storedCover = cover == null ? null : covers.store(cover);
            String preparedCover = storedCover;
            result = Objects.requireNonNull(transaction.execute(status ->
                    updateInTransaction(id, request, preparedCover)));
        } catch (RuntimeException failure) {
            deleteNewCoverAfterFailure(storedCover, failure);
            throw translateUpdateFailure(failure);
        }
        // Eski kapak yalnızca veritabanı commit'i başarıyla tamamlandıktan sonra temizlenir.
        deletePreviousCover(result.previousCover());
        return result.book();
    }

    private void validateReferencesAndTitle(Integer id, BookUpdateRequest request) {
        findEditableBook(id);
        rejectDuplicateTitle(request.title().strip(), id);
        findSelectedAuthor(request.authorId());
        findSelectedCategory(request.categoryId());
    }

    private UpdateResult updateInTransaction(Integer id, BookUpdateRequest request, String preparedCover) {
        Book book = findEditableBook(id);
        String title = request.title().strip();
        rejectDuplicateTitle(title, id);
        Author author = findSelectedAuthor(request.authorId());
        Category category = findSelectedCategory(request.categoryId());
        applyChanges(book, request, title, author, category);
        String previousCover = replaceCover(book, preparedCover);
        return new UpdateResult(BookMapper.toListResponse(book), previousCover);
    }

    private String replaceCover(Book book, String preparedCover) {
        if (preparedCover == null) {
            return null;
        }
        String previousCover = book.getCoverImagePath();
        book.setCoverImagePath(preparedCover);
        return previousCover;
    }

    private void deleteNewCoverAfterFailure(String filename, RuntimeException originalFailure) {
        if (filename == null) {
            return;
        }
        try {
            covers.delete(filename);
        } catch (IOException | RuntimeException cleanupFailure) {
            originalFailure.addSuppressed(cleanupFailure);
            log.error("Geri alınan güncellemenin yeni kapağı temizlenemedi: {}", filename, cleanupFailure);
        }
    }

    private void deletePreviousCover(String filename) {
        if (filename == null) {
            return;
        }
        try {
            covers.delete(filename);
        } catch (IOException | RuntimeException cleanupFailure) {
            log.error("Kitap güncellendi fakat eski kapak temizlenemedi: {}", filename, cleanupFailure);
        }
    }

    private RuntimeException translateUpdateFailure(RuntimeException failure) {
        if (failure instanceof UncheckedIOException) {
            log.error("Yeni kapak kaydedilemedi; kitap güncellemesi geri alındı", failure);
            return new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Kapak kaydedilemedi. Güncelleme geri alındı.");
        }
        return failure;
    }

    private record UpdateResult(BookListResponse book, String previousCover) { }

    private Book findEditableBook(Integer id) {
        if (id == null || id < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kitap kimliği pozitif olmalı.");
        }
        return books.findByIdAndActiveTrueAndDeletedFalse(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Kitap bulunamadı."));
    }

    private void rejectDuplicateTitle(String title, Integer id) {
        if (books.existsByTitleIgnoreCaseAndDeletedFalseAndIdNot(title, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Bu başlıkta başka bir kitap zaten var.");
        }
    }

    private Author findSelectedAuthor(Integer id) {
        return authors.findById(id)
                .filter(author -> author.isActive() && !author.isDeleted())
                .orElseThrow(() -> invalidReference("authorId", "Seçilen yazar bulunamadı veya aktif değil."));
    }

    private Category findSelectedCategory(Integer id) {
        return categories.findById(id)
                .filter(category -> category.isActive() && !category.isDeleted())
                .orElseThrow(() -> invalidReference("categoryId", "Seçilen kategori bulunamadı veya aktif değil."));
    }

    private void applyChanges(Book book, BookUpdateRequest request, String title,
                              Author author, Category category) {
        book.setTitle(title);
        book.setPublishYear(request.publishYear());
        book.setDescription(request.description());
        book.setAuthor(author);
        book.setCategory(category);
    }

    private ApiException invalidReference(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Formdaki alanları kontrol edin.", Map.of(field, message));
    }
}
