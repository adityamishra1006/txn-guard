package com.wallet.payflow.service.impl;

import com.wallet.payflow.dto.request.LoginRequest;
import com.wallet.payflow.dto.request.RegisterRequest;
import com.wallet.payflow.dto.response.AuthResponse;
import com.wallet.payflow.dto.response.UserResponse;
import com.wallet.payflow.entity.User;
import com.wallet.payflow.exception.EmailAlreadyExistsException;
import com.wallet.payflow.exception.InvalidCredentialsException;
import com.wallet.payflow.exception.InvalidMerchantException;
import com.wallet.payflow.exception.UserNotFoundException;
import com.wallet.payflow.repository.UserRepository;
import com.wallet.payflow.security.JwtUtil;
import com.wallet.payflow.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if(userRepository.existsByEmail(request.getEmail())){
            throw new EmailAlreadyExistsException(request.getEmail());
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(User.Role.USER);

        User savedUser = userRepository.save(user);
        return UserResponse.fromEntity(savedUser);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail()).orElseThrow(() -> new InvalidCredentialsException("User with this email does not exists."));

        if(!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())){
            throw new InvalidCredentialsException("Invalid password.");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole().name());

        return new AuthResponse(token, UserResponse.fromEntity(user));
    }

    @Override
    public UserResponse getMerchantByEmail(String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UserNotFoundException(email));
        if(user.getRole() != User.Role.MERCHANT){
            throw new InvalidMerchantException(user.getId());
        }
        return UserResponse.fromEntity(user);
    }
}
