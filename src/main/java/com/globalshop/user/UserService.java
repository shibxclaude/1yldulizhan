package com.globalshop.user;

import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.globalshop.common.BusinessException;
import com.globalshop.common.NotFoundException;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Creates a customer account; returns false (and changes nothing) when the email is already registered.
     * Callers must answer both cases identically so the form can't be used to probe which emails have
     * accounts. The password is hashed either way to keep the response time the same.
     */
    @Transactional
    public boolean register(RegisterForm form) {
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        String hash = passwordEncoder.encode(form.getPassword());
        if (users.existsByEmailIgnoreCase(email)) {
            return false;
        }
        String name = StringUtils.hasText(form.getFullName()) ? form.getFullName().trim() : null;
        users.saveAndFlush(new User(email, hash, name, Role.CUSTOMER));
        return true;
    }

    @Transactional
    public void createAdminIfMissing(String email, String rawPassword) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        var existing = users.findByEmailIgnoreCase(normalized);
        if (existing.isPresent()) {
            User u = existing.get();
            u.setRole(Role.ADMIN);
            u.setPasswordHash(passwordEncoder.encode(rawPassword));
            u.setEnabled(true);
        } else {
            users.save(new User(normalized, passwordEncoder.encode(rawPassword), "Administrator", Role.ADMIN));
        }
    }

    @Transactional(readOnly = true)
    public Page<User> search(String q, Pageable pageable) {
        if (StringUtils.hasText(q)) {
            return users.findByEmailContainingIgnoreCase(q.trim(), pageable);
        }
        return users.findAll(pageable);
    }

    @Transactional
    public void setEnabled(Long userId, boolean enabled, Long actingUserId) {
        if (userId.equals(actingUserId) && !enabled) {
            throw new BusinessException("不能禁用当前登录的账号");
        }
        get(userId).setEnabled(enabled);
    }

    @Transactional
    public void setRole(Long userId, Role role, Long actingUserId) {
        if (userId.equals(actingUserId) && role != Role.ADMIN) {
            throw new BusinessException("不能移除自己的管理员权限");
        }
        get(userId).setRole(role);
    }

    private User get(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }
}
