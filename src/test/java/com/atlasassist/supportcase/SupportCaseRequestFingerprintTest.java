package com.atlasassist.supportcase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SupportCaseRequestFingerprintTest {

    private static final UUID INVESTIGATION_ID = UUID.fromString("00000000-0000-0000-0000-000000000010");

    @Test
    void should_generate_a_stable_sha_256_fingerprint() {
        CreateSupportCaseRequest request = request(INVESTIGATION_ID, "Payment help", "Investigate this payment");

        String fingerprint = SupportCaseRequestFingerprint.from(request);

        assertThat(fingerprint).isEqualTo(SupportCaseRequestFingerprint.from(request));
        assertThat(fingerprint).matches("[0-9a-f]{64}");
    }

    @ParameterizedTest
    @MethodSource("changedRequests")
    void should_change_the_fingerprint_when_any_request_field_changes(CreateSupportCaseRequest changedRequest) {
        String original = SupportCaseRequestFingerprint.from(
                request(INVESTIGATION_ID, "Payment help", "Investigate this payment"));

        assertThat(SupportCaseRequestFingerprint.from(changedRequest)).isNotEqualTo(original);
    }

    static Stream<Arguments> changedRequests() {
        return Stream.of(
                Arguments.of(request(UUID.randomUUID(), "Payment help", "Investigate this payment")),
                Arguments.of(request(INVESTIGATION_ID, "Changed subject", "Investigate this payment")),
                Arguments.of(request(INVESTIGATION_ID, "Payment help", "Changed description")));
    }

    private static CreateSupportCaseRequest request(
            UUID investigationId, String subject, String description) {
        return new CreateSupportCaseRequest(investigationId, subject, description);
    }
}
