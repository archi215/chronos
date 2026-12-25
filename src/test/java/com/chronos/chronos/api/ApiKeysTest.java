package com.chronos.chronos.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeysTest {

    @Test
    void generatedKeysAreUniqueAndPrefixed() {
        String a = ApiKeys.generate();
        String b = ApiKeys.generate();
        assertThat(a).startsWith("chr_").isNotEqualTo(b);
        assertThat(a.length()).isGreaterThan(40);
    }

    @Test
    void hashIsDeterministic64CharHex() {
        String h = ApiKeys.sha256Hex("chr_example");
        assertThat(h).hasSize(64).matches("[0-9a-f]+");
        assertThat(ApiKeys.sha256Hex("chr_example")).isEqualTo(h);
        assertThat(ApiKeys.sha256Hex("chr_other")).isNotEqualTo(h);
    }
}