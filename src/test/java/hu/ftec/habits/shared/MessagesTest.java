package hu.ftec.habits.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

/**
 * Az üzenetfájlok: a magyar ({@code messages_hu.properties}) és az angol alapértelmezés
 * ({@code messages.properties}) ugyanazokat a kulcsokat tartalmazza, és a nyelv szerint a jó szöveg jön.
 */
class MessagesTest {

    @Test
    void hungarianAndDefaultBundlesHaveSameKeys() throws IOException {
        Properties english = load("messages.properties");
        Properties hungarian = load("messages_hu.properties");

        assertThat(english).isNotEmpty();
        assertThat(hungarian.stringPropertyNames()).isEqualTo(english.stringPropertyNames());
    }

    @Test
    void hungarianLocaleGetsHungarianText() {
        assertThat(messageSource().getMessage("habit.name.notBlank", null, Locale.of("hu")))
                .isEqualTo("A név megadása kötelező.");
    }

    @Test
    void otherLocaleFallsBackToEnglishDefault() {
        assertThat(messageSource().getMessage("habit.name.notBlank", null, Locale.GERMAN))
                .isEqualTo("Name is required.");
    }

    /** Ugyanúgy állítva, mint a Spring Boot-é (UTF-8, rendszer-locale-ra nincs visszaesés). */
    private static ResourceBundleMessageSource messageSource() {
        var messageSource = new ResourceBundleMessageSource();
        messageSource.setBasename("messages");
        messageSource.setDefaultEncoding(StandardCharsets.UTF_8.name());
        messageSource.setFallbackToSystemLocale(false);
        return messageSource;
    }

    private static Properties load(String name) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = MessagesTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as(name).isNotNull();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
