package com.aydog4nn.library.integration;

import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.AuthorRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.service.BookQueryService;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "library.upload-directory=${java.io.tmpdir}/library-query-tests-unused")
@ActiveProfiles("test")
class BookQueryIntegrationTest {
    @Autowired BookQueryService service;
    @MockitoSpyBean BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired WebApplicationContext context;
    private Statistics statistics;
    private MockMvc mvc;
    private Author author;
    private Category category;

    @BeforeEach
    void prepare() {
        books.deleteAll();
        authors.deleteAll();
        categories.deleteAll();
        author = author("Ada", "Lovelace");
        category = category("Bilim");
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void defaultsToFirstTwelveVisibleBooksInIdOrder() {
        List<Book> visible = createBooks(15);
        Book inactive = book("Inactive", author, category, 2000, null);
        inactive.setActive(false);
        books.saveAndFlush(inactive);
        Book deleted = book("Deleted", author, category, 2000, null);
        deleted.setDeleted(true);
        books.saveAndFlush(deleted);

        var page = service.search(search(null, null, null, null, null, null));
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.pageSize()).isEqualTo(12);
        assertThat(page.totalElements()).isEqualTo(15);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.items()).extracting(item -> item.id())
                .containsExactlyElementsOf(visible.subList(0, 12).stream().map(Book::getId).toList());
    }

    @Test
    void pagesInDatabaseWithoutLoadingAllMatchesOrLazyRelations() {
        List<Book> all = createBooks(25);
        statistics.clear();
        var page = service.search(search(null, null, null, null, 2, 5));
        assertThat(page.items()).extracting(item -> item.id())
                .containsExactlyElementsOf(all.subList(5, 10).stream().map(Book::getId).toList());
        assertThat(page.totalElements()).isEqualTo(25);
        assertThat(statistics.getEntityStatistics(Book.class.getName()).getLoadCount()).isEqualTo(5);
        // One bounded content query and one count; no per-book author/category queries.
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void combinesTextCategoryAuthorAndYearFilters() {
        Book target = book("Hedef", author, category, 1955, "Derin bir anlatı");
        book("Başka yıl", author, category, 1956, "Derin bir anlatı");
        book("Başka kategori", author, category("Roman"), 1955, "Derin bir anlatı");
        book("Başka yazar", author("Grace", "Hopper"), category, 1955, "Derin bir anlatı");
        var page = service.search(search(" DERIN ", category.getId(), author.getId(), 1955, 1, 12));
        assertThat(page.items()).extracting(item -> item.id()).containsExactly(target.getId());
    }

    @Test
    void searchesTitleDescriptionAndBothAuthorNames() {
        Book target = book("Ocean", author, category, 2000, "Deep water");
        for (String term : List.of("ocean", "water", "ada", "lovelace")) {
            assertThat(service.search(search(term, null, null, null, 1, 12)).items())
                    .extracting(item -> item.id()).containsExactly(target.getId());
        }
    }

    @Test
    void decomposedTurkishCapitalISearchMatchesPrecomposedTitle() {
        Book target = book("İnce Memed", author, category, 1955, null);
        var result = service.search(search("I\u0307nce", null, null, null, null, null));
        assertThat(result.items()).extracting(item -> item.id()).containsExactly(target.getId());
    }

    @Test
    void searchIgnoresTurkishDottedAndDotlessICase() {
        Book ince = book("İnce Memed", author("Yaşar", "Kemal"), category, 1955, null);
        Book isik = book("Işık Yolu", author, category, 2000, "ILIK BİR GECE");
        Book cagri = book("ÇAĞRI", author, category, 2000, null);

        for (String term : List.of("ince", "İNCE", "INCE", "ınce", "yaşar", "YAŞAR")) {
            assertThat(service.search(search(term, null, null, null, 1, 12)).items())
                    .as(term).extracting(item -> item.id()).containsExactly(ince.getId());
        }
        for (String term : List.of("ışık", "IŞIK", "işik", "ılık", "bir gece")) {
            assertThat(service.search(search(term, null, null, null, 1, 12)).items())
                    .as(term).extracting(item -> item.id()).containsExactly(isik.getId());
        }
        assertThat(service.search(search("çağrı", null, null, null, 1, 12)).items())
                .extracting(item -> item.id()).containsExactly(cagri.getId());
    }

    @Test
    void treatsLikeWildcardsAsLiteralCharacters() {
        Book percent = book("100%", author, category, 2000, null);
        Book underscore = book("A_B", author, category, 2000, null);
        Book bracket = book("[A]", author, category, 2000, null);
        book("Plain", author, category, 2000, null);
        assertThat(service.search(search("%", null, null, null, 1, 12)).items())
                .extracting(item -> item.id()).containsExactly(percent.getId());
        assertThat(service.search(search("_", null, null, null, 1, 12)).items())
                .extracting(item -> item.id()).containsExactly(underscore.getId());
        assertThat(service.search(search("[", null, null, null, 1, 12)).items())
                .extracting(item -> item.id()).containsExactly(bracket.getId());
    }

    @Test
    void blankSearchMatchesUnfilteredListAndNullDescriptionIsAllowed() {
        Book target = book("Book", author, category, 2000, null);
        assertThat(service.search(search("   ", null, null, null, 1, 12)).items())
                .extracting(item -> item.id()).containsExactly(target.getId());
        assertThat(service.search(search("missing", null, null, null, 1, 12)).items()).isEmpty();
    }

    @Test
    void returnsEmptyPageWithoutClampingAnOutOfRangePage() {
        createBooks(2);
        var page = service.search(search(null, null, null, null, 20, 12));
        assertThat(page.items()).isEmpty();
        assertThat(page.page()).isEqualTo(20);
        assertThat(page.totalElements()).isEqualTo(2);
    }

    @Test
    void rejectsInvalidPaginationAndRelationIdsBeforeQuerying() {
        for (var request : List.of(
                search(null, null, null, null, 0, 12),
                search(null, null, null, null, 1, 0),
                search(null, null, null, null, 1, 101),
                search(null, -1, null, null, 1, 12),
                search(null, null, 0, null, 1, 12),
                search(null, null, null, -1, 1, 12))) {
            assertThatThrownBy(() -> service.search(request)).isInstanceOfSatisfying(ApiException.class,
                    e -> assertThat(e.getStatus().value()).isEqualTo(400));
        }
        assertThat(statistics.getPrepareStatementCount()).isZero();
    }

    @Test
    void detailLoadsItsRelationsOnceAndLimitsRelatedBooksInDatabase() {
        List<Book> all = createBooks(8);
        Book current = all.get(3);
        statistics.clear();
        var detail = service.getById(current.getId());
        assertThat(detail.author().id()).isEqualTo(author.getId());
        assertThat(detail.category().name()).isEqualTo("Bilim");
        List<Integer> expected = all.stream().filter(b -> !b.getId().equals(current.getId()))
                .limit(4).map(Book::getId).toList();
        assertThat(detail.relatedBooks()).extracting(item -> item.id()).containsExactlyElementsOf(expected);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
        assertThat(statistics.getEntityStatistics(Book.class.getName()).getLoadCount()).isEqualTo(5);
    }

    @Test
    void detailPreservesFullDescription() {
        String description = "Açıklama ".repeat(100);
        Book book = book("Kitap", author, category, 2000, description);
        assertThat(service.getById(book.getId()).description()).isEqualTo(description);
    }

    @Test
    void hidesInactiveAndDeletedBooksInDetailsAndRelatedBooks() {
        Book current = book("Current", author, category, 2000, null);
        Book inactive = book("Inactive", author, category, 2000, null);
        inactive.setActive(false);
        books.saveAndFlush(inactive);
        Book deleted = book("Deleted", author, category, 2000, null);
        deleted.setDeleted(true);
        books.saveAndFlush(deleted);
        book("Different author", author("Grace", "Hopper"), category, 2000, null);
        assertThat(service.getById(current.getId()).relatedBooks()).isEmpty();
        for (Integer id : List.of(inactive.getId(), deleted.getId(), Integer.MAX_VALUE)) {
            assertThatThrownBy(() -> service.getById(id)).isInstanceOfSatisfying(ApiException.class,
                    e -> assertThat(e.getStatus().value()).isEqualTo(404));
        }
    }

    @Test
    void relatedQueryFailureDoesNotHideTheMainDetail() {
        Book current = book("Current", author, category, 2000, null);
        doThrow(new DataAccessResourceFailureException("forced related failure")).when(books)
                .findTop4ByAuthorIdAndIdNotAndActiveTrueAndDeletedFalseOrderByIdAsc(author.getId(), current.getId());
        var detail = service.getById(current.getId());
        assertThat(detail.id()).isEqualTo(current.getId());
        assertThat(detail.relatedBooks()).isEmpty();
    }

    @Test
    void controllerBindsDefaultsAndReturnsControlledErrors() throws Exception {
        Book current = book("Current", author, category, 2000, null);
        mvc.perform(get("/api/books")).andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.pageSize").value(12));
        mvc.perform(get("/api/books").param("pageSize", "101")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.pageSize").exists());
        mvc.perform(get("/api/books").param("page", "abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/books/{id}", current.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.author.firstName").value("Ada"));
        mvc.perform(get("/api/books/99999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/books/-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/books/not-a-number")).andExpect(status().isBadRequest());
    }

    private BookSearchRequest search(String text, Integer categoryId, Integer authorId,
                                     Integer year, Integer page, Integer size) {
        return new BookSearchRequest(text, categoryId, authorId, year, page, size);
    }

    private List<Book> createBooks(int count) {
        List<Book> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            result.add(book("Book " + i, author, category, 2000, null));
        }
        return result;
    }

    private Book book(String title, Author author, Category category, int year, String description) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthor(author);
        book.setCategory(category);
        book.setPublishYear(year);
        book.setDescription(description);
        return books.saveAndFlush(book);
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
