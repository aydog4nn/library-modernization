package com.aydog4nn.library.integration;

import com.aydog4nn.library.dto.author.AuthorWriteRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.AuthorService;
import com.aydog4nn.library.storage.AuthorPhotoStorage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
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
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthorPhotoIntegrationTest {
    private static final Path ROOT = temporaryDirectory();
    private static final Path PHOTOS = ROOT.resolve("authors");
    private static final Path COVERS = ROOT.resolve("covers");
    @Autowired AuthorService service;
    @MockitoSpyBean AuthorRepository authors;
    @Autowired BookRepository books;
    @Autowired CategoryRepository categories;
    @Autowired WebApplicationContext context;
    @MockitoSpyBean PlatformTransactionManager transactionManager;
    @MockitoSpyBean AuthorPhotoStorage photos;
    private final ObjectMapper json = new ObjectMapper();
    private Integer authorId;
    private String oldPhoto;
    private MockMvc mvc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("library.upload-directory", () -> COVERS.toString());
        registry.add("library.author-photo-directory", () -> PHOTOS.toString());
    }

    @BeforeEach
    void prepare() throws IOException {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        clearFiles();
        Files.createDirectories(PHOTOS);
        Files.createDirectories(COVERS);
        Files.writeString(COVERS.resolve("unrelated-cover.txt"), "Korunacak kapak");
        var created = service.create(new AuthorWriteRequest("Ada", "Lovelace", "Eski biyografi"), photo());
        authorId = created.author().id();
        oldPhoto = created.author().photoPath();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterAll
    static void removeFiles() throws IOException {
        clearFiles();
        Files.deleteIfExists(ROOT);
    }

    @Test
    void multipartCreatesAuthorWithPhotoInSeparateDirectory() throws Exception {
        var metadata = metadata(new AuthorWriteRequest("Grace", "Hopper", "Biyografi"));
        mvc.perform(multipart("/api/authors").file(metadata).file(photo()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.photoPath").isString());
        var grace = authors.findFirstVisibleByName("Grace", "Hopper").orElseThrow();
        assertThat(PHOTOS.resolve(grace.getPhotoPath())).hasBinaryContent(png());
        assertThat(COVERS.resolve("unrelated-cover.txt")).hasContent("Korunacak kapak");
        assertPhotoCount(2);
    }

    @Test
    void replacesPhotoAndRemovesOldFileOnlyAfterCommit() throws Exception {
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            var stored = authors.findById(authorId).orElseThrow();
            assertThat(stored.getPhotoPath()).isNotEqualTo(oldPhoto);
            assertThat(PHOTOS.resolve(stored.getPhotoPath())).exists();
            return invocation.callRealMethod();
        }).when(photos).delete(oldPhoto);
        mvc.perform(multipart(HttpMethod.PUT, "/api/authors/{id}", authorId)
                .file(metadata(updatedRequest())).file(photo())).andExpect(status().isOk());
        var stored = authors.findById(authorId).orElseThrow();
        assertThat(stored.getBiography()).isEqualTo("Yeni biyografi");
        assertThat(PHOTOS.resolve(stored.getPhotoPath())).hasBinaryContent(png());
        assertThat(PHOTOS.resolve(oldPhoto)).doesNotExist();
        assertPhotoCount(1);
    }

    @Test
    void repeatedCreateDoesNotReplacePhotoOrBiographyOrLeaveNewFile() throws Exception {
        mvc.perform(multipart("/api/authors").file(metadata(updatedRequest())).file(photo()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(authorId))
                .andExpect(jsonPath("$.photoPath").value(oldPhoto));
        assertOriginalAuthor();
        assertPhotoCount(1);
    }

    @Test
    void concurrentReuseCleansStagedPhotoWithoutChangingExistingAuthor() throws Exception {
        var existing = authors.findById(authorId).orElseThrow();
        org.mockito.Mockito.doReturn(java.util.Optional.empty())
                .doReturn(java.util.Optional.of(existing)).when(authors)
                .findFirstVisibleByName("Ada", "Lovelace");
        var result = service.create(updatedRequest(), photo());
        assertThat(result.created()).isFalse();
        assertOriginalAuthor();
        assertPhotoCount(1);
    }

    @Test
    void omittedPhotoPreservesExistingPhoto() throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, "/api/authors/{id}", authorId)
                .file(metadata(updatedRequest()))).andExpect(status().isOk());
        assertThat(authors.findById(authorId).orElseThrow().getPhotoPath()).isEqualTo(oldPhoto);
        assertThat(PHOTOS.resolve(oldPhoto)).exists();
        assertPhotoCount(1);
    }

    @Test
    void invalidPhotoReturnsPhotoFieldErrorWithoutChangingAuthor() throws Exception {
        var invalid = new MockMultipartFile("photo", "invalid.png", "image/png", new byte[]{1, 2, 3});
        mvc.perform(multipart(HttpMethod.PUT, "/api/authors/{id}", authorId)
                .file(metadata(updatedRequest())).file(invalid))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.photo").exists());
        assertOriginalAuthor();
        assertPhotoCount(1);
    }

    @Test
    void photoWriteFailureRollsBackTextUpdate() throws Exception {
        doThrow(new UncheckedIOException(new IOException("Disk yazma hatası"))).when(photos).store(any());
        assertThatThrownBy(() -> service.update(authorId, updatedRequest(), photo()))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR));
        assertOriginalAuthor();
        assertPhotoCount(1);
    }

    @Test
    void updateCommitFailureDeletesNewPhotoAndPreservesOldAuthor() throws Exception {
        failBeforeCommit();
        assertThatThrownBy(() -> service.update(authorId, updatedRequest(), photo()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertOriginalAuthor();
        assertPhotoCount(1);
    }

    @Test
    void createCommitFailureLeavesNoAuthorOrNewPhoto() throws Exception {
        failBeforeCommit();
        assertThatThrownBy(() -> service.create(new AuthorWriteRequest("Grace", "Hopper", null), photo()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(authors.count()).isEqualTo(1);
        assertThat(authors.findFirstVisibleByName("Grace", "Hopper")).isEmpty();
        assertOriginalAuthor();
        assertPhotoCount(1);
    }

    @Test
    void oldPhotoCleanupFailureDoesNotUndoSuccessfulUpdate() throws Exception {
        doThrow(new IOException("Eski fotoğraf silinemedi")).when(photos).delete(oldPhoto);
        var updated = service.update(authorId, updatedRequest(), photo());
        assertThat(authors.findById(authorId).orElseThrow().getPhotoPath()).isEqualTo(updated.photoPath());
        assertThat(PHOTOS.resolve(updated.photoPath())).exists();
        assertThat(PHOTOS.resolve(oldPhoto)).exists();
        assertPhotoCount(2);
    }

    @Test
    void rollbackCleanupFailureDoesNotHideOriginalFailure() throws Exception {
        failBeforeCommit();
        doThrow(new IOException("Yeni fotoğraf silinemedi")).when(photos).delete(anyString());
        assertThatThrownBy(() -> service.update(authorId, updatedRequest(), photo()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(error -> assertThat(error.getSuppressed()).hasSize(1));
        assertOriginalAuthor();
        assertPhotoCount(2);
    }

    @Test
    void softDeletePreservesPhotoFileAndPath() throws Exception {
        service.delete(authorId);
        var stored = authors.findById(authorId).orElseThrow();
        assertThat(stored.isDeleted()).isTrue();
        assertThat(stored.getPhotoPath()).isEqualTo(oldPhoto);
        assertThat(PHOTOS.resolve(oldPhoto)).exists();
        assertPhotoCount(1);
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

    @Test
    void writesPhotosBeforeOpeningDatabaseTransaction() throws Exception {
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return invocation.callRealMethod();
        }).when(photos).store(any());
        service.update(authorId, updatedRequest(), photo());
        service.create(new AuthorWriteRequest("Grace", "Hopper", null), photo());
        assertPhotoCount(2);
    }

    private AuthorWriteRequest updatedRequest() {
        return new AuthorWriteRequest("Ada", "Lovelace", "Yeni biyografi");
    }

    private MockMultipartFile metadata(AuthorWriteRequest request) {
        return new MockMultipartFile("author", "", "application/json", json.writeValueAsBytes(request));
    }

    private MockMultipartFile photo() throws IOException {
        return new MockMultipartFile("photo", "photo.png", "image/png", png());
    }

    private byte[] png() throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        return output.toByteArray();
    }

    private void assertOriginalAuthor() {
        var stored = authors.findById(authorId).orElseThrow();
        assertThat(stored.getBiography()).isEqualTo("Eski biyografi");
        assertThat(stored.getPhotoPath()).isEqualTo(oldPhoto);
        assertThat(PHOTOS.resolve(oldPhoto)).exists();
    }

    private void assertPhotoCount(long expected) throws IOException {
        try (var files = Files.list(PHOTOS)) {
            assertThat(files.count()).isEqualTo(expected);
        }
    }

    private static void clearFiles() throws IOException {
        try (var files = Files.walk(ROOT)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                if (!path.equals(ROOT)) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static Path temporaryDirectory() {
        try {
            return Files.createTempDirectory("library-author-photo-tests-");
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
