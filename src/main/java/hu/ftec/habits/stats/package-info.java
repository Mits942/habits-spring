/**
 * Stats modul. Sorozatok (streak), riportok, statisztikák.
 * <p>
 * Publikus API: a gyökércsomagban lévő interfészek, DTO recordok és események.
 * A nem publikus osztályok az {@code internal} alcsomagba kerülnek.
 */
@ApplicationModule(
        displayName = "Stats",
        allowedDependencies = { "habit", "tracking", "shared" }
)
package hu.ftec.habits.stats;

import org.springframework.modulith.ApplicationModule;
