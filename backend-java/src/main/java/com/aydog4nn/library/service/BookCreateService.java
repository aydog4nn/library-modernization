package com.aydog4nn.library.service;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.dto.book.BookListResponse;
import org.springframework.web.multipart.MultipartFile;

public interface BookCreateService {
    BookListResponse create(BookCreateRequest request, MultipartFile coverFile);
}
