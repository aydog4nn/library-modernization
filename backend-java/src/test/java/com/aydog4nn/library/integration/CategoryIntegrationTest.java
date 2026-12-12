package com.aydog4nn.library.integration;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.dto.category.CategoryCreateRequest;
import com.aydog4nn.library.dto.category.CategoryUpdateRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.BookCreateService;
import com.aydog4nn.library.service.CategoryService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "library.upload-directory=${java.io.tmpdir}/library-category-tests-unused")
@ActiveProfiles("test")
class CategoryIntegrationTest {
    @Autowired CategoryService service;
    @Autowired BookCreateService bookService;
    @Autowired CategoryRepository categories;
    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired WebApplicationContext context;
    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void prepare() {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void createsTrimmedCategoryWithDefaults() throws Exception {
        mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryCreateRequest("  Öykü  "))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Öykü"))
                .andExpect(jsonPath("$.createDate").exists())
                .andExpect(jsonPath("$.bookCount").value(0));
        Category saved = categories.findAll().getFirst();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.isDeleted()).isFalse();
    }

    @Test
    void rejectsDuplicateActiveNameIgnoringCaseAndOuterWhitespace() throws Exception {
        service.create(new CategoryCreateRequest("Roman"));
        mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryCreateRequest(" ROMAN "))))
                .andExpect(status().isConflict());
        assertThat(categories.count()).isEqualTo(1);
    }

    @Test
    void permitsReuseOfInactiveOrDeletedName() {
        Category inactive = category("Roman");
        inactive.setActive(false);
        categories.saveAndFlush(inactive);
        Category deleted = category("Roman");
        deleted.setDeleted(true);
        categories.saveAndFlush(deleted);
        var created = service.create(new CategoryCreateRequest("Roman"));
        assertThat(created.id()).isNotIn(inactive.getId(), deleted.getId());
        assertThat(service.list()).hasSize(1);
    }

    @Test
    void validatesRequiredNameAndHundredCharacterBoundary() throws Exception {
        for (String name : new String[]{null, "", "   ", "a".repeat(101)}) {
            mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new CategoryCreateRequest(name))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        }
        assertThat(categories.count()).isZero();
        mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryCreateRequest("a".repeat(100)))))
                .andExpect(status().isCreated());
    }

    @Test
    void listsVisibleSummariesAndCountsOnlyVisibleBooksWithoutLoadingBooks() throws Exception {
        Category roman = category("Roman");
        category("Bilim");
        Category hidden = category("Gizli");
        hidden.setDeleted(true);
        categories.saveAndFlush(hidden);
        Category inactive = category("Pasif");
        inactive.setActive(false);
        categories.saveAndFlush(inactive);
        Author author = new Author();
        author.setFirstName("Yaşar");
        author.setLastName("Kemal");
        authors.saveAndFlush(author);
        book(roman, author, true, false);
        book(roman, author, true, false);
        book(roman, author, false, false);
        book(roman, author, true, true);
        var stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mvc.perform(get("/api/categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Bilim"))
                .andExpect(jsonPath("$[0].bookCount").value(0))
                .andExpect(jsonPath("$[1].name").value("Roman"))
                .andExpect(jsonPath("$[1].bookCount").value(2));
        assertThat(stats.getEntityStatistics(Book.class.getName()).getLoadCount()).isZero();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void bookCreationStillReusesExistingCategoryInsteadOfRejectingIt() {
        var category = service.create(new CategoryCreateRequest("Roman"));
        bookService.create(new BookCreateRequest("Deneme", 2000, null, null,
                "Ada", "Lovelace", "Roman", null), null);
        assertThat(categories.count()).isEqualTo(1);
        assertThat(books.findAll().getFirst().getCategory().getId()).isEqualTo(category.id());
    }

    @Test
    void detailsReturnOnlyCategorysVisibleBooksInPages() throws Exception {
        Category roman = category("Roman");
        Author author = author();
        book(roman, author, true, false);
        book(roman, author, true, false);
        book(roman, author, false, false);
        book(roman, author, true, true);
        book(category("Bilim"), author, true, false);
        mvc.perform(get("/api/categories/{id}", roman.getId()).param("page", "2").param("pageSize", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Roman"))
                .andExpect(jsonPath("$.books.totalElements").value(2))
                .andExpect(jsonPath("$.books.items.length()").value(1))
                .andExpect(jsonPath("$.books.page").value(2));
        mvc.perform(get("/api/categories/{id}", roman.getId()).param("pageSize", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updatesTrimmedNameAllowsOwnNameAndPreservesMetadataAndLinks() throws Exception {
        Category category = category("Roman");
        book(category, author(), true, false);
        var createdAt = categories.findById(category.getId()).orElseThrow().getCreateDate();
        mvc.perform(put("/api/categories/{id}", category.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryUpdateRequest(" ROMAN "))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("ROMAN"))
                .andExpect(jsonPath("$.bookCount").value(1));
        Category stored = categories.findById(category.getId()).orElseThrow();
        assertThat(stored.getCreateDate()).isEqualTo(createdAt);
        assertThat(stored.isActive()).isTrue();
        assertThat(stored.isDeleted()).isFalse();
        assertThat(books.findAll().getFirst().getCategory().getId()).isEqualTo(category.getId());
    }

    @Test
    void duplicateOrInvalidUpdateDoesNotChangeCategory() throws Exception {
        Category roman = category("Roman");
        category("Bilim");
        mvc.perform(put("/api/categories/{id}", roman.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryUpdateRequest(" BILIM "))))
                .andExpect(status().isConflict());
        for (String name : new String[]{null, " ", "x".repeat(101)}) {
            mvc.perform(put("/api/categories/{id}", roman.getId()).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new CategoryUpdateRequest(name))))
                    .andExpect(status().isBadRequest());
        }
        assertThat(categories.findById(roman.getId()).orElseThrow().getName()).isEqualTo("Roman");
    }

    @Test
    void categoryWithVisibleBookCannotBeDeleted() throws Exception {
        Category roman = category("Roman");
        book(roman, author(), true, false);
        mvc.perform(delete("/api/categories/{id}", roman.getId())).andExpect(status().isConflict());
        Category stored = categories.findById(roman.getId()).orElseThrow();
        assertThat(stored.isActive()).isTrue();
        assertThat(stored.isDeleted()).isFalse();
        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void softDeletePreservesInactiveAndDeletedBooksAndHidesCategory() throws Exception {
        Category roman = category("Roman");
        Author author = author();
        book(roman, author, false, false);
        book(roman, author, true, true);
        mvc.perform(delete("/api/categories/{id}", roman.getId())).andExpect(status().isNoContent());
        Category stored = categories.findById(roman.getId()).orElseThrow();
        assertThat(stored.isDeleted()).isTrue();
        assertThat(stored.isActive()).isFalse();
        assertThat(books.count()).isEqualTo(2);
        assertThat(authors.existsById(author.getId())).isTrue();
        mvc.perform(get("/api/categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/categories/{id}", roman.getId())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/categories/{id}", roman.getId())).andExpect(status().isNotFound());
        mvc.perform(put("/api/categories/{id}", roman.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryUpdateRequest("Yeni"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingAndInactiveCategoriesReturnNotFoundAcrossOperations() throws Exception {
        Category inactive = category("Pasif");
        inactive.setActive(false);
        categories.saveAndFlush(inactive);
        for (Integer id : new Integer[]{inactive.getId(), Integer.MAX_VALUE}) {
            mvc.perform(get("/api/categories/{id}", id)).andExpect(status().isNotFound());
            mvc.perform(delete("/api/categories/{id}", id)).andExpect(status().isNotFound());
            mvc.perform(put("/api/categories/{id}", id).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new CategoryUpdateRequest("Yeni"))))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void invalidIdsAreRejectedAcrossOperations() throws Exception {
        for (String id : new String[]{"0", "-1", "abc"}) {
            mvc.perform(get("/api/categories/{id}", id)).andExpect(status().isBadRequest());
            mvc.perform(delete("/api/categories/{id}", id)).andExpect(status().isBadRequest());
            mvc.perform(put("/api/categories/{id}", id).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new CategoryUpdateRequest("Yeni"))))
                    .andExpect(status().isBadRequest());
        }
    }

    private Author author() {
        Author author = new Author();
        author.setFirstName("Yaşar");
        author.setLastName("Kemal");
        return authors.saveAndFlush(author);
    }

    @Test
    void turkishIVariantsShareOneRuleAcrossCreateUpdateAndBookCreation() throws Exception {
        var existing = service.create(new CategoryCreateRequest("Bilim"));
        int bookNumber = 0;
        for (String name : new String[]{"bilim", "BILIM", "BİLİM", "bılım"}) {
            mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new CategoryCreateRequest(name))))
                    .andExpect(status().isConflict());
            mvc.perform(put("/api/categories/{id}", existing.id()).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new CategoryUpdateRequest(name))))
                    .andExpect(status().isOk());
            var createdBook = bookService.create(new BookCreateRequest("Kitap " + bookNumber++, 2000,
                    null, null, "Ada", "Lovelace", name, null), null);
            assertThat(books.findById(createdBook.id()).orElseThrow().getCategory().getId())
                    .isEqualTo(existing.id());
        }
        assertThat(categories.count()).isEqualTo(1);
    }

    @Test
    void foldingTreatsDottedAndDotlessWordsAsEquivalentWithoutChangingStoredName() throws Exception {
        var created = service.create(new CategoryCreateRequest("Ilık"));
        mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new CategoryCreateRequest("ilik"))))
                .andExpect(status().isConflict());
        assertThat(categories.findById(created.id()).orElseThrow().getName()).isEqualTo("Ilık");
    }

    private Category category(String name) {
        Category category = new Category();
        category.setName(name);
        return categories.saveAndFlush(category);
    }

    private void book(Category category, Author author, boolean active, boolean deleted) {
        Book book = new Book();
        book.setTitle("Kitap");
        book.setPublishYear(2000);
        book.setCategory(category);
        book.setAuthor(author);
        book.setActive(active);
        book.setDeleted(deleted);
        books.saveAndFlush(book);
    }
}
