package com.atlasassist.supportcase;

import java.util.UUID;

public interface CaseNotifier {

    void send(UUID caseId);
}
