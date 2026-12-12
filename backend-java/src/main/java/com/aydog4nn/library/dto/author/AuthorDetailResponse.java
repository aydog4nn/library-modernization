package com.aydog4nn.library.dto.author;

import com.aydog4nn.library.dto.book.BookPageResponse;
import java.time.LocalDateTime;

public record AuthorDetailResponse(Integer id, String firstName, String lastName, String biography,
                                   String photoPath, LocalDateTime createDate, BookPageResponse books) { }
