package com.example.rbpolab1.security;

import com.example.rbpolab1.model.Account;
import com.example.rbpolab1.model.AccountStatus;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

public final class AccountPrincipal extends User {
    private final long accountId;

    public AccountPrincipal(Account account) {
        super(account.getUsername(), account.getPasswordHash(),
                account.getStatus() == AccountStatus.ACTIVE, true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + account.getRole().name()));
        this.accountId = account.getId();
    }

    public long getAccountId() {
        return accountId;
    }
}
