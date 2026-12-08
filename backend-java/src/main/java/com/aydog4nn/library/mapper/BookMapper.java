package com.aydog4nn.library.mapper;

import com.aydog4nn.library.dto.book.BookListResponse;
import com.aydog4nn.library.dto.book.BookDetailResponse;
import com.aydog4nn.library.entity.Book;
import java.util.List;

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

    public static BookDetailResponse toDetailResponse(Book book, List<BookListResponse> relatedBooks) {
        return new BookDetailResponse(
                book.getId(), book.getTitle(), book.getPublishYear(), book.getDescription(),
                book.getCoverImagePath(), book.getCreateDate(),
                new BookDetailResponse.AuthorSummary(book.getAuthor().getId(),
                        book.getAuthor().getFirstName(), book.getAuthor().getLastName()),
                new BookDetailResponse.CategorySummary(book.getCategory().getId(), book.getCategory().getName()),
                relatedBooks
        );
    }
}
