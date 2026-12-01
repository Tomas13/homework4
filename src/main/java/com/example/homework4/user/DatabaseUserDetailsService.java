package com.example.homework4.user;

import com.example.homework4.security.LoginAttemptService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Loads users from the PostgreSQL database. The email address is the username,
 * and each {@link Permission} becomes a granted authority of the same name.
 * Emails blocked by {@link LoginAttemptService} are returned as locked, so
 * Spring Security rejects them (LockedException) before checking the password.
 */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final LoginAttemptService loginAttemptService;

    public DatabaseUserDetailsService(UserRepository userRepository, LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        boolean blocked = loginAttemptService.isBlocked(email);
        Optional<UserAccount> found = userRepository.findByEmailIgnoreCase(email);

        if (found.isEmpty()) {
            if (blocked) {
                // Unknown but blocked email: report "locked" too, so a block
                // doesn't reveal whether the account exists.
                return User.withUsername(email).password("").authorities(new String[0])
                        .accountLocked(true).build();
            }
            throw new UsernameNotFoundException("No user with email " + email);
        }

        UserAccount account = found.get();
        return User.withUsername(account.getEmail())
                .password(account.getPassword())
                .disabled(!account.isEnabled())
                .accountLocked(blocked)
                .authorities(account.getPermissions().stream()
                        .map(Permission::name)
                        .toArray(String[]::new))
                .build();
    }
}
