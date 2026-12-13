package com.aydog4nn.library.integration;

import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import jakarta.persistence.EntityManagerFactory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import javax.imageio.ImageIO;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class MediaIntegrationTest {
    private static final Path ROOT = temporaryDirectory();
    private static final Path COVERS = ROOT.resolve("covers");
    private static final Path PHOTOS = ROOT.resolve("photos");
    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired WebApplicationContext context;
    private Book book;
    private Author author;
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
        Files.createDirectories(COVERS);
        Files.createDirectories(PHOTOS);
        Files.write(COVERS.resolve("cover.png"), image("png"));
        Files.write(PHOTOS.resolve("photo.png"), image("png"));
        author = new Author();
        author.setFirstName("Ada");
        author.setLastName("Lovelace");
        author.setPhotoPath("photo.png");
        author = authors.saveAndFlush(author);
        Category category = new Category();
        category.setName("Bilim");
        category = categories.saveAndFlush(category);
        book = new Book();
        book.setTitle("Deneme");
        book.setPublishYear(2000);
        book.setAuthor(author);
        book.setCategory(category);
        book.setCoverImagePath("cover.png");
        book = books.saveAndFlush(book);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterAll
    static void removeFiles() throws IOException {
        clearFiles();
        Files.deleteIfExists(ROOT);
    }

    @Test
    void servesBytesWithImageTypeAndSafeCacheHeadersWithoutLoadingEntities() throws Exception {
        var stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mvc.perform(get("/api/books/{id}/cover", book.getId())).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(image("png")))
                .andExpect(header().string("Cache-Control", "no-cache, private"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get("/api/authors/{id}/photo", author.getId())).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(image("png")));
        assertThat(stats.getEntityLoadCount()).isZero();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void servesSupportedJpegAndGifTypes() throws Exception {
        for (String extension : new String[]{"jpg", "jpeg", "gif"}) {
            byte[] bytes = image(extension.equals("jpg") ? "jpeg" : extension);
            String filename = "cover." + extension;
            Files.write(COVERS.resolve(filename), bytes);
            book.setCoverImagePath(filename);
            books.saveAndFlush(book);
            mvc.perform(get("/api/books/{id}/cover", book.getId())).andExpect(status().isOk())
                    .andExpect(content().contentType(extension.equals("gif") ? "image/gif" : "image/jpeg"))
                    .andExpect(content().bytes(bytes));
        }
    }

    @Test
    void conditionalImageRequestReturns304ButDeletedImageStillReturns404() throws Exception {
        var response = mvc.perform(get("/api/books/{id}/cover", book.getId()))
                .andExpect(status().isOk()).andReturn().getResponse();
        String etag = response.getHeader("ETag");
        assertThat(etag).isNotBlank();
        mvc.perform(get("/api/books/{id}/cover", book.getId()).header("If-None-Match", etag))
                .andExpect(status().isNotModified()).andExpect(content().string(""));
        var changedImage = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB), "png", changedImage);
        Files.write(COVERS.resolve("cover.png"), changedImage.toByteArray());
        mvc.perform(get("/api/books/{id}/cover", book.getId()).header("If-None-Match", etag))
                .andExpect(status().isOk()).andExpect(header().string("ETag", org.hamcrest.Matchers.not(etag)));
        book.setDeleted(true);
        books.saveAndFlush(book);
        mvc.perform(get("/api/books/{id}/cover", book.getId()).header("If-None-Match", etag))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingRecordOrNullPathReturnsNotFound() throws Exception {
        mvc.perform(get("/api/books/2147483647/cover")).andExpect(status().isNotFound());
        mvc.perform(get("/api/authors/2147483647/photo")).andExpect(status().isNotFound());
        book.setCoverImagePath(null);
        books.saveAndFlush(book);
        author.setPhotoPath(null);
        authors.saveAndFlush(author);
        assertBothNotFound();
    }

    @Test
    void missingDiskFileReturnsNotFound() throws Exception {
        Files.delete(COVERS.resolve("cover.png"));
        Files.delete(PHOTOS.resolve("photo.png"));
        assertBothNotFound();
    }

    @Test
    void inactiveAndDeletedRecordsCannotServeExistingFiles() throws Exception {
        book.setActive(false);
        books.saveAndFlush(book);
        author.setActive(false);
        authors.saveAndFlush(author);
        assertBothNotFound();
        book.setActive(true);
        book.setDeleted(true);
        books.saveAndFlush(book);
        author.setActive(true);
        author.setDeleted(true);
        authors.saveAndFlush(author);
        assertBothNotFound();
        assertThat(COVERS.resolve("cover.png")).exists();
        assertThat(PHOTOS.resolve("photo.png")).exists();
    }

    @Test
    void rejectsTraversalAndAbsolutePathsStoredInDatabase() throws Exception {
        Path outside = ROOT.resolve("outside.png");
        Files.write(outside, image("png"));
        book.setCoverImagePath("../outside.png");
        books.saveAndFlush(book);
        author.setPhotoPath(outside.toString());
        authors.saveAndFlush(author);
        assertBothNotFound();
    }

    @Test
    void doesNotFollowSymbolicLinksToOutsideFiles() throws Exception {
        Path outside = ROOT.resolve("outside.png");
        Files.write(outside, image("png"));
        Files.createSymbolicLink(COVERS.resolve("linked.png"), outside);
        Files.createSymbolicLink(PHOTOS.resolve("linked.png"), outside);
        book.setCoverImagePath("linked.png");
        books.saveAndFlush(book);
        author.setPhotoPath("linked.png");
        authors.saveAndFlush(author);
        assertBothNotFound();
    }

    @Test
    void refusesEmptyAndOversizedDiskFiles() throws Exception {
        Files.write(COVERS.resolve("cover.png"), new byte[0]);
        Files.write(PHOTOS.resolve("photo.png"), new byte[5 * 1024 * 1024 + 1]);
        assertBothNotFound();
    }

    @Test
    void rejectsUnsupportedExtensionsAndDirectories() throws Exception {
        Files.writeString(COVERS.resolve("document.txt"), "Dosya okunmamalı");
        Files.createDirectory(PHOTOS.resolve("folder.png"));
        book.setCoverImagePath("document.txt");
        books.saveAndFlush(book);
        author.setPhotoPath("folder.png");
        authors.saveAndFlush(author);
        assertBothNotFound();
    }

    @Test
    void invalidIdsReturnBadRequest() throws Exception {
        for (String id : new String[]{"0", "-1", "abc"}) {
            mvc.perform(get("/api/books/{id}/cover", id)).andExpect(status().isBadRequest());
            mvc.perform(get("/api/authors/{id}/photo", id)).andExpect(status().isBadRequest());
        }
    }

    private void assertBothNotFound() throws Exception {
        mvc.perform(get("/api/books/{id}/cover", book.getId())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Resim bulunamadı."));
        mvc.perform(get("/api/authors/{id}/photo", author.getId())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Resim bulunamadı."));
    }

    private byte[] image(String format) throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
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
            return Files.createTempDirectory("library-media-tests-");
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
