package com.example.eoffice.serviceImpl;

import com.example.eoffice.entity.Role;
import com.example.eoffice.entity.User;
import com.example.eoffice.entity.UserStatus;
import com.example.eoffice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản: " + email));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .roles(user.effectiveRoles().toArray(String[]::new))
                .disabled(user.getStatus() != UserStatus.ACTIVE)   // INACTIVE hoặc LOCKED đều không đăng nhập được
                .build();
    }
}