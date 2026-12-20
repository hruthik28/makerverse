package com.makerverse.identity;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public final class JdbcAppUserDetailsService implements UserDetailsService {
    private static final String LOAD_USER = """
            SELECT email_normalized, password_hash, registration_status, disabled_at
              FROM app_user
             WHERE email_normalized = ?
            """;

    private final JdbcTemplate jdbc;

    public JdbcAppUserDetailsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UserDetails loadUserByUsername(String alreadyNormalizedEmail) throws UsernameNotFoundException {
        try {
            return jdbc.queryForObject(LOAD_USER, (row, ignored) -> User.withUsername(
                            row.getString("email_normalized"))
                    .password(row.getString("password_hash"))
                    .authorities("APP_USER")
                    .disabled(row.getTimestamp("disabled_at") != null)
                    .accountLocked(!"ACTIVE".equals(row.getString("registration_status")))
                    .build(), alreadyNormalizedEmail);
        } catch (org.springframework.dao.EmptyResultDataAccessException missing) {
            throw new UsernameNotFoundException("Account credentials are invalid.");
        }
    }
}
