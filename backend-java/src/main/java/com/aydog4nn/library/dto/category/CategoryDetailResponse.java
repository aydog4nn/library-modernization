package com.aydog4nn.library.dto.category;

import com.aydog4nn.library.dto.book.BookPageResponse;
import java.time.LocalDateTime;

public record CategoryDetailResponse(Integer id, String name, LocalDateTime createDate,
                                     BookPageResponse books) { }
