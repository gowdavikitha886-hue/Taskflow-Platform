package com.scheduler.service;

import com.scheduler.model.User;
import com.scheduler.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<User> findAll() { return userRepository.findAll(); }
    public Optional<User> findByEmail(String email) { return userRepository.findByEmail(email.toLowerCase()); }
    public Optional<User> findById(Long id) { return userRepository.findById(id); }

    @Transactional
    public User register(String name, String email, String rawPassword, String role) {
        if (userRepository.existsByEmail(email.toLowerCase())) {
            throw new IllegalArgumentException("Email is already registered.");
        }
        User u = new User();
        u.setName(name.trim());
        u.setEmail(email.toLowerCase().trim());
        u.setPassword(passwordEncoder.encode(rawPassword));
        u.setRole(role);
        u.setEnabled(true);
        return userRepository.save(u);
    }

    @Transactional
    public User save(User user) { return userRepository.save(user); }

    @Transactional
    public void delete(Long id) { userRepository.deleteById(id); }

    public long count() { return userRepository.count(); }
}
