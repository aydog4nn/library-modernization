package com.aydog4nn.library.repository.specification;

import com.aydog4nn.library.dto.book.BookSearchRequest;
import com.aydog4nn.library.entity.Book;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.Locale;
import java.text.Normalizer;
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

    public static Specification<Book> nonDeletedWithTitle(String title) {
        return (root, query, builder) -> builder.and(
                builder.isFalse(root.get("deleted")),
                builder.equal(TextComparison.folded(builder, root.get("title")),
                        TextComparison.folded(builder, builder.literal(title)))
        );
    }

    // Türkçe I/İ/ı/i harfleri karşılaştırmadan önce tek bir "i" harfine katlanır.
    // Bu harflerin eşleşmesi sabitlenir; bütün Unicode/collation davranışları eşdeğer olmaz.
    private static final String TURKISH_I_VARIANTS = "Iİı";
    private static final String FOLDED_I = "iii";

    private static Predicate textMatches(Root<Book> root, CriteriaBuilder builder, String term) {
        String pattern = "%" + escapeLike(foldForSearch(term)) + "%";
        return builder.or(
                builder.like(foldedColumn(builder, root.get("title")), pattern, '!'),
                builder.like(foldedColumn(builder, root.get("description")), pattern, '!'),
                builder.like(foldedColumn(builder, root.get("author").get("firstName")), pattern, '!'),
                builder.like(foldedColumn(builder, root.get("author").get("lastName")), pattern, '!')
        );
    }

    static String foldForSearch(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFC);
        StringBuilder folded = new StringBuilder(normalized.length());
        normalized.codePoints().forEach(codePoint -> {
            int index = TURKISH_I_VARIANTS.indexOf(codePoint);
            folded.appendCodePoint(index >= 0 ? FOLDED_I.charAt(index) : codePoint);
        });
        return folded.toString().toLowerCase(Locale.ROOT);
    }

    private static Expression<String> foldedColumn(CriteriaBuilder builder, Expression<String> column) {
        return builder.lower(builder.function("translate", String.class, column,
                builder.literal(TURKISH_I_VARIANTS), builder.literal(FOLDED_I)));
    }

    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%")
                .replace("_", "!_").replace("[", "![");
    }
}
