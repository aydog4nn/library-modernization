package com.aydog4nn.library.service;

import com.aydog4nn.library.storage.StoredImage;

public interface MediaQueryService {
    StoredImage bookCover(Integer id);
    StoredImage authorPhoto(Integer id);
}
