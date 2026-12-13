package com.aydog4nn.library.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LibraryTimeConfiguration {
    @Bean
    Clock libraryClock(@Value("${library.time-zone:Europe/Istanbul}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }
}
