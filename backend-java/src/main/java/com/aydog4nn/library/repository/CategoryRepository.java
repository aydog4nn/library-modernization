package com.aydog4nn.library.repository;

import com.aydog4nn.library.entity.Category;
import com.aydog4nn.library.dto.category.CategoryListResponse;
import com.aydog4nn.library.repository.specification.CategorySpecifications;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Sort;

public interface CategoryRepository extends JpaRepository<Category, Integer>, JpaSpecificationExecutor<Category> {
    default Optional<Category> findFirstVisibleByName(String name) {
        return findBy(CategorySpecifications.visibleWithName(name),
                query -> query.sortBy(Sort.by("id")).first());
    }

    Optional<Category> findByIdAndActiveTrueAndDeletedFalse(Integer id);

    default boolean existsVisibleByNameExcludingId(String name, Integer id) {
        return exists(CategorySpecifications.visibleWithName(name).and(
                (root, query, builder) -> builder.notEqual(root.get("id"), id)));
    }

    @Query("""
            select new com.aydog4nn.library.dto.category.CategoryListResponse(
                c.id, c.name, c.createDate, count(b))
            from Category c
            left join c.books b on b.active = true and b.deleted = false
            where c.active = true and c.deleted = false
            group by c.id, c.name, c.createDate
            order by lower(c.name), c.id
            """)
    List<CategoryListResponse> findVisibleSummaries();
}
