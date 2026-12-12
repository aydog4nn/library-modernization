package com.aydog4nn.library.repository;

import com.aydog4nn.library.entity.Author;
import com.aydog4nn.library.dto.author.AuthorResponse;
import com.aydog4nn.library.repository.specification.AuthorSpecifications;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Sort;

public interface AuthorRepository extends JpaRepository<Author, Integer>, JpaSpecificationExecutor<Author> {
    default Optional<Author> findFirstVisibleByName(String firstName, String lastName) {
        return findBy(AuthorSpecifications.visibleWithName(firstName, lastName),
                query -> query.sortBy(Sort.by("id")).first());
    }

    Optional<Author> findByIdAndActiveTrueAndDeletedFalse(Integer id);

    @Query("select a.photoPath from Author a where a.id = :id and a.active = true and a.deleted = false")
    Optional<String> findVisiblePhotoPathById(Integer id);

    @Query("""
            select new com.aydog4nn.library.dto.author.AuthorResponse(
                a.id, a.firstName, a.lastName, a.biography, a.photoPath, a.createDate, count(b))
            from Author a
            left join a.books b on b.active = true and b.deleted = false
            where a.active = true and a.deleted = false
            group by a.id, a.firstName, a.lastName, a.biography, a.photoPath, a.createDate
            order by lower(a.firstName), lower(a.lastName), a.id
            """)
    List<AuthorResponse> findVisibleSummaries();
}
