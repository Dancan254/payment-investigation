package com.atlasassist.supportcase;

import com.atlasassist.shared.error.BaseException;
import com.atlasassist.shared.error.ErrorKind;

public class IdempotencyConflictException extends BaseException {

    public IdempotencyConflictException() {
        super(ErrorKind.CONFLICT,
                "Idempotency Conflict",
                "Idempotency key was already used with a different request");
    }
}
