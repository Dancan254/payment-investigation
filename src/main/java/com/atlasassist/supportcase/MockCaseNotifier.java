package com.atlasassist.supportcase;

import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class MockCaseNotifier implements CaseNotifier {

    @Override
    public void send(UUID caseId) {
    }
}
