package com.aydog4nn.library.controller.web;

import com.aydog4nn.library.dto.book.BookPageResponse;
import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.service.AuthorService;
import com.aydog4nn.library.service.BookQueryService;
import com.aydog4nn.library.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/** HTML ekranları mevcut servis sözleşmelerini kullanır; iş kuralları burada tekrarlanmaz. */
@Controller
public class LibraryPageController {
    private final BookQueryService books;
    private final AuthorService authors;
    private final CategoryService categories;

    public LibraryPageController(BookQueryService books, AuthorService authors, CategoryService categories) {
        this.books = books;
        this.authors = authors;
        this.categories = categories;
    }

    @GetMapping({"/", "/books"})
    String catalog(@Valid BookSearchRequest search, Model model) {
        var result = books.search(search);
        model.addAttribute("search", search);
        model.addAttribute("books", result);
        model.addAttribute("authors", authors.list());
        model.addAttribute("categories", categories.list());
        model.addAttribute("section", "books");
        var links = UriComponentsBuilder.fromPath("/books");
        if (search.searchTerm() != null) links.queryParam("searchTerm", search.searchTerm());
        if (search.categoryId() != null) links.queryParam("categoryId", search.categoryId());
        if (search.authorId() != null) links.queryParam("authorId", search.authorId());
        if (search.publishYear() != null) links.queryParam("publishYear", search.publishYear());
        links.queryParam("pageSize", search.pageSize());
        addPagination(model, result, links);
        return "library/catalog";
    }

    @GetMapping("/books/{id}")
    String book(@PathVariable Integer id, Model model) {
        model.addAttribute("book", books.getById(id));
        model.addAttribute("section", "books");
        return "library/book";
    }

    @GetMapping("/authors")
    String authors(Model model) {
        model.addAttribute("authors", authors.list());
        model.addAttribute("section", "authors");
        return "library/authors";
    }

    @GetMapping("/authors/{id}")
    String author(@PathVariable Integer id, @RequestParam(defaultValue = "1") Integer page, Model model) {
        var author = authors.getById(id, page, 12);
        model.addAttribute("author", author);
        model.addAttribute("books", author.books());
        model.addAttribute("section", "authors");
        addPagination(model, author.books(), UriComponentsBuilder.fromPath("/authors/" + id));
        return "library/author";
    }

    @GetMapping("/categories")
    String categories(Model model) {
        model.addAttribute("categories", categories.list());
        model.addAttribute("section", "categories");
        return "library/categories";
    }

    @GetMapping("/categories/{id}")
    String category(@PathVariable Integer id, @RequestParam(defaultValue = "1") Integer page, Model model) {
        var category = categories.getById(id, page, 12);
        model.addAttribute("category", category);
        model.addAttribute("books", category.books());
        model.addAttribute("section", "categories");
        addPagination(model, category.books(), UriComponentsBuilder.fromPath("/categories/" + id));
        return "library/category";
    }

    private void addPagination(Model model, BookPageResponse result, UriComponentsBuilder links) {
        if (result.page() > 1) {
            model.addAttribute("previousUrl", links.cloneBuilder().queryParam("page", result.page() - 1)
                    .build().encode().toUriString());
        }
        if (result.page() < result.totalPages()) {
            model.addAttribute("nextUrl", links.cloneBuilder().queryParam("page", result.page() + 1)
                    .build().encode().toUriString());
        }
    }
}
