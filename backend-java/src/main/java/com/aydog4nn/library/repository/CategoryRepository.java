package com.aydog4nn.library.repository;

import com.aydog4nn.library.entity.Category;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Integer> {
    Optional<Category> findFirstByNameIgnoreCaseAndActiveTrueAndDeletedFalse(String name);
}
