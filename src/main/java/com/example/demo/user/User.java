package com.example.demo.user;

public record User(String username, String email, String passwordHash) {

    @Override
    public String toString() {
        return "User[username=" + username + ", email=" + email + "]";
    }
}
