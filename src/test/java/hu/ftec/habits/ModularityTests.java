package hu.ftec.habits;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Ellenőrzi a modulhatárokat: nincs körkörös függőség, senki nem hivatkozik
 * más modul {@code internal} csomagjára, és minden modul csak az
 * {@code allowedDependencies} listájában szereplő modulokat használja.
 */
class ModularityTests {

    static final ApplicationModules modules = ApplicationModules.of(HabitsApplication.class);

    @Test
    void verifiesModularStructure() {
        modules.verify();
    }

}
