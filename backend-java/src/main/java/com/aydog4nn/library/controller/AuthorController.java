package com.aydog4nn.library.controller;

import com.aydog4nn.library.dto.author.AuthorDetailResponse;
import com.aydog4nn.library.dto.author.AuthorResponse;
import com.aydog4nn.library.dto.author.AuthorWriteRequest;
import com.aydog4nn.library.service.AuthorService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/authors")
public class AuthorController {
    private final AuthorService service;

    public AuthorController(AuthorService service) {
        this.service = service;
    }

    @GetMapping
    public List<AuthorResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public AuthorDetailResponse details(@PathVariable Integer id,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "12") Integer pageSize) {
        return service.getById(id, page, pageSize);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthorResponse> create(@RequestBody AuthorWriteRequest request) {
        var result = service.create(request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.author());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthorResponse> createWithPhoto(@RequestPart("author") AuthorWriteRequest request,
            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        var result = service.create(request, photo);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.author());
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AuthorResponse update(@PathVariable Integer id, @RequestBody AuthorWriteRequest request) {
        return service.update(id, request);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AuthorResponse updateWithPhoto(@PathVariable Integer id,
            @RequestPart("author") AuthorWriteRequest request,
            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        return service.update(id, request, photo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
