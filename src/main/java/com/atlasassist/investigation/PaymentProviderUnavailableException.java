package com.atlasassist.investigation;

import com.atlasassist.shared.error.BaseException;
import com.atlasassist.shared.error.ErrorKind;

public class PaymentProviderUnavailableException extends BaseException {

    public PaymentProviderUnavailableException() {
        super(ErrorKind.UNAVAILABLE,
                "Payment Provider Unavailable",
                "Payment provider is temporarily unavailable");
    }
}
