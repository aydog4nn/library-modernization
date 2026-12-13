package com.aydog4nn.library.integration;

import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class LibraryPageIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    private MockMvc mvc;
    private Author author;
    private Category category;

    @BeforeEach
    void prepare() {
        books.deleteAll(); authors.deleteAll(); categories.deleteAll();
        author = new Author(); author.setFirstName("Yaşar"); author.setLastName("Kemal");
        author = authors.saveAndFlush(author);
        category = new Category(); category.setName("Roman"); category = categories.saveAndFlush(category);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void rendersCatalogWithVisibleBooksAndEscapesUserContent() throws Exception {
        book("İnce Memed <script>alert(1)</script>");
        var hidden = book("Gizli kitap"); hidden.setDeleted(true); books.saveAndFlush(hidden);
        var result = mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html")).andReturn();
        var html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("İnce Memed &lt;script&gt;", "Yaşar Kemal", "1 kitap")
                .doesNotContain("<script>alert(1)</script>", "Gizli kitap");
    }

    @Test
    void preservesSearchFiltersAcrossPageLinksAndShowsEmptyState() throws Exception {
        book("İnce Memed 1"); book("İnce Memed 2");
        var html = mvc.perform(get("/books").param("searchTerm", "İnce Memed").param("categoryId", category.getId().toString())
                        .param("authorId", author.getId().toString()).param("publishYear", "1955").param("pageSize", "1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("page=2", "searchTerm=", "categoryId=" + category.getId(),
                "authorId=" + author.getId(), "publishYear=1955", "pageSize=1");
        mvc.perform(get("/books").param("searchTerm", "Eşleşme yok"))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Burada henüz kitap yok.")));
    }

    @Test
    void rendersBookAuthorAndCategoryDetailsAndDirectories() throws Exception {
        var book = book("İnce Memed");
        for (String url : new String[]{"/books/" + book.getId(), "/authors", "/authors/" + author.getId(),
                "/categories", "/categories/" + category.getId()}) {
            mvc.perform(get(url)).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("text/html"));
        }
    }

    @Test
    void pageErrorsAreHtmlWhileApiErrorsRemainProblemJson() throws Exception {
        mvc.perform(get("/books/9999999")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"));
        mvc.perform(get("/books").param("page", "abc")).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("text/html"));
        mvc.perform(get("/authors/" + author.getId()).param("page", "0"))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("text/html"));
        mvc.perform(get("/api/books/9999999")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    void rendersCreateAndEditFormsWithInitialDataAndUploadControls() throws Exception {
        var current = book("İnce Memed");
        for (String path : new String[]{"/books/new", "/books/" + current.getId() + "/edit",
                "/authors/new", "/authors/" + author.getId() + "/edit",
                "/categories/new", "/categories/" + category.getId() + "/edit"}) {
            mvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("text/html"))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("data-library-form")));
        }
        var html = mvc.perform(get("/books/" + current.getId() + "/edit")).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("İnce Memed", "Yaşar Kemal", "name=\"cover\"", "data-method=\"PUT\"")
                .doesNotContain("name=\"newAuthorFirstName\"");
        mvc.perform(get("/books/99999999/edit")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"));
    }

    private Book book(String title) {
        var book = new Book(); book.setTitle(title); book.setAuthor(author);
        book.setCategory(category); book.setPublishYear(1955);
        return books.saveAndFlush(book);
    }
}
