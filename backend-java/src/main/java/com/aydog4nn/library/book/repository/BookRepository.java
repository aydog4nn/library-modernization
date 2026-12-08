package com.aydog4nn.library.book.repository;

import com.aydog4nn.library.domain.model.Book;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<Book, Integer> {
    boolean existsByTitleIgnoreCaseAndDeletedFalse(String title);
}
