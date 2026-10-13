package com.example.authservice.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdminRolesTest {

    @Test
    void parsesTrimsAndLowercasesAndIgnoresBlanks() {
        AdminRoles r = new AdminRoles(" Boss@Example.com , ,second@example.com,");
        assertEquals(2, r.bootstrapEmails().size());
        assertTrue(r.isBootstrapAdmin("boss@example.com"));
        assertTrue(r.isBootstrapAdmin("  SECOND@example.com "));
        assertFalse(r.isBootstrapAdmin("someone@example.com"));
        assertFalse(r.isBootstrapAdmin(null));
    }

    @Test
    void emptyConfigMeansNoOneIsBootstrapped() {
        assertTrue(new AdminRoles("").bootstrapEmails().isEmpty());
        assertTrue(new AdminRoles(null).bootstrapEmails().isEmpty());
    }
}
