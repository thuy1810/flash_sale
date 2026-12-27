package com.efss;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Automated Modular Monolith DAG & Encapsulation Verification (Section 3.4.3 & Table 3.2).
 * Fails immediately if any cyclic dependency or illegal .internal.* cross-module access is introduced.
 */
class ModulithArchitectureTest {

    @Test
    void verifiesModularMonolithBoundariesAndAcyclicDependencies() {
        ApplicationModules modules = ApplicationModules.of(EfssApplication.class);
        modules.verify();
    }
}
