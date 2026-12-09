/**
 * User modul. Felhasználók, profil, hitelesítés.
 * <p>
 * Publikus API: a gyökércsomagban lévő interfészek, DTO recordok és események.
 * A nem publikus osztályok az {@code internal} alcsomagba kerülnek.
 */
@ApplicationModule(
        displayName = "User",
        allowedDependencies = { "shared" }
)
package hu.ftec.habits.user;

import org.springframework.modulith.ApplicationModule;
