package com.example.demo.user;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Stores registered users in the application cache ({@code users}, an in-memory
 * {@code ConcurrentMapCache}). Data is lost on restart.
 * Cache keys are the lower-cased, trimmed username, so usernames are case-insensitive.
 */
@Service
public class UserService {

    private final Cache usersCache;
    private final PasswordEncoder passwordEncoder;

    public UserService(CacheManager cacheManager, PasswordEncoder passwordEncoder) {
        Cache cache = cacheManager.getCache(CacheConfig.USERS_CACHE);
        if (cache == null) {
            throw new IllegalStateException("Cache '" + CacheConfig.USERS_CACHE + "' is not configured");
        }
        this.usersCache = cache;
        this.passwordEncoder = passwordEncoder;
    }

    /** Registers a user; returns false if the username is already taken. */
    public boolean register(String username, String email, String rawPassword) {
        String trimmed = username.trim();
        User user = new User(trimmed, email.trim(), passwordEncoder.encode(rawPassword));
        return usersCache.putIfAbsent(key(trimmed), user) == null;
    }

    public boolean exists(String username) {
        return usersCache.get(key(username)) != null;
    }

    /**
     * Reads the cache's native map, so this only works with map-backed caches
     * (the default {@code simple} type); rewrite it if the cache provider changes.
     */
    @SuppressWarnings("unchecked")
    public List<User> findAll() {
        Map<Object, Object> nativeCache = (Map<Object, Object>) usersCache.getNativeCache();
        return nativeCache.values().stream()
                .map(User.class::cast)
                .sorted(Comparator.comparing(user -> user.username().toLowerCase()))
                .toList();
    }

    public boolean passwordMatches(String username, String rawPassword) {
        User user = usersCache.get(key(username), User.class);
        return user != null && passwordEncoder.matches(rawPassword, user.passwordHash());
    }

    private static String key(String username) {
        return username.trim().toLowerCase();
    }
}
