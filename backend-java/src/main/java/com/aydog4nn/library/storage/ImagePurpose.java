package com.aydog4nn.library.storage;

/** Aynı görsel doğrulaması farklı alanlara metin değiştirme hilesi olmadan uygulanır. */
enum ImagePurpose {
    COVER("cover", "Kapak dosyası", "Kapak dosyasını kontrol edin."),
    AUTHOR_PHOTO("photo", "Fotoğraf dosyası", "Yazar fotoğrafını kontrol edin.");

    final String field;
    final String label;
    final String summary;

    ImagePurpose(String field, String label, String summary) {
        this.field = field;
        this.label = label;
        this.summary = summary;
    }
}
