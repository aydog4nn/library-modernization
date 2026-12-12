package com.aydog4nn.library.service;

import com.aydog4nn.library.dto.author.AuthorCreateResult;
import com.aydog4nn.library.dto.author.AuthorDetailResponse;
import com.aydog4nn.library.dto.author.AuthorResponse;
import com.aydog4nn.library.dto.author.AuthorWriteRequest;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface AuthorService {
    AuthorCreateResult create(AuthorWriteRequest request);
    AuthorCreateResult create(AuthorWriteRequest request, MultipartFile photo);
    List<AuthorResponse> list();
    AuthorDetailResponse getById(Integer id, Integer page, Integer pageSize);
    AuthorResponse update(Integer id, AuthorWriteRequest request);
    AuthorResponse update(Integer id, AuthorWriteRequest request, MultipartFile photo);
    void delete(Integer id);
}
