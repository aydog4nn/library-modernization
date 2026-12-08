package com.aydog4nn.library.domain.model;

import java.util.ArrayList;
import java.util.List;

public class Category extends BaseEntity {
    private String name;
    private List<Book> books = new ArrayList<>();

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<Book> getBooks() {
        return books;
    }

    public void setBooks(List<Book> books) {
        this.books = books;
    }
}
