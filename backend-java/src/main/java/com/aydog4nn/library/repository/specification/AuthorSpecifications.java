package com.aydog4nn.library.repository.specification;

import com.aydog4nn.library.entity.Author;
import org.springframework.data.jpa.domain.Specification;

public final class AuthorSpecifications {
    private AuthorSpecifications() { }

    public static Specification<Author> visibleWithName(String firstName, String lastName) {
        return (root, query, builder) -> builder.and(
                builder.isTrue(root.get("active")),
                builder.isFalse(root.get("deleted")),
                builder.equal(TextComparison.folded(builder, root.get("firstName")),
                        TextComparison.folded(builder, builder.literal(firstName))),
                builder.equal(TextComparison.folded(builder, root.get("lastName")),
                        TextComparison.folded(builder, builder.literal(lastName)))
        );
    }
}
