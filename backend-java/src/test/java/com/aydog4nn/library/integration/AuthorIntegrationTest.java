package com.aydog4nn.library.integration;

import com.aydog4nn.library.dto.author.AuthorWriteRequest;
import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.AuthorService;
import com.aydog4nn.library.service.BookCreateService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "library.upload-directory=${java.io.tmpdir}/library-author-tests-unused")
@ActiveProfiles("test")
class AuthorIntegrationTest {
    @Autowired AuthorService service;
    @Autowired BookCreateService bookService;
    @Autowired AuthorRepository authors;
    @Autowired BookRepository books;
    @Autowired CategoryRepository categories;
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
    void createsTrimmedAuthorAndBiography() throws Exception {
        mvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new AuthorWriteRequest(" Yaşar ", " Kemal ", "Türkçe biyografi"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.firstName").value("Yaşar"))
                .andExpect(jsonPath("$.lastName").value("Kemal"))
                .andExpect(jsonPath("$.biography").value("Türkçe biyografi"))
                .andExpect(jsonPath("$.bookCount").value(0));
        Author stored = authors.findAll().getFirst();
        assertThat(stored.isActive()).isTrue();
        assertThat(stored.isDeleted()).isFalse();
    }

    @Test
    void reusesFoldedNameWithoutOverwritingBiography() throws Exception {
        var existing = service.create(new AuthorWriteRequest("Işık", "Yılmaz", "İlk biyografi")).author();
        mvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new AuthorWriteRequest(" İŞİK ", "YILMAZ", "Değişmemeli"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(existing.id()))
                .andExpect(jsonPath("$.biography").value("İlk biyografi"));
        assertThat(authors.count()).isEqualTo(1);
    }

    @Test
    void validatesNameAndBiographyBoundaries() throws Exception {
        AuthorWriteRequest[] invalid = {
                new AuthorWriteRequest(null, "Soyad", null),
                new AuthorWriteRequest(" ", "Soyad", null),
                new AuthorWriteRequest("Ad", null, null),
                new AuthorWriteRequest("Ad", " ", null),
                new AuthorWriteRequest("a".repeat(51), "Soyad", null),
                new AuthorWriteRequest("Ad", "s".repeat(51), null),
                new AuthorWriteRequest("Ad", "Soyad", "b".repeat(1001))
        };
        for (AuthorWriteRequest request : invalid) {
            mvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(request))).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors").exists());
        }
        assertThat(authors.count()).isZero();
        mvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new AuthorWriteRequest("a".repeat(50), "s".repeat(50), "b".repeat(1000)))))
                .andExpect(status().isCreated());
    }

    @Test
    void listsVisibleAuthorsAndCountsBooksWithoutLoadingBookEntities() throws Exception {
        Author ada = author("Ada", "Lovelace");
        author("Grace", "Hopper");
        Author hidden = author("Gizli", "Yazar");
        hidden.setDeleted(true);
        authors.saveAndFlush(hidden);
        Author inactive = author("Pasif", "Yazar");
        inactive.setActive(false);
        authors.saveAndFlush(inactive);
        book(ada, true, false);
        book(ada, true, false);
        book(ada, false, false);
        book(ada, true, true);
        var stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mvc.perform(get("/api/authors")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].firstName").value("Ada"))
                .andExpect(jsonPath("$[0].bookCount").value(2))
                .andExpect(jsonPath("$[1].bookCount").value(0));
        assertThat(stats.getEntityStatistics(Book.class.getName()).getLoadCount()).isZero();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void detailsPageOnlyAuthorsVisibleBooks() throws Exception {
        Author author = author("Ada", "Lovelace");
        book(author, true, false);
        book(author, true, false);
        book(author, true, false);
        book(author, false, false);
        book(author, true, true);
        book(author("Grace", "Hopper"), true, false);
        mvc.perform(get("/api/authors/{id}", author.getId()).param("page", "2").param("pageSize", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.books.totalElements").value(3))
                .andExpect(jsonPath("$.books.items.length()").value(1));
        mvc.perform(get("/api/authors/{id}", author.getId()).param("pageSize", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updatesFieldsPreservesPhotoAndMetadataAndCanClearBiography() throws Exception {
        Author author = author("Eski", "Yazar");
        author.setPhotoPath("existing-author.png");
        author.setBiography("Eski biyografi");
        authors.saveAndFlush(author);
        var createdAt = authors.findById(author.getId()).orElseThrow().getCreateDate();
        book(author, true, false);
        mvc.perform(put("/api/authors/{id}", author.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new AuthorWriteRequest(" Yeni ", " Yazar ", null))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bookCount").value(1));
        Author stored = authors.findById(author.getId()).orElseThrow();
        assertThat(stored.getFirstName()).isEqualTo("Yeni");
        assertThat(stored.getBiography()).isNull();
        assertThat(stored.getPhotoPath()).isEqualTo("existing-author.png");
        assertThat(stored.getCreateDate()).isEqualTo(createdAt);
        assertThat(books.findAll().getFirst().getAuthor().getId()).isEqualTo(author.getId());
    }

    @Test
    void updateAllowsAnotherAuthorsNameLikeSourceAndCreateChoosesFirstId() throws Exception {
        Author first = author("Ada", "Lovelace");
        Author second = author("Grace", "Hopper");
        mvc.perform(put("/api/authors/{id}", second.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new AuthorWriteRequest("Ada", "Lovelace", null))))
                .andExpect(status().isOk());
        assertThat(authors.count()).isEqualTo(2);
        var reused = service.create(new AuthorWriteRequest("Ada", "Lovelace", null));
        assertThat(reused.created()).isFalse();
        assertThat(reused.author().id()).isEqualTo(first.getId());
    }

    @Test
    void visibleBooksPreventAuthorDeletion() throws Exception {
        Author author = author("Ada", "Lovelace");
        book(author, true, false);
        mvc.perform(delete("/api/authors/{id}", author.getId())).andExpect(status().isConflict());
        assertThat(authors.findById(author.getId()).orElseThrow().isDeleted()).isFalse();
        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void softDeleteKeepsHiddenBooksAndPhotoAndHidesAuthor() throws Exception {
        Author author = author("Ada", "Lovelace");
        author.setPhotoPath("existing-photo.png");
        authors.saveAndFlush(author);
        book(author, false, false);
        book(author, true, true);
        mvc.perform(delete("/api/authors/{id}", author.getId())).andExpect(status().isNoContent());
        Author stored = authors.findById(author.getId()).orElseThrow();
        assertThat(stored.isActive()).isFalse();
        assertThat(stored.isDeleted()).isTrue();
        assertThat(stored.getPhotoPath()).isEqualTo("existing-photo.png");
        assertThat(books.count()).isEqualTo(2);
        mvc.perform(get("/api/authors")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/authors/{id}", author.getId())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/authors/{id}", author.getId())).andExpect(status().isNotFound());
    }

    @Test
    void rejectsMissingHiddenAndInvalidIds() throws Exception {
        Author hidden = author("Gizli", "Yazar");
        hidden.setActive(false);
        authors.saveAndFlush(hidden);
        for (Integer id : new Integer[]{Integer.MAX_VALUE, hidden.getId()}) {
            mvc.perform(get("/api/authors/{id}", id)).andExpect(status().isNotFound());
            mvc.perform(delete("/api/authors/{id}", id)).andExpect(status().isNotFound());
            mvc.perform(put("/api/authors/{id}", id).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new AuthorWriteRequest("Ad", "Soyad", null))))
                    .andExpect(status().isNotFound());
        }
        for (String id : new String[]{"0", "-1", "abc"}) {
            mvc.perform(get("/api/authors/{id}", id)).andExpect(status().isBadRequest());
            mvc.perform(delete("/api/authors/{id}", id)).andExpect(status().isBadRequest());
            mvc.perform(put("/api/authors/{id}", id).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new AuthorWriteRequest("Ad", "Soyad", null))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void bookCreationReusesTheSameFoldedAuthorMatch() {
        var existing = service.create(new AuthorWriteRequest("Işık", "Yılmaz", "Biyografi")).author();
        var book = bookService.create(new BookCreateRequest("Deneme", 2000, null, null,
                "İŞİK", "YILMAZ", "Roman", null), null);
        assertThat(books.findById(book.id()).orElseThrow().getAuthor().getId()).isEqualTo(existing.id());
        assertThat(authors.count()).isEqualTo(1);
    }

    @Test
    void invalidUpdateDoesNotChangeExistingAuthor() throws Exception {
        Author author = author("Ada", "Lovelace");
        mvc.perform(put("/api/authors/{id}", author.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new AuthorWriteRequest(" ", "Soyad", "x".repeat(1001)))))
                .andExpect(status().isBadRequest());
        Author stored = authors.findById(author.getId()).orElseThrow();
        assertThat(stored.getFirstName()).isEqualTo("Ada");
        assertThat(stored.getBiography()).isNull();
    }

    private Author author(String firstName, String lastName) {
        Author author = new Author();
        author.setFirstName(firstName);
        author.setLastName(lastName);
        return authors.saveAndFlush(author);
    }

    private void book(Author author, boolean active, boolean deleted) {
        Category category = new Category();
        category.setName("Roman");
        categories.saveAndFlush(category);
        Book book = new Book();
        book.setTitle("Kitap");
        book.setPublishYear(2000);
        book.setAuthor(author);
        book.setCategory(category);
        book.setActive(active);
        book.setDeleted(deleted);
        books.saveAndFlush(book);
    }
}
