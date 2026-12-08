package com.aydog4nn.library.book.mapper;

import com.aydog4nn.library.book.dto.BookListResponse;
import com.aydog4nn.library.domain.model.Book;

public final class BookMapper {
    private BookMapper() {
    }

    public static BookListResponse toListResponse(Book book) {
        String description = book.getDescription();
        String shortDescription = description != null && description.length() > 500
                ? description.substring(0, 500) + "..."
                : description;

        return new BookListResponse(
                book.getId(),
                book.getTitle(),
                book.getPublishYear(),
                shortDescription,
                book.getCoverImagePath(),
                book.getCategory().getName(),
                book.getAuthor().getFirstName() + " " + book.getAuthor().getLastName(),
                book.getAuthor().getId(),
                book.getCreateDate()
        );
    }
}
