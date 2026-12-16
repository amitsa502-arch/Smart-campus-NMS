package edu.campus.nms.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CredentialEncryptionServiceTest {

    private final CredentialEncryptionService encryptionService =
            new CredentialEncryptionService("0123456789ABCDEF0123456789ABCDEF");

    @Test
    void encryptAndDecryptRoundTripProducesOriginalSecretWithUniqueIv() {
        String secret = "campus-snmp-v3-priv-pass";

        String encryptedOne = encryptionService.encrypt(secret);
        String encryptedTwo = encryptionService.encrypt(secret);

        assertThat(encryptedOne).isNotBlank().isNotEqualTo(secret);
        assertThat(encryptedTwo).isNotBlank().isNotEqualTo(encryptedOne);
        assertThat(encryptionService.decrypt(encryptedOne)).isEqualTo(secret);
        assertThat(encryptionService.decrypt(encryptedTwo)).isEqualTo(secret);
        assertThat(CredentialEncryptionService.maskConfigured(encryptedOne)).isEqualTo("********");
    }

    @Test
    void blankSecretsReturnNull() {
        assertThat(encryptionService.encrypt("")).isNull();
        assertThat(encryptionService.encrypt(null)).isNull();
        assertThat(CredentialEncryptionService.maskConfigured(null)).isNull();
    }
}
