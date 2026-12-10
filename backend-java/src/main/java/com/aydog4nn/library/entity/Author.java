package com.aydog4nn.library.entity;

import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "authors")
public class Author extends BaseEntity {
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "first_name", nullable = false, length = Integer.MAX_VALUE)
    private String firstName;
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "last_name", nullable = false, length = Integer.MAX_VALUE)
    private String lastName;
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "biography", length = Integer.MAX_VALUE)
    private String biography;
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "photo_path", length = Integer.MAX_VALUE)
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
