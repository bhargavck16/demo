package com.example.demo.user;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * In-memory user store. Data is lost on restart.
 * Usernames are case-insensitive (keyed by lower-cased, trimmed username).
 */
@Service
public class UserService {

    private final Map<String, User> users = new ConcurrentHashMap<>();
    private final PasswordEncoder passwordEncoder;

    public UserService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    /** Registers a user; returns false if the username is already taken. */
    public boolean register(String username, String email, String rawPassword) {
        String trimmed = username.trim();
        User user = new User(trimmed, email.trim(), passwordEncoder.encode(rawPassword));
        return users.putIfAbsent(key(trimmed), user) == null;
    }

    public boolean exists(String username) {
        return users.containsKey(key(username));
    }

    public List<User> findAll() {
        return users.values().stream()
                .sorted(Comparator.comparing(user -> user.username().toLowerCase()))
                .toList();
    }

    public boolean passwordMatches(String username, String rawPassword) {
        User user = users.get(key(username));
        return user != null && passwordEncoder.matches(rawPassword, user.passwordHash());
    }

    private static String key(String username) {
        return username.trim().toLowerCase();
    }
}
