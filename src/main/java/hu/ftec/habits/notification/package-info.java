/**
 * Notification modul. E-mail értesítések és emlékeztetők.
 * <p>
 * Publikus API: a gyökércsomagban lévő interfészek, DTO recordok és események.
 * A nem publikus osztályok az {@code internal} alcsomagba kerülnek.
 */
@ApplicationModule(
        displayName = "Notification",
        allowedDependencies = { "user", "stats", "shared" }
)
package hu.ftec.habits.notification;

import org.springframework.modulith.ApplicationModule;
