package com.example.rbpolab1.security;

import com.example.rbpolab1.model.Account;
import com.example.rbpolab1.repository.AccountRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class DatabaseUserDetailsService implements UserDetailsService {

    private final AccountRepository accountRepository;

    public DatabaseUserDetailsService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public AccountPrincipal loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalizedUsername = username == null
                ? ""
                : username.trim().toLowerCase(Locale.ROOT);

        Account account = accountRepository.findByUsername(normalizedUsername)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid username or password"));

        return new AccountPrincipal(account);
    }

    public AccountPrincipal loadUserByAccountId(long accountId, String username) {
        Account account = accountRepository.findById(accountId)
                .filter(candidate -> candidate.getUsername().equals(username))
                .orElseThrow(() -> new UsernameNotFoundException("Account is unavailable"));
        return new AccountPrincipal(account);
    }
}
