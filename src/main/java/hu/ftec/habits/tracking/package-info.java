/**
 * Tracking modul. Napi teljesítések (bejegyzések) rögzítése.
 * <p>
 * Publikus API: a gyökércsomagban lévő interfészek, DTO recordok és események.
 * A nem publikus osztályok az {@code internal} alcsomagba kerülnek.
 */
@ApplicationModule(
        displayName = "Tracking",
        allowedDependencies = { "habit", "user", "shared" }
)
package hu.ftec.habits.tracking;

import org.springframework.modulith.ApplicationModule;
