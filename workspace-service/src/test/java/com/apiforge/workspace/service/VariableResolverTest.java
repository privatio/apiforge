package com.apiforge.workspace.service;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariableResolverTest {

    @Test
    void replacesKnownVariables() {
        Set<String> unresolved = new TreeSet<>();
        String out = VariableResolver.resolve("{{baseUrl}}/users/{{ id }}",
                Map.of("baseUrl", "http://sandbox", "id", "42"), unresolved);
        assertEquals("http://sandbox/users/42", out);
        assertTrue(unresolved.isEmpty());
    }

    @Test
    void reportsUnknownVariablesAndLeavesThemUntouched() {
        Set<String> unresolved = new TreeSet<>();
        String out = VariableResolver.resolve("{{baseUrl}}/{{token}}", Map.of("baseUrl", "http://x"), unresolved);
        assertEquals("http://x/{{token}}", out);
        assertEquals(Set.of("token"), unresolved);
    }

    @Test
    void valuesWithSpecialRegexCharactersAreInsertedLiterally() {
        Set<String> unresolved = new TreeSet<>();
        String out = VariableResolver.resolve("pwd={{p}}", Map.of("p", "a$1\\b"), unresolved);
        assertEquals("pwd=a$1\\b", out);
    }

    @Test
    void nullAndEmptyAreReturnedAsIs() {
        Set<String> unresolved = new TreeSet<>();
        assertEquals(null, VariableResolver.resolve(null, Map.of(), unresolved));
        assertEquals("", VariableResolver.resolve("", Map.of(), unresolved));
    }
}
