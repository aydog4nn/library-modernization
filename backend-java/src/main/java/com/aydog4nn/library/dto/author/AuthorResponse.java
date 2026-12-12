package com.aydog4nn.library.dto.author;

import java.time.LocalDateTime;

public record AuthorResponse(Integer id, String firstName, String lastName, String biography,
                             String photoPath, LocalDateTime createDate, long bookCount) { }
