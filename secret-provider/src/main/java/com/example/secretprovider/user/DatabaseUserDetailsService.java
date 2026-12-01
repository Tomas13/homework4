package com.example.secretprovider.user;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads users from PostgreSQL. The email is the username and each
 * {@link Permission} becomes an authority of the same name (e.g. "STANDARD").
 */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        UserAccount account = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user with email " + email));
        return User.withUsername(account.getEmail())
                .password(account.getPassword())
                .disabled(!account.isEnabled())
                .authorities(account.getPermissions().stream()
                        .map(Permission::name)
                        .toArray(String[]::new))
                .build();
    }
}
