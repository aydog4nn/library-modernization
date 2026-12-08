package com.aydog4nn.library.book.repository;

import com.aydog4nn.library.domain.model.Category;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Integer> {
    Optional<Category> findFirstByNameIgnoreCaseAndActiveTrueAndDeletedFalse(String name);
}
