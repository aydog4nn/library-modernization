package com.aydog4nn.library.service.impl;

import com.aydog4nn.library.dto.category.CategoryCreateRequest;
import com.aydog4nn.library.dto.category.CategoryListResponse;
import com.aydog4nn.library.dto.category.CategoryDetailResponse;
import com.aydog4nn.library.dto.category.CategoryUpdateRequest;
import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.exception.ApiException;
import com.aydog4nn.library.repository.CategoryRepository;
import com.aydog4nn.library.repository.BookRepository;
import com.aydog4nn.library.service.CategoryService;
import com.aydog4nn.library.service.BookQueryService;
import jakarta.validation.Validator;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepository categories;
    private final Validator validator;
    private final BookRepository books;
    private final BookQueryService bookQueries;

    public CategoryServiceImpl(CategoryRepository categories, Validator validator,
                               BookRepository books, BookQueryService bookQueries) {
        this.categories = categories;
        this.validator = validator;
        this.books = books;
        this.bookQueries = bookQueries;
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CategoryListResponse create(CategoryCreateRequest request) {
        var normalized = new CategoryCreateRequest(stripName(request.name()));
        validateFields(normalized);
        String name = normalized.name();
        rejectDuplicateName(name, null);
        Category category = new Category();
        category.setName(name);
        Category saved = categories.saveAndFlush(category);
        return new CategoryListResponse(saved.getId(), saved.getName(), saved.getCreateDate(), 0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryListResponse> list() {
        return categories.findVisibleSummaries();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryDetailResponse getById(Integer id, Integer page, Integer pageSize) {
        Category category = findVisibleCategory(id);
        var bookPage = bookQueries.search(new BookSearchRequest(null, id, null, null, page, pageSize));
        return new CategoryDetailResponse(category.getId(), category.getName(), category.getCreateDate(), bookPage);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CategoryListResponse update(Integer id, CategoryUpdateRequest request) {
        var normalized = new CategoryUpdateRequest(stripName(request.name()));
        validateFields(normalized);
        Category category = findVisibleCategory(id);
        rejectDuplicateName(normalized.name(), id);
        category.setName(normalized.name());
        return new CategoryListResponse(category.getId(), category.getName(), category.getCreateDate(),
                books.countByCategoryIdAndActiveTrueAndDeletedFalse(id));
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void delete(Integer id) {
        Category category = findVisibleCategory(id);
        if (books.existsByCategoryIdAndActiveTrueAndDeletedFalse(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Aktif kitabı bulunan kategori silinemez.");
        }
        category.setDeleted(true);
        category.setActive(false);
    }

    private Category findVisibleCategory(Integer id) {
        if (id == null || id < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kategori kimliği pozitif olmalı.");
        }
        return categories.findByIdAndActiveTrueAndDeletedFalse(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Kategori bulunamadı."));
    }

    private String stripName(String name) {
        return name == null ? null : name.strip();
    }

    private void validateFields(Object request) {
        var errors = new LinkedHashMap<String, String>();
        validator.validate(request).forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage()));
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kategori adını kontrol edin.", errors);
        }
    }

    private void rejectDuplicateName(String name, Integer excludedId) {
        boolean duplicate = excludedId == null
                ? categories.findFirstVisibleByName(name).isPresent()
                : categories.existsVisibleByNameExcludingId(name, excludedId);
        if (duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "Bu isimde aktif bir kategori zaten var.");
        }
    }
}
