package com.aydog4nn.library.integration;

import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "library.upload-directory=${java.io.tmpdir}/library-update-tests-unused")
@ActiveProfiles("test")
class BookUpdateIntegrationTest {
    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired WebApplicationContext context;
    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;
    private Book book;

    @BeforeEach
    void prepare() {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        Author author = author("Yaşar", "Kemal");
        Category category = category("Roman");
        book = new Book();
        book.setTitle("İnce Memed");
        book.setPublishYear(1955);
        book.setDescription("Eski açıklama");
        book.setCoverImagePath("existing-cover.png");
        book.setAuthor(author);
        book.setCategory(category);
        book = books.saveAndFlush(book);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void updatesFieldsAndRelationsWithoutReplacingIdentityOrCover() throws Exception {
        // Compare the persisted timestamp with itself after update, not the pre-rounding Java value.
        var persistedCreateDate = books.findById(book.getId()).orElseThrow().getCreateDate();
        Author replacementAuthor = author("Sabahattin", "Ali");
        Category replacementCategory = category("Öykü");
        Map<String, Object> payload = payload("  Yeni başlık  ");
        payload.put("authorId", replacementAuthor.getId());
        payload.put("categoryId", replacementCategory.getId());
        mvc.perform(put("/api/books/{id}", book.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Yeni başlık"));
        Book stored = books.findById(book.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Yeni başlık");
        assertThat(stored.getPublishYear()).isEqualTo(2000);
        assertThat(stored.getDescription()).isEqualTo("Yeni açıklama");
        assertThat(stored.getAuthor().getId()).isEqualTo(replacementAuthor.getId());
        assertThat(stored.getCategory().getId()).isEqualTo(replacementCategory.getId());
        assertThat(stored.getCreateDate()).isEqualTo(persistedCreateDate);
        assertThat(stored.getCoverImagePath()).isEqualTo("existing-cover.png");
        assertThat(stored.isActive()).isTrue();
        assertThat(stored.isDeleted()).isFalse();
        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void preservesLongLegacyDescriptionWithoutInventingAServerLimit() throws Exception {
        var input = payload("Uzun açıklama");
        String description = "Türkçe açıklama. ".repeat(200);
        input.put("description", description);
        update(book.getId().toString(), input, 200);
        assertThat(books.findById(book.getId()).orElseThrow().getDescription()).isEqualTo(description);
    }

    @Test
    void keepsOwnTitleAndAllowsClearingDescription() throws Exception {
        Map<String, Object> payload = payload(book.getTitle());
        payload.put("description", null);
        update(book.getId().toString(), payload, 200);
        assertThat(books.findById(book.getId()).orElseThrow().getDescription()).isNull();
    }

    @Test
    void rejectsAnotherBooksTitleWithoutChangingCurrentBook() throws Exception {
        Book other = new Book();
        other.setTitle("Başka kitap");
        other.setPublishYear(2000);
        other.setAuthor(book.getAuthor());
        other.setCategory(book.getCategory());
        books.saveAndFlush(other);
        update(book.getId().toString(), payload("  BAŞKA KİTAP  "), 409);
        assertOriginalFields();
        other.setActive(false);
        books.saveAndFlush(other);
        update(book.getId().toString(), payload(other.getTitle()), 409);
        other.setDeleted(true);
        books.saveAndFlush(other);
        update(book.getId().toString(), payload(other.getTitle()), 200);
    }

    @Test
    void rejectsMissingInactiveAndDeletedBooks() throws Exception {
        update("2147483647", payload("Yeni"), 404);
        book.setActive(false);
        books.saveAndFlush(book);
        update(book.getId().toString(), payload("Yeni"), 404);
        book.setActive(true);
        book.setDeleted(true);
        books.saveAndFlush(book);
        update(book.getId().toString(), payload("Yeni"), 404);
        assertOriginalFields();
    }

    @Test
    void rejectsMissingOrUnavailableRelationsWithoutPartialChanges() throws Exception {
        Map<String, Object> payload = payload("Yeni");
        payload.put("authorId", 2147483647);
        update(book.getId().toString(), payload, 400);
        payload = payload("Yeni");
        payload.put("categoryId", 2147483647);
        update(book.getId().toString(), payload, 400);
        Author author = authors.findById(book.getAuthor().getId()).orElseThrow();
        author.setActive(false);
        authors.saveAndFlush(author);
        update(book.getId().toString(), payload("Yeni"), 400);
        author.setActive(true);
        authors.saveAndFlush(author);
        Category category = categories.findById(book.getCategory().getId()).orElseThrow();
        category.setDeleted(true);
        categories.saveAndFlush(category);
        update(book.getId().toString(), payload("Yeni"), 400);
        assertOriginalFields();
    }

    @Test
    void rejectsInvalidFieldsAndFutureYearWithoutChangingBook() throws Exception {
        Map<String, Object> payload = payload(" ");
        payload.put("publishYear", null);
        payload.put("authorId", null);
        payload.put("categoryId", 0);
        mvc.perform(put("/api/books/{id}", book.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.publishYear").exists())
                .andExpect(jsonPath("$.errors.authorId").exists())
                .andExpect(jsonPath("$.errors.categoryId").exists());
        for (int year : new int[]{1799, Year.now().getValue() + 1}) {
            payload = payload("Yeni");
            payload.put("publishYear", year);
            update(book.getId().toString(), payload, 400);
        }
        assertOriginalFields();
    }

    @Test
    void rejectsInvalidIdsAndMalformedJson() throws Exception {
        for (String id : new String[]{"0", "-1", "abc"}) {
            update(id, payload("Yeni"), 400);
        }
        mvc.perform(put("/api/books/{id}", book.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{")).andExpect(status().isBadRequest());
        assertOriginalFields();
    }

    private void update(String id, Map<String, Object> payload, int expectedStatus) throws Exception {
        mvc.perform(put("/api/books/{id}", id).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload))).andExpect(status().is(expectedStatus));
    }

    private Map<String, Object> payload(String title) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("publishYear", 2000);
        payload.put("authorId", book.getAuthor().getId());
        payload.put("categoryId", book.getCategory().getId());
        payload.put("description", "Yeni açıklama");
        return payload;
    }

    private void assertOriginalFields() {
        Book stored = books.findById(book.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("İnce Memed");
        assertThat(stored.getPublishYear()).isEqualTo(1955);
        assertThat(stored.getDescription()).isEqualTo("Eski açıklama");
    }

    private Author author(String firstName, String lastName) {
        Author author = new Author();
        author.setFirstName(firstName);
        author.setLastName(lastName);
        return authors.saveAndFlush(author);
    }

    private Category category(String name) {
        Category category = new Category();
        category.setName(name);
        return categories.saveAndFlush(category);
    }
}
