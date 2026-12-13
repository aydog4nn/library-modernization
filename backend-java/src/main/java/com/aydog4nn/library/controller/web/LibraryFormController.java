package com.aydog4nn.library.controller.web;

import com.aydog4nn.library.service.AuthorService;
import com.aydog4nn.library.service.BookQueryService;
import com.aydog4nn.library.service.CategoryService;
import java.time.Year;
import java.time.Clock;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Yalnızca formun başlangıç verisini hazırlar. Yazma işlemleri mevcut REST API'lerine gider. */
@Controller
public class LibraryFormController {
    private final BookQueryService books;
    private final AuthorService authors;
    private final CategoryService categories;
    private final Clock clock;

    public LibraryFormController(BookQueryService books, AuthorService authors, CategoryService categories, Clock clock) {
        this.books = books;
        this.authors = authors;
        this.categories = categories;
        this.clock = clock;
    }

    @GetMapping("/books/new")
    String newBook(Model model) {
        prepareBook(model);
        return "library/book-form";
    }

    @GetMapping("/books/{id}/edit")
    String editBook(@PathVariable Integer id, Model model) {
        prepareBook(model);
        model.addAttribute("book", books.getById(id));
        return "library/book-form";
    }

    @GetMapping("/authors/new")
    String newAuthor(Model model) {
        model.addAttribute("section", "authors");
        return "library/author-form";
    }

    @GetMapping("/authors/{id}/edit")
    String editAuthor(@PathVariable Integer id, Model model) {
        model.addAttribute("section", "authors");
        model.addAttribute("author", authors.getById(id, 1, 12));
        return "library/author-form";
    }

    @GetMapping("/categories/new")
    String newCategory(Model model) {
        model.addAttribute("section", "categories");
        return "library/category-form";
    }

    @GetMapping("/categories/{id}/edit")
    String editCategory(@PathVariable Integer id, Model model) {
        model.addAttribute("section", "categories");
        model.addAttribute("category", categories.getById(id, 1, 12));
        return "library/category-form";
    }

    private void prepareBook(Model model) {
        model.addAttribute("section", "books");
        model.addAttribute("authors", authors.list());
        model.addAttribute("categories", categories.list());
        model.addAttribute("currentYear", Year.now(clock).getValue());
    }
}
