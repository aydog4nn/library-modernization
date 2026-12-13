package com.aydog4nn.library.controller;

import com.aydog4nn.library.service.MediaQueryService;
import com.aydog4nn.library.storage.StoredImage;
import org.springframework.http.CacheControl;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MediaController {
    private final MediaQueryService service;

    public MediaController(MediaQueryService service) {
        this.service = service;
    }

    @GetMapping("/books/{id}/cover")
    public ResponseEntity<byte[]> bookCover(@PathVariable Integer id) {
        return imageResponse(service.bookCover(id));
    }

    @GetMapping("/authors/{id}/photo")
    public ResponseEntity<byte[]> authorPhoto(@PathVariable Integer id) {
        return imageResponse(service.authorPhoto(id));
    }

    private String contentTag(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 algoritması kullanılamıyor", failure);
        }
    }

    private ResponseEntity<byte[]> imageResponse(StoredImage image) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.mediaType()))
                .contentLength(image.content().length)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(contentTag(image.content()))
                .header("X-Content-Type-Options", "nosniff")
                .body(image.content());
    }
}
