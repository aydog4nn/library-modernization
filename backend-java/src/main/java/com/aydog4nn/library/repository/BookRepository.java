package com.aydog4nn.library.repository;

import com.aydog4nn.library.entity.Book;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface BookRepository extends JpaRepository<Book, Integer>, JpaSpecificationExecutor<Book> {
    boolean existsByTitleIgnoreCaseAndDeletedFalse(String title);

    boolean existsByTitleIgnoreCaseAndDeletedFalseAndIdNot(String title, Integer id);

    @Override
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Book> findAll(Specification<Book> specification, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "category"})
    Optional<Book> findByIdAndActiveTrueAndDeletedFalse(Integer id);

    @EntityGraph(attributePaths = {"author", "category"})
    List<Book> findTop4ByAuthorIdAndIdNotAndActiveTrueAndDeletedFalseOrderByIdAsc(
            Integer authorId, Integer excludedId);
}
