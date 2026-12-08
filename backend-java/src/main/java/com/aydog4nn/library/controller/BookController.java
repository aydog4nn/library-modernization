package com.aydog4nn.library.controller;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.dto.book.BookListResponse;
import com.aydog4nn.library.dto.book.BookDetailResponse;
import com.aydog4nn.library.dto.book.BookPageResponse;
import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.service.BookCreateService;
import com.aydog4nn.library.service.BookQueryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/books")
public class BookController {
    private final BookCreateService service;
    private final BookQueryService queryService;

    public BookController(BookCreateService service, BookQueryService queryService) {
        this.service = service;
        this.queryService = queryService;
    }

    @GetMapping
    public BookPageResponse search(@ModelAttribute BookSearchRequest request) {
        return queryService.search(request);
    }

    @GetMapping("/{id}")
    public BookDetailResponse details(@PathVariable Integer id) {
        return queryService.getById(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BookListResponse> create(@RequestBody BookCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, null));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BookListResponse> createWithCover(
            @RequestPart("book") BookCreateRequest request,
            @RequestPart(value = "cover", required = false) MultipartFile cover) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, cover));
    }
}
