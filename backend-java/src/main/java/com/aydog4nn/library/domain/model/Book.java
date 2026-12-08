package com.aydog4nn.library.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Nationalized;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "Books")
public class Book extends BaseEntity {
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Title", nullable = false, length = Integer.MAX_VALUE)
    private String title;
    @Column(name = "PublishYear", nullable = false)
    private int publishYear;
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Description", length = Integer.MAX_VALUE)
    private String description;
    @Nationalized
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "CoverImagePath", length = Integer.MAX_VALUE)
    private String coverImagePath;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CategoryId", nullable = false)
    private Category category;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "AuthorId", nullable = false)
    private Author author;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getPublishYear() {
        return publishYear;
    }

    public void setPublishYear(int publishYear) {
        this.publishYear = publishYear;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCoverImagePath() {
        return coverImagePath;
    }

    public void setCoverImagePath(String coverImagePath) {
        this.coverImagePath = coverImagePath;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Author getAuthor() {
        return author;
    }

    public void setAuthor(Author author) {
        this.author = author;
    }
}
