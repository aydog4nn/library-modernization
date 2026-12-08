package com.aydog4nn.library.repository;

import com.aydog4nn.library.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<Book, Integer> {
    boolean existsByTitleIgnoreCaseAndDeletedFalse(String title);
}
