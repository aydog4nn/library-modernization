package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.service.BookDeleteService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookDeleteServiceImpl implements BookDeleteService {
    private final BookRepository books;

    public BookDeleteServiceImpl(BookRepository books) {
        this.books = books;
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        Book book = findDeletableBook(id);
        book.setDeleted(true);
        book.setActive(false);
    }

    private Book findDeletableBook(Integer id) {
        if (id == null || id < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kitap kimliği pozitif olmalı.");
        }
        return books.findByIdAndActiveTrueAndDeletedFalse(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Kitap bulunamadı."));
    }
}
