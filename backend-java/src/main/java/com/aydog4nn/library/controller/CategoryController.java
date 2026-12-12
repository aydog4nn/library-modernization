package com.aydog4nn.library.controller;

import com.aydog4nn.library.dto.category.CategoryCreateRequest;
import com.aydog4nn.library.dto.category.CategoryListResponse;
import com.aydog4nn.library.dto.category.CategoryDetailResponse;
import com.aydog4nn.library.dto.category.CategoryUpdateRequest;
import com.aydog4nn.library.service.CategoryService;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryService service;

    public CategoryController(CategoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<CategoryListResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public CategoryDetailResponse details(@PathVariable Integer id,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "12") Integer pageSize) {
        return service.getById(id, page, pageSize);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CategoryListResponse update(@PathVariable Integer id, @RequestBody CategoryUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CategoryListResponse> create(@RequestBody CategoryCreateRequest request) {
        CategoryListResponse category = service.create(request);
        return ResponseEntity.status(201).body(category);
    }
}
