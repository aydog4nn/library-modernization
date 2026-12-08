package com.aydog4nn.library.book.storage;

/** Constructed only after content and size checks. */
public final class ValidatedCover {
    final byte[] bytes;
    final String extension;

    ValidatedCover(byte[] bytes, String extension) {
        this.bytes = bytes;
        this.extension = extension;
    }
}
