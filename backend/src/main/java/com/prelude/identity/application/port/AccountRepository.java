package com.prelude.identity.application.port;

import com.prelude.identity.domain.Account;

public interface AccountRepository {

    Account findById(long accountId);

    Account findByUsername(String username);

    Account findByEmail(String email);

    boolean isUsernameTaken(String username);

    boolean isUsernameTakenByOther(long accountId, String username);

    void add(Account account);

    int replaceProfile(Account account, long expectedRevision, String operationId);

    int replaceAvatar(String avatarUrl, Account account, String operationId);
}
