package com.prelude.identity;

import java.io.Serializable;
import java.security.Principal;

public record AccountPrincipal(Long accountId, String username) implements Principal, Serializable {

    @Override
    public String getName() {
        return String.valueOf(accountId);
    }
}
