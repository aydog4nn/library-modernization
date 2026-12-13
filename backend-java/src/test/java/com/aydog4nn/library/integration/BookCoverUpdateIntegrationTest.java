package com.aydog4nn.library.integration;

import com.aydog4nn.library.dto.book.BookUpdateRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.BookUpdateService;
import com.aydog4nn.library.storage.CoverStorage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class BookCoverUpdateIntegrationTest {
    private static final Path UPLOADS = temporaryDirectory();
    private static final String OLD_COVER = "old-cover.png";
    @Autowired BookUpdateService service;
    @MockitoSpyBean BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired WebApplicationContext context;
    @MockitoSpyBean PlatformTransactionManager transactionManager;
    @MockitoSpyBean CoverStorage covers;
    private Book book;
    private MockMvc mvc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("library.upload-directory", () -> UPLOADS.toString());
    }

    @BeforeEach
    void prepare() throws IOException {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        clearFiles();
        Files.write(UPLOADS.resolve(OLD_COVER), png());
        Author author = new Author();
        author.setFirstName("Yaşar");
        author.setLastName("Kemal");
        Category category = new Category();
        category.setName("Roman");
        book = new Book();
        book.setTitle("Eski başlık");
        book.setPublishYear(1955);
        book.setAuthor(authors.saveAndFlush(author));
        book.setCategory(categories.saveAndFlush(category));
        book.setCoverImagePath(OLD_COVER);
        book = books.saveAndFlush(book);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterAll
    static void removeFiles() throws IOException {
        clearFiles();
        Files.deleteIfExists(UPLOADS);
    }

    @Test
    void multipartPutReplacesCoverAndDeletesOldFileOnlyAfterCommit() throws Exception {
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            Book committed = books.findById(book.getId()).orElseThrow();
            assertThat(committed.getCoverImagePath()).isNotEqualTo(OLD_COVER);
            assertThat(UPLOADS.resolve(committed.getCoverImagePath())).exists();
            return invocation.callRealMethod();
        }).when(covers).delete(OLD_COVER);

        var metadata = new MockMultipartFile("book", "", "application/json",
                new ObjectMapper().writeValueAsBytes(request()));
        mvc.perform(multipart(HttpMethod.PUT, "/api/books/{id}", book.getId())
                .file(metadata).file(cover())).andExpect(status().isOk());
        Book updated = books.findById(book.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Yeni başlık");
        assertThat(UPLOADS.resolve(updated.getCoverImagePath())).hasBinaryContent(png());
        assertThat(UPLOADS.resolve(OLD_COVER)).doesNotExist();
        assertFileCount(1);
    }

    @Test
    void omittedCoverPreservesOldFileAndPath() throws Exception {
        var metadata = new MockMultipartFile("book", "", "application/json",
                new ObjectMapper().writeValueAsBytes(request()));
        mvc.perform(multipart(HttpMethod.PUT, "/api/books/{id}", book.getId()).file(metadata))
                .andExpect(status().isOk());
        assertThat(books.findById(book.getId()).orElseThrow().getCoverImagePath()).isEqualTo(OLD_COVER);
        assertThat(UPLOADS.resolve(OLD_COVER)).exists();
        assertFileCount(1);
    }

    @Test
    void invalidImageLeavesBookAndOldCoverUntouched() throws Exception {
        var metadata = new MockMultipartFile("book", "", "application/json",
                new ObjectMapper().writeValueAsBytes(request()));
        var invalid = new MockMultipartFile("cover", "invalid.png", "image/png", new byte[]{1, 2, 3});
        mvc.perform(multipart(HttpMethod.PUT, "/api/books/{id}", book.getId())
                .file(metadata).file(invalid)).andExpect(status().isBadRequest());
        assertOriginalBook();
        assertFileCount(1);
    }

    @Test
    void commitFailureRollsBackFieldsAndDeletesNewCover() throws Exception {
        failBeforeCommit();
        assertThatThrownBy(() -> service.update(book.getId(), request(), cover()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertOriginalBook();
        assertFileCount(1);
    }

    @Test
    void storageFailureRollsBackFieldsAndPreservesOldCover() throws Exception {
        doThrow(new UncheckedIOException(new IOException("Disk yazma hatası")))
                .when(covers).store(any());
        assertThatThrownBy(() -> service.update(book.getId(), request(), cover()))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR));
        assertOriginalBook();
        assertFileCount(1);
    }

    @Test
    void oldFileCleanupFailureDoesNotUndoCommittedUpdate() throws Exception {
        doThrow(new IOException("Eski dosya silinemedi")).when(covers).delete(OLD_COVER);
        var result = service.update(book.getId(), request(), cover());
        Book updated = books.findById(book.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Yeni başlık");
        assertThat(updated.getCoverImagePath()).isEqualTo(result.coverImagePath()).isNotEqualTo(OLD_COVER);
        assertThat(UPLOADS.resolve(updated.getCoverImagePath())).exists();
        assertThat(UPLOADS.resolve(OLD_COVER)).exists();
        assertFileCount(2);
    }

    @Test
    void rollbackCleanupFailureKeepsOriginalFailureAndOldBook() throws Exception {
        failBeforeCommit();
        doThrow(new IOException("Yeni dosya silinemedi")).when(covers).delete(anyString());
        assertThatThrownBy(() -> service.update(book.getId(), request(), cover()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(error -> assertThat(error.getSuppressed()).hasSize(1));
        assertOriginalBook();
        assertFileCount(2);
    }

    @Test
    void missingBookDoesNotStoreNewCover() throws Exception {
        assertThatThrownBy(() -> service.update(Integer.MAX_VALUE, request(), cover()))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertOriginalBook();
        assertFileCount(1);
    }

    @Test
    void writesCoverBeforeOpeningDatabaseTransaction() throws Exception {
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(covers).store(any());
        service.update(book.getId(), request(), cover());
        assertFileCount(1);
    }

    private void failBeforeCommit() {
        doAnswer(invocation -> {
            Object status = invocation.callRealMethod();
            TransactionDefinition definition = invocation.getArgument(0);
            if (definition.getPropagationBehavior() == TransactionDefinition.PROPAGATION_REQUIRES_NEW) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void beforeCommit(boolean readOnly) {
                        throw new DataIntegrityViolationException("Commit öncesi test hatası");
                    }
                });
            }
            return status;
        }).when(transactionManager).getTransaction(any(TransactionDefinition.class));
    }

    private BookUpdateRequest request() {
        return new BookUpdateRequest("Yeni başlık", 2000, book.getAuthor().getId(),
                book.getCategory().getId(), "Yeni açıklama");
    }

    private void assertOriginalBook() {
        Book stored = books.findById(book.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Eski başlık");
        assertThat(stored.getPublishYear()).isEqualTo(1955);
        assertThat(stored.getCoverImagePath()).isEqualTo(OLD_COVER);
        assertThat(UPLOADS.resolve(OLD_COVER)).exists();
    }

    private MockMultipartFile cover() throws IOException {
        return new MockMultipartFile("cover", "new-cover.png", "image/png", png());
    }

    private byte[] png() throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        return output.toByteArray();
    }

    private void assertFileCount(long expected) throws IOException {
        try (var files = Files.list(UPLOADS)) {
            assertThat(files.count()).isEqualTo(expected);
        }
    }

    private static void clearFiles() throws IOException {
        try (var files = Files.list(UPLOADS)) {
            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }
        }
    }

    private static Path temporaryDirectory() {
        try {
            return Files.createTempDirectory("library-cover-update-tests-");
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
