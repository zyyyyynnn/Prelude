package com.prelude.identity.application;

import java.io.Serializable;

public record PendingOAuthBinding(
    String provider,
    String providerSubject,
    String verifiedEmail
) implements Serializable {
}
