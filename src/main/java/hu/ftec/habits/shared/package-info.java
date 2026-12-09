/**
 * Közös elemek: CurrentUser, Clock, hibakezelés (ProblemDetail), közös kivételek.
 * <p>
 * Nyitott (OPEN) modul: minden alcsomagja elérhető a többi modulból.
 * Üzleti logika nem kerülhet ide, és ez a modul nem függhet egyik másiktól sem.
 */
@ApplicationModule(
        displayName = "Shared",
        type = ApplicationModule.Type.OPEN,
        allowedDependencies = {}
)
package hu.ftec.habits.shared;

import org.springframework.modulith.ApplicationModule;
