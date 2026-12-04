package com.atlasassist.supportcase;

import com.atlasassist.shared.error.BaseException;
import com.atlasassist.shared.error.ErrorKind;
import java.util.UUID;

public class SupportCaseNotEligibleException extends BaseException {

    public SupportCaseNotEligibleException(UUID investigationId) {
        super(ErrorKind.CONFLICT,
                "Case Not Eligible",
                "Investigation is not eligible for a support case: " + investigationId);
    }
}
