package com.aydog4nn.library.repository.specification;

import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.entity.Book;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class BookSpecifications {
    private BookSpecifications() { }

    public static Specification<Book> matching(BookSearchRequest request) {
        return (root, query, builder) -> {
            var conditions = new ArrayList<Predicate>();
            conditions.add(builder.isTrue(root.get("active")));
            conditions.add(builder.isFalse(root.get("deleted")));
            if (request.searchTerm() != null) {
                conditions.add(textMatches(root, builder, request.searchTerm()));
            }
            if (request.categoryId() != null) {
                conditions.add(builder.equal(root.get("category").get("id"), request.categoryId()));
            }
            if (request.authorId() != null) {
                conditions.add(builder.equal(root.get("author").get("id"), request.authorId()));
            }
            if (request.publishYear() != null) {
                conditions.add(builder.equal(root.get("publishYear"), request.publishYear()));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }

    private static Predicate textMatches(Root<Book> root, CriteriaBuilder builder, String term) {
        String pattern = "%" + escapeLike(term.toLowerCase(Locale.ROOT)) + "%";
        return builder.or(
                builder.like(builder.lower(root.get("title")), pattern, '!'),
                builder.like(builder.lower(root.get("description")), pattern, '!'),
                builder.like(builder.lower(root.get("author").get("firstName")), pattern, '!'),
                builder.like(builder.lower(root.get("author").get("lastName")), pattern, '!')
        );
    }

    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%")
                .replace("_", "!_").replace("[", "![");
    }
}
