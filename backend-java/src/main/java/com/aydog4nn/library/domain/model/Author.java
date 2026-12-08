package com.aydog4nn.library.domain.model;

import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.Nationalized;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "Authors")
public class Author extends BaseEntity {
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "FirstName", nullable = false, length = Integer.MAX_VALUE)
    private String firstName;
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LastName", nullable = false, length = Integer.MAX_VALUE)
    private String lastName;
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Biography", length = Integer.MAX_VALUE)
    private String biography;
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PhotoPath", length = Integer.MAX_VALUE)
    private String photoPath;
    @OneToMany(mappedBy = "author")
    private List<Book> books = new ArrayList<>();

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getBiography() {
        return biography;
    }

    public void setBiography(String biography) {
        this.biography = biography;
    }

    public String getPhotoPath() {
        return photoPath;
    }

    public void setPhotoPath(String photoPath) {
        this.photoPath = photoPath;
    }

    public List<Book> getBooks() {
        return books;
    }

    public void setBooks(List<Book> books) {
        this.books = books;
    }
}
