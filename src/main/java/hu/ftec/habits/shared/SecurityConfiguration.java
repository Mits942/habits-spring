package hu.ftec.habits.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * IDEIGLENES biztonsági beállítás a Spring Security bevezetéséig (4. fázis, 24. lépés).
 * <p>
 * Minden oldal belépéshez kötött. A felhasználó egyelőre a Spring Boot alapértelmezett {@code user}
 * felhasználója (a jelszót induláskor a log írja ki, vagy {@code spring.security.user.password}-del adható meg).
 * <ul>
 *     <li>Felület: form login, sikeres belépés után a Szokások oldalra visz.</li>
 *     <li>REST ({@code /api/**}): HTTP Basic, CSRF nélkül, hogy curl-lel / Postmannel is hívható legyen.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/js/**", "/actuator/health").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.defaultSuccessUrl("/habits"))
                .httpBasic(Customizer.withDefaults())
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"));
        return http.build();
    }
}
