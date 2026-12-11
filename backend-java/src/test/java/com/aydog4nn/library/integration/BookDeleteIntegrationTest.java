package com.aydog4nn.library.integration;

import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.storage.CoverStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "library.upload-directory=${java.io.tmpdir}/library-delete-tests-unused")
@ActiveProfiles("test")
class BookDeleteIntegrationTest {
    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired WebApplicationContext context;
    @MockitoSpyBean CoverStorage covers;
    private MockMvc mvc;
    private Book book;

    @BeforeEach
    void prepare() {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        Author author = new Author();
        author.setFirstName("Yaşar");
        author.setLastName("Kemal");
        Category category = new Category();
        category.setName("Roman");
        book = new Book();
        book.setTitle("İnce Memed");
        book.setPublishYear(1955);
        book.setDescription("Korunacak açıklama");
        book.setCoverImagePath("existing-cover.png");
        book.setAuthor(authors.saveAndFlush(author));
        book.setCategory(categories.saveAndFlush(category));
        book = books.saveAndFlush(book);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void deletionKeepsRowRelationsAndCoverButHidesBook() throws Exception {
        mvc.perform(delete("/api/books/{id}", book.getId()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // Test transaction'ı yok: yeni okumada servis commit'inin kalıcılığını kontrol ederiz.
        Book stored = books.findById(book.getId()).orElseThrow();
        assertThat(stored.isDeleted()).isTrue();
        assertThat(stored.isActive()).isFalse();
        assertThat(stored.getTitle()).isEqualTo(book.getTitle());
        assertThat(stored.getDescription()).isEqualTo(book.getDescription());
        assertThat(stored.getCoverImagePath()).isEqualTo(book.getCoverImagePath());
        assertThat(stored.getAuthor().getId()).isEqualTo(book.getAuthor().getId());
        assertThat(stored.getCategory().getId()).isEqualTo(book.getCategory().getId());
        assertThat(authors.existsById(book.getAuthor().getId())).isTrue();
        assertThat(categories.existsById(book.getCategory().getId())).isTrue();
        verifyNoInteractions(covers);

        mvc.perform(get("/api/books")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/books/{id}", book.getId())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/books/{id}", book.getId())).andExpect(status().isNotFound());
        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void inactiveBookCannotBeDeleted() throws Exception {
        book.setActive(false);
        books.saveAndFlush(book);
        mvc.perform(delete("/api/books/{id}", book.getId())).andExpect(status().isNotFound());
        assertThat(books.findById(book.getId()).orElseThrow().isDeleted()).isFalse();
    }

    @Test
    void missingBookReturnsNotFoundWithoutChangingExistingBook() throws Exception {
        mvc.perform(delete("/api/books/2147483647")).andExpect(status().isNotFound());
        Book stored = books.findById(book.getId()).orElseThrow();
        assertThat(stored.isActive()).isTrue();
        assertThat(stored.isDeleted()).isFalse();
    }

    @Test
    void invalidIdsReturnBadRequest() throws Exception {
        for (String id : new String[]{"0", "-1", "abc"}) {
            mvc.perform(delete("/api/books/{id}", id)).andExpect(status().isBadRequest());
        }
        assertThat(books.findById(book.getId()).orElseThrow().isDeleted()).isFalse();
    }
}
