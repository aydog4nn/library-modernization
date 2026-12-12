package com.aydog4nn.library.repository.specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

final class TextComparison {
    private TextComparison() { }

    static Expression<String> folded(CriteriaBuilder builder, Expression<String> value) {
        return builder.lower(builder.function("translate", String.class, value,
                builder.literal("Iİı"), builder.literal("iii")));
    }
}
