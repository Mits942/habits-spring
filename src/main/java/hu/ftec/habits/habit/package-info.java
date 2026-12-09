/**
 * Habit modul. Szokások létrehozása, szerkesztése, archiválása.
 * <p>
 * Publikus API: a gyökércsomagban lévő interfészek, DTO recordok és események.
 * A nem publikus osztályok az {@code internal} alcsomagba kerülnek.
 */
@ApplicationModule(
        displayName = "Habit",
        allowedDependencies = { "user", "shared" }
)
package hu.ftec.habits.habit;

import org.springframework.modulith.ApplicationModule;
