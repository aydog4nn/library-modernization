package com.aydog4nn.library.service;

import com.aydog4nn.library.dto.category.CategoryCreateRequest;
import com.aydog4nn.library.dto.category.CategoryListResponse;
import com.aydog4nn.library.dto.category.CategoryDetailResponse;
import com.aydog4nn.library.dto.category.CategoryUpdateRequest;
import java.util.List;

public interface CategoryService {
    CategoryListResponse create(CategoryCreateRequest request);
    List<CategoryListResponse> list();
    CategoryDetailResponse getById(Integer id, Integer page, Integer pageSize);
    CategoryListResponse update(Integer id, CategoryUpdateRequest request);
    void delete(Integer id);
}
