package hu.ftec.habits.shared;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Az alkalmazás egyetlen időforrása. Az aktuális időt mindig ebből a {@link Clock}-ból kérjük,
 * a tesztekben pedig {@code Clock.fixed(...)} kerül a helyére.
 * <p>
 * UTC-ben fut; a „ma” a felhasználó időzónája szerint számolandó: {@code LocalDate.now(clock.withZone(zone))}.
 */
@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
