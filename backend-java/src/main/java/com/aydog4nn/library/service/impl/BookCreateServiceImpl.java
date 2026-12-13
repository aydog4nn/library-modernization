package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.service.BookCreateService;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.dto.book.BookListResponse;
import com.aydog4nn.library.mapper.BookMapper;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.storage.CoverStorage;
import com.aydog4nn.library.storage.ValidatedCover;
import com.aydog4nn.library.validation.BookCreateValidator;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class BookCreateServiceImpl implements BookCreateService {
    private static final Logger log = LoggerFactory.getLogger(BookCreateServiceImpl.class);
    private final BookCreateValidator validator;
    private final BookRepository books;
    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final CoverStorage covers;
    private final TransactionTemplate transaction;

    public BookCreateServiceImpl(BookCreateValidator validator, BookRepository books, AuthorRepository authors,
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
        // PostgreSQL may abort a conflicting transaction; callers must handle the failure.
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
    }

    @Override
    public BookListResponse create(BookCreateRequest request, MultipartFile coverFile) {
        validator.validate(request);
        ValidatedCover cover = covers.validate(coverFile);
        return createInTransaction(request, cover);
    }

    private BookListResponse createInTransaction(BookCreateRequest request, ValidatedCover cover) {
        // Ön kontrol dosya yazmadan geçersiz istekleri eler. Yarışlara karşı DB içinde tekrar kontrol edilir.
        rejectDuplicateTitle(request.title().strip());
        findSelectedAuthor(request.authorId());
        findSelectedCategory(request.categoryId());
        String storedCover = null;
        try {
            storedCover = cover == null ? null : covers.store(cover);
            String preparedCover = storedCover;
            return transaction.execute(status -> saveBook(request, preparedCover));
        } catch (RuntimeException exception) {
            deleteCoverAfterFailure(storedCover, exception);
            throw translateCreationFailure(exception);
        }
    }

    private BookListResponse saveBook(BookCreateRequest request, String preparedCover) {
        String title = request.title().strip();
        rejectDuplicateTitle(title);

        // Check both references before resolving either new relation.
        Author selectedAuthor = findSelectedAuthor(request.authorId());
        Category selectedCategory = findSelectedCategory(request.categoryId());
        Author author = resolveAuthor(request, selectedAuthor);
        Category category = resolveCategory(request, selectedCategory);

        Book book = buildBook(request, title, author, category, preparedCover);
        return BookMapper.toListResponse(books.saveAndFlush(book));
    }

    private void rejectDuplicateTitle(String title) {
        if (books.existsByTitleIgnoreCaseAndDeletedFalse(title)) {
            throw new ApiException(HttpStatus.CONFLICT, "Bu başlıkta bir kitap zaten var.");
        }
    }

    private Author findSelectedAuthor(Integer authorId) {
        if (authorId == null) {
            return null;
        }
        return authors.findById(authorId)
                .filter(author -> author.isActive() && !author.isDeleted())
                .orElseThrow(() -> invalidReference("authorId", "Seçilen yazar bulunamadı veya aktif değil."));
    }

    private Category findSelectedCategory(Integer categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categories.findById(categoryId)
                .filter(category -> category.isActive() && !category.isDeleted())
                .orElseThrow(() -> invalidReference("categoryId", "Seçilen kategori bulunamadı veya aktif değil."));
    }

    private Author resolveAuthor(BookCreateRequest request, Author selectedAuthor) {
        if (selectedAuthor != null) {
            return selectedAuthor;
        }
        String firstName = request.newAuthorFirstName().strip();
        String lastName = request.newAuthorLastName().strip();
        return authors.findFirstVisibleByName(
                firstName, lastName).orElseGet(() -> createAuthor(firstName, lastName));
    }

    private Author createAuthor(String firstName, String lastName) {
        Author author = new Author();
        author.setFirstName(firstName);
        author.setLastName(lastName);
        return authors.save(author);
    }

    private Category resolveCategory(BookCreateRequest request, Category selectedCategory) {
        if (selectedCategory != null) {
            return selectedCategory;
        }
        String name = request.newCategoryName().strip();
        return categories.findFirstVisibleByName(name)
                .orElseGet(() -> createCategory(name));
    }

    private Category createCategory(String name) {
        Category category = new Category();
        category.setName(name);
        return categories.save(category);
    }

    private Book buildBook(BookCreateRequest request, String title, Author author,
                           Category category, String coverPath) {
        Book book = new Book();
        book.setTitle(title);
        book.setPublishYear(request.publishYear());
        book.setDescription(request.description());
        book.setAuthor(author);
        book.setCategory(category);
        book.setCoverImagePath(coverPath);
        return book;
    }

    private void deleteCoverAfterFailure(String filename, RuntimeException originalFailure) {
        if (filename == null) {
            return;
        }
        try {
            covers.delete(filename);
        } catch (IOException | RuntimeException cleanupFailure) {
            originalFailure.addSuppressed(cleanupFailure);
            log.error("Geri alınan kitap işleminin kapağı temizlenemedi: {}", filename, cleanupFailure);
        }
    }

    private RuntimeException translateCreationFailure(RuntimeException exception) {
        if (exception instanceof UncheckedIOException) {
            log.error("Kapak kaydedilemedi; kitap işlemi geri alındı", exception);
            return new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Kapak kaydedilemedi. İşlem geri alındı.");
        }
        return exception;
    }

    private ApiException invalidReference(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Formdaki alanları kontrol edin.", Map.of(field, message));
    }
}
