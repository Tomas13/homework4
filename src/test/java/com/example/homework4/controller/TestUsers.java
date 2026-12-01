package com.example.homework4.controller;

import com.example.homework4.user.UserAccount;
import com.example.homework4.user.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static com.example.homework4.user.Permission.VIEW_ADMIN;
import static com.example.homework4.user.Permission.VIEW_INFO;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Stubs a mocked UserRepository with the three demo users, so @WebMvcTest
 * slices can authenticate real credentials without a database.
 */
final class TestUsers {

    private TestUsers() {
    }

    static void stub(UserRepository userRepository, PasswordEncoder encoder) {
        UserAccount user = new UserAccount("user@example.com", encoder.encode("password"), EnumSet.of(VIEW_INFO));
        UserAccount admin = new UserAccount("admin@example.com", encoder.encode("admin"), EnumSet.of(VIEW_ADMIN));
        UserAccount superadmin = new UserAccount("superadmin@example.com", encoder.encode("superadmin"),
                EnumSet.of(VIEW_INFO, VIEW_ADMIN));

        for (UserAccount account : List.of(user, admin, superadmin)) {
            when(userRepository.findByEmailIgnoreCase(account.getEmail())).thenReturn(Optional.of(account));
        }
        when(userRepository.findAll(any(Sort.class))).thenReturn(List.of(user, admin, superadmin));
    }
}
