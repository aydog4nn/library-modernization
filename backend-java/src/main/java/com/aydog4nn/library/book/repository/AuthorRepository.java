package com.aydog4nn.library.book.repository;

import com.aydog4nn.library.domain.model.Author;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthorRepository extends JpaRepository<Author, Integer> {
    Optional<Author> findFirstByFirstNameIgnoreCaseAndLastNameIgnoreCaseAndActiveTrueAndDeletedFalse(
            String firstName, String lastName);
}
