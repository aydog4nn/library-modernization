package com.aydog4nn.library.book.service;

import com.aydog4nn.library.book.dto.BookCreateRequest;
import com.aydog4nn.library.book.dto.BookListResponse;
import com.aydog4nn.library.book.mapper.BookMapper;
import com.aydog4nn.library.book.repository.AuthorRepository;
import com.aydog4nn.library.book.repository.BookRepository;
import com.aydog4nn.library.book.repository.CategoryRepository;
import com.aydog4nn.library.book.storage.CoverStorage;
import com.aydog4nn.library.book.storage.ValidatedCover;
import com.aydog4nn.library.book.validation.BookCreateValidator;
import com.aydog4nn.library.common.ApiException;
import com.aydog4nn.library.domain.model.Author;
import com.aydog4nn.library.domain.model.Book;
import com.aydog4nn.library.domain.model.Category;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class BookCreateService {
    private static final Logger log = LoggerFactory.getLogger(BookCreateService.class);
    private final BookCreateValidator validator;
    private final BookRepository books;
    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final CoverStorage covers;
    private final TransactionTemplate transaction;

    public BookCreateService(BookCreateValidator validator, BookRepository books, AuthorRepository authors,
                             CategoryRepository categories, CoverStorage covers,
                             PlatformTransactionManager transactionManager) {
        this.validator = validator;
        this.books = books;
        this.authors = authors;
        this.categories = categories;
        this.covers = covers;
        this.transaction = new TransactionTemplate(transactionManager);
        // Own the commit boundary so file cleanup also sees commit-time failures.
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // Protect the check-then-insert rules from concurrent transactions.
        // SQL Server can abort a deadlock victim; callers receive a retryable failure.
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
    }

    public BookListResponse create(BookCreateRequest request, MultipartFile coverFile) {
        validator.validate(request);
        ValidatedCover cover = covers.validate(coverFile);
        AtomicReference<String> storedCover = new AtomicReference<>();
        try {
            return transaction.execute(status -> {
                String title = request.title().strip();
                if (books.existsByTitleIgnoreCaseAndDeletedFalse(title)) {
                    throw new ApiException(HttpStatus.CONFLICT, "Bu başlıkta bir kitap zaten var.");
                }
                // Check both existing references before creating any new records.
                Author author = request.authorId() == null ? null : authors.findById(request.authorId())
                        .filter(a -> a.isActive() && !a.isDeleted())
                        .orElseThrow(() -> invalidReference("authorId", "Seçilen yazar bulunamadı veya aktif değil."));
                Category category = request.categoryId() == null ? null : categories.findById(request.categoryId())
                        .filter(c -> c.isActive() && !c.isDeleted())
                        .orElseThrow(() -> invalidReference("categoryId", "Seçilen kategori bulunamadı veya aktif değil."));

                if (author == null) {
                    String firstName = request.newAuthorFirstName().strip();
                    String lastName = request.newAuthorLastName().strip();
                    author = authors.findFirstByFirstNameIgnoreCaseAndLastNameIgnoreCaseAndActiveTrueAndDeletedFalse(
                            firstName, lastName).orElseGet(() -> {
                        Author created = new Author();
                        created.setFirstName(firstName);
                        created.setLastName(lastName);
                        return authors.save(created);
                    });
                }
                if (category == null) {
                    String name = request.newCategoryName().strip();
                    category = categories.findFirstByNameIgnoreCaseAndActiveTrueAndDeletedFalse(name)
                            .orElseGet(() -> {
                                Category created = new Category();
                                created.setName(name);
                                return categories.save(created);
                            });
                }
                if (cover != null) {
                    storedCover.set(covers.store(cover));
                }
                Book book = new Book();
                book.setTitle(title);
                book.setPublishYear(request.publishYear());
                book.setDescription(request.description());
                book.setAuthor(author);
                book.setCategory(category);
                book.setCoverImagePath(storedCover.get());
                return BookMapper.toListResponse(books.saveAndFlush(book));
            });
        } catch (RuntimeException exception) {
            if (storedCover.get() != null) {
                try {
                    covers.delete(storedCover.get());
                } catch (IOException cleanupFailure) {
                    exception.addSuppressed(cleanupFailure);
                    log.error("Geri alınan kitap işleminin kapağı temizlenemedi: {}", storedCover.get(), cleanupFailure);
                }
            }
            if (exception instanceof UncheckedIOException) {
                log.error("Kapak kaydedilemedi; kitap işlemi geri alındı", exception);
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Kapak kaydedilemedi. İşlem geri alındı.");
            }
            throw exception;
        }
    }

    private ApiException invalidReference(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Formdaki alanları kontrol edin.", Map.of(field, message));
    }
}
