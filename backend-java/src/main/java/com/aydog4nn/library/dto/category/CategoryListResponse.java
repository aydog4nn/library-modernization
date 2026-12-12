package com.aydog4nn.library.dto.category;

import java.time.LocalDateTime;

public record CategoryListResponse(Integer id, String name, LocalDateTime createDate, long bookCount) { }
