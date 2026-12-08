package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.dto.book.BookDetailResponse;
import com.aydog4nn.library.dto.book.BookListResponse;
import com.aydog4nn.library.dto.book.BookPageResponse;
import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.mapper.BookMapper;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.repository.specification.BookSpecifications;
import com.aydog4nn.library.service.BookQueryService;
import jakarta.validation.Validator;
import java.util.LinkedHashMap;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class BookQueryServiceImpl implements BookQueryService {
    private static final Logger log = LoggerFactory.getLogger(BookQueryServiceImpl.class);
    private final BookRepository books;
    private final Validator validator;

    public BookQueryServiceImpl(BookRepository books, Validator validator) {
        this.books = books;
        this.validator = validator;
    }

    @Override
    public BookPageResponse search(BookSearchRequest request) {
        validateSearch(request);
        var pageable = PageRequest.of(request.page() - 1, request.pageSize(), Sort.by("id").ascending());
        var page = books.findAll(BookSpecifications.matching(request), pageable);
        return new BookPageResponse(page.getContent().stream().map(BookMapper::toListResponse).toList(),
                page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public BookDetailResponse getById(Integer id) {
        Book book = findVisibleBook(id);
        List<BookListResponse> relatedBooks = findRelatedBooks(book);
        return BookMapper.toDetailResponse(book, relatedBooks);
    }

    private void validateSearch(BookSearchRequest request) {
        var errors = new LinkedHashMap<String, String>();
        validator.validate(request).forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage()));
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Arama parametrelerini kontrol edin.", errors);
        }
    }

    private Book findVisibleBook(Integer id) {
        if (id == null || id < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kitap kimliği pozitif olmalı.");
        }
        return books.findByIdAndActiveTrueAndDeletedFalse(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Kitap bulunamadı."));
    }

    private List<BookListResponse> findRelatedBooks(Book book) {
        try {
            return books.findTop4ByAuthorIdAndIdNotAndActiveTrueAndDeletedFalseOrderByIdAsc(
                    book.getAuthor().getId(), book.getId()).stream().map(BookMapper::toListResponse).toList();
        } catch (DataAccessException exception) {
            log.warn("İlişkili kitaplar yüklenemedi; ana detay gösterilmeye devam ediyor. bookId={}", book.getId(), exception);
            return List.of();
        }
    }
}
