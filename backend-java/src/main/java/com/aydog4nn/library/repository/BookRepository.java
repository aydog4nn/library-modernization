package com.aydog4nn.library.repository;

import com.aydog4nn.library.entity.Book;
import com.aydog4nn.library.repository.specification.BookSpecifications;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Integer>, JpaSpecificationExecutor<Book> {
    // Same explicit Turkish-I rule as author/category names; independent of the JVM default locale.
    default boolean existsByTitleIgnoreCaseAndDeletedFalse(String title) {
        return exists(BookSpecifications.nonDeletedWithTitle(title));
    }

    default boolean existsByTitleIgnoreCaseAndDeletedFalseAndIdNot(String title, Integer id) {
        return exists(BookSpecifications.nonDeletedWithTitle(title).and(
                (root, query, builder) -> builder.notEqual(root.get("id"), id)));
    }

    boolean existsByCategoryIdAndActiveTrueAndDeletedFalse(Integer categoryId);

    long countByCategoryIdAndActiveTrueAndDeletedFalse(Integer categoryId);

    boolean existsByAuthorIdAndActiveTrueAndDeletedFalse(Integer authorId);

    long countByAuthorIdAndActiveTrueAndDeletedFalse(Integer authorId);

    @Query("select b.coverImagePath from Book b where b.id = :id and b.active = true and b.deleted = false")
    Optional<String> findVisibleCoverPathById(Integer id);

    @Override
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Book> findAll(Specification<Book> specification, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "category"})
    Optional<Book> findByIdAndActiveTrueAndDeletedFalse(Integer id);

    @EntityGraph(attributePaths = {"author", "category"})
    List<Book> findTop4ByAuthorIdAndIdNotAndActiveTrueAndDeletedFalseOrderByIdAsc(
            Integer authorId, Integer excludedId);
}
