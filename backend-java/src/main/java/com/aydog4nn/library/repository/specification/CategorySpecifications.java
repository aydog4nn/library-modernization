package com.aydog4nn.library.repository.specification;

import com.aydog4nn.library.entity.Category;
import org.springframework.data.jpa.domain.Specification;

public final class CategorySpecifications {
    private CategorySpecifications() { }

    public static Specification<Category> visibleWithName(String name) {
        return (root, query, builder) -> builder.and(
                builder.isTrue(root.get("active")),
                builder.isFalse(root.get("deleted")),
                builder.equal(TextComparison.folded(builder, root.get("name")),
                        TextComparison.folded(builder, builder.literal(name)))
        );
    }

}
