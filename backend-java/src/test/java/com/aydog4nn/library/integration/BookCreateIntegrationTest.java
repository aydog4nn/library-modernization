package com.aydog4nn.library.integration;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.BookCreateService;
import com.aydog4nn.library.storage.CoverStorage;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Year;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class BookCreateIntegrationTest {
    private static final Path UPLOADS = temporaryDirectory();
    @Autowired BookCreateService service;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @MockitoSpyBean BookRepository books;
    @MockitoSpyBean CoverStorage covers;
    @Autowired WebApplicationContext context;
    @MockitoSpyBean PlatformTransactionManager transactionManager;
    private MockMvc mvc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("library.upload-directory", () -> UPLOADS.toString());
    }

    @BeforeEach
    void resetData() throws IOException {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        clearFiles();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterAll
    static void removeUploads() throws IOException {
        clearFiles();
        Files.deleteIfExists(UPLOADS);
    }

    @Test
    void createsBookAndNewRelationsWithoutCover() {
        var result = service.create(request(" İnce Memed "), null);
        assertThat(result.id()).isNotNull();
        assertThat(result.title()).isEqualTo("İnce Memed");
        assertThat(result.authorFullName()).isEqualTo("Yaşar Kemal");
        assertThat(result.categoryName()).isEqualTo("Roman");
        assertThat(result.coverImagePath()).isNull();
        assertCounts(1, 1, 1);
    }

    @Test
    void reusesExistingRelationsSelectedByIdOrName() {
        Author author = author();
        Category category = category();
        service.create(new BookCreateRequest("Birinci", 2000, author.getId(), category.getId(),
                null, null, null, null), null);
        service.create(request("İkinci"), null);
        assertCounts(2, 1, 1);
    }

    @Test
    void rejectsBlankTitleAndMissingYearWithoutWritingAnything() {
        var invalid = new BookCreateRequest("  ", null, null, null, "Yaşar", "Kemal", "Roman", null);
        assertThatThrownBy(() -> service.create(invalid, null)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getErrors()).containsKeys("title", "publishYear"));
        assertCounts(0, 0, 0);
    }

    @Test
    void rejectsYearsOutsideAllowedRange() {
        for (int year : new int[] {1799, Year.now().getValue() + 1}) {
            var invalid = new BookCreateRequest("Kitap", year, null, null, "Yaşar", "Kemal", "Roman", null);
            assertThatThrownBy(() -> service.create(invalid, null)).isInstanceOfSatisfying(ApiException.class,
                    e -> assertThat(e.getErrors()).containsKey("publishYear"));
        }
        assertCounts(0, 0, 0);
    }

    @Test
    void rejectsMissingOrAmbiguousRelations() {
        var missing = new BookCreateRequest("Kitap", 2000, null, null, "Yaşar", " ", null, null);
        assertThatThrownBy(() -> service.create(missing, null)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getErrors()).containsKeys("newAuthorLastName", "categoryId"));
        var ambiguous = new BookCreateRequest("Kitap", 2000, 1, 1, "Yaşar", "Kemal", "Roman", null);
        assertThatThrownBy(() -> service.create(ambiguous, null)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getErrors()).containsKeys("authorId", "categoryId"));
        assertCounts(0, 0, 0);
    }

    @Test
    void checksBothReferencesBeforeCreatingNewRelations() {
        var missingCategory = new BookCreateRequest("Kitap", 2000, null, 999, "Yeni", "Yazar", null, null);
        assertThatThrownBy(() -> service.create(missingCategory, null)).isInstanceOf(ApiException.class);
        Author inactive = author();
        inactive.setActive(false);
        authors.saveAndFlush(inactive);
        var invalidAuthor = new BookCreateRequest("Kitap", 2000, inactive.getId(), null, null, null, "Yeni", null);
        assertThatThrownBy(() -> service.create(invalidAuthor, null)).isInstanceOf(ApiException.class);
        assertCounts(0, 1, 0);
    }

    @Test
    void rejectsDuplicateBeforeCreatingRelationsOrSavingCover() throws IOException {
        service.create(request("Kitap"), null);
        var duplicate = new BookCreateRequest(" kitap ", 2001, null, null, "Başka", "Yazar", "Başka", null);
        assertThatThrownBy(() -> service.create(duplicate, png())).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(409));
        assertCounts(1, 1, 1);
        assertNoFiles();
    }

    @Test
    void rejectsTurkishIVariantsRegardlessOfJvmLocale() {
        service.create(request("Kitap"), null);
        for (String variant : new String[] {"KİTAP", "KITAP", "kıtap", "kitap"}) {
            assertThatThrownBy(() -> service.create(request(variant), null))
                    .isInstanceOfSatisfying(ApiException.class,
                            failure -> assertThat(failure.getStatus().value()).isEqualTo(409));
        }
        assertCounts(1, 1, 1);
    }

    @Test
    void softDeletedTitleCanBeUsedAgain() {
        var first = service.create(request("Kitap"), null);
        Book deleted = books.findById(first.id()).orElseThrow();
        deleted.setDeleted(true);
        deleted.setActive(false);
        books.saveAndFlush(deleted);
        service.create(request("Kitap"), null);
        assertCounts(2, 1, 1);
    }

    @Test
    void rejectsFakeEmptyOversizedAndMismatchedImagesBeforeWriting() throws IOException {
        var fake = new MockMultipartFile("cover", "fake.png", "image/png", "not an image".getBytes(StandardCharsets.UTF_8));
        var empty = new MockMultipartFile("cover", "empty.png", "image/png", new byte[0]);
        var oversized = new MockMultipartFile("cover", "huge.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        var mismatch = new MockMultipartFile("cover", "wrong.jpg", "image/jpeg", png().getBytes());
        for (var file : new MockMultipartFile[] {fake, empty, oversized, mismatch}) {
            assertThatThrownBy(() -> service.create(request("Kitap"), file)).isInstanceOf(ApiException.class);
        }
        assertCounts(0, 0, 0);
        assertNoFiles();
    }

    @Test
    void storageFailureRollsBackNewAuthorAndCategory() throws IOException {
        doThrow(new UncheckedIOException(new IOException("disk unavailable"))).when(covers).store(any());
        assertThatThrownBy(() -> service.create(request("Kitap"), png())).isInstanceOf(ApiException.class);
        assertCounts(0, 0, 0);
        assertNoFiles();
    }

    @Test
    void databaseFailureRollsBackRelationsAndDeletesCover() throws IOException {
        doThrow(new DataIntegrityViolationException("forced failure")).when(books).saveAndFlush(any(Book.class));
        assertThatThrownBy(() -> service.create(request("Kitap"), png())).isInstanceOf(DataIntegrityViolationException.class);
        assertCounts(0, 0, 0);
        assertNoFiles();
    }

    @Test
    void commitPhaseFailureAlsoDeletesCoverAndRollsBackRecords() throws IOException {
        doAnswer(invocation -> {
            Object status = invocation.callRealMethod();
            TransactionDefinition definition = invocation.getArgument(0);
            if (definition.getPropagationBehavior() == TransactionDefinition.PROPAGATION_REQUIRES_NEW) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void beforeCommit(boolean readOnly) {
                        throw new IllegalStateException("forced commit-phase failure");
                    }
                });
            }
            return status;
        }).when(transactionManager).getTransaction(any(TransactionDefinition.class));
        assertThatThrownBy(() -> service.create(request("Kitap"), png())).isInstanceOf(IllegalStateException.class);
        assertCounts(0, 0, 0);
        assertNoFiles();
    }

    @Test
    void writesCoverBeforeOpeningDatabaseTransaction() throws Exception {
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(covers).store(any());
        service.create(request("Kapak transaction dışında"), png());
        assertCounts(1, 1, 1);
    }

    @Test
    void postReturnsFieldErrorsOrCreatedResponse() throws Exception {
        mvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"publishYear\":2000}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.title").exists());
        mvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(validJson()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.authorFullName").value("Yaşar Kemal"));
        assertCounts(1, 1, 1);
    }

    @Test
    void multipartCreatesBookAndStoresValidCover() throws Exception {
        var bookPart = new MockMultipartFile("book", "", "application/json", validJson().getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/books").file(bookPart).file(png()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.coverImagePath").isNotEmpty());
        Book book = books.findAll().getFirst();
        assertThat(Files.exists(UPLOADS.resolve(book.getCoverImagePath()))).isTrue();
        assertCounts(1, 1, 1);
    }

    @Test
    void preservesLongUnicodeDescriptionsAndListTruncation() {
        String description = "Türkçe açıklama ".repeat(100);
        var request = new BookCreateRequest("Kitap", 2000, null, null, "Yaşar", "Kemal", "Roman", description);
        var response = service.create(request, null);
        assertThat(books.findById(response.id()).orElseThrow().getDescription()).isEqualTo(description);
        assertThat(response.shortDescription()).isEqualTo(description.substring(0, 500) + "...");
    }

    private BookCreateRequest request(String title) {
        return new BookCreateRequest(title, 2000, null, null, " Yaşar ", " Kemal ", " Roman ", null);
    }

    private Author author() {
        Author author = new Author();
        author.setFirstName("Yaşar");
        author.setLastName("Kemal");
        return authors.saveAndFlush(author);
    }

    private Category category() {
        Category category = new Category();
        category.setName("Roman");
        return categories.saveAndFlush(category);
    }

    private void assertCounts(long bookCount, long authorCount, long categoryCount) {
        assertThat(books.count()).isEqualTo(bookCount);
        assertThat(authors.count()).isEqualTo(authorCount);
        assertThat(categories.count()).isEqualTo(categoryCount);
    }

    private static void assertNoFiles() throws IOException {
        try (var files = Files.list(UPLOADS)) {
            assertThat(files.toList()).isEmpty();
        }
    }

    private static void clearFiles() throws IOException {
        try (var files = Files.list(UPLOADS)) {
            for (Path file : files.toList()) { Files.delete(file); }
        }
    }

    private static Path temporaryDirectory() {
        try { return Files.createTempDirectory("library-create-test-"); }
        catch (IOException exception) { throw new UncheckedIOException(exception); }
    }

    private MockMultipartFile png() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        return new MockMultipartFile("cover", "cover.png", "image/png", output.toByteArray());
    }

    private String validJson() {
        return """
                {"title":"İnce Memed","publishYear":1955,
                 "newAuthorFirstName":"Yaşar","newAuthorLastName":"Kemal","newCategoryName":"Roman"}
                """;
    }
}
