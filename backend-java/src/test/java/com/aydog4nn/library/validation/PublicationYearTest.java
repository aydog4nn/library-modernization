package com.aydog4nn.library.validation;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.dto.book.BookUpdateRequest;
import com.aydog4nn.library.exception.ApiException;
import jakarta.validation.Validation;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicationYearTest {
    @Test
    void createAndUpdateUseBusinessCalendarAtNewYear() {
        // UTC hâlâ 2026 iken İstanbul'da 2027: OS saat dilimi değişse de kural tutarlı.
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T21:30:00Z"), ZoneId.of("Europe/Istanbul"));
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var create = new BookCreateValidator(factory.getValidator(), clock);
            var update = new BookUpdateValidator(factory.getValidator(), clock);
            assertThatCode(() -> create.validate(new BookCreateRequest("Kitap", 2027, 1, 1, null, null, null, null)))
                    .doesNotThrowAnyException();
            assertThatCode(() -> update.validate(new BookUpdateRequest("Kitap", 2027, 1, 1, null)))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> update.validate(new BookUpdateRequest("Kitap", 2028, 1, 1, null)))
                    .isInstanceOf(ApiException.class);
        }
    }
}
