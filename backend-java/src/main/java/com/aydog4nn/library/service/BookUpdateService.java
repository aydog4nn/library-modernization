package com.aydog4nn.library.service;

import com.aydog4nn.library.dto.book.BookListResponse;
import com.aydog4nn.library.dto.book.BookUpdateRequest;
import org.springframework.web.multipart.MultipartFile;

public interface BookUpdateService {
    BookListResponse update(Integer id, BookUpdateRequest request);
    BookListResponse update(Integer id, BookUpdateRequest request, MultipartFile cover);
}
