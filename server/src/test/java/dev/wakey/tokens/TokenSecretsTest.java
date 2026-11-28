package dev.wakey.tokens;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenSecretsTest {

    private static final String SHA256_OF_ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void theHashIsTheLowercaseHexSha256OfTheSecret() {
        // when
        String hash = TokenSecrets.hash("abc");

        // then
        assertThat(hash).isEqualTo(SHA256_OF_ABC);
    }
}
