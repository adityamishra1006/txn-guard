package com.wallet.payflow.controller;

import com.wallet.payflow.dto.request.LoginRequest;
import com.wallet.payflow.dto.request.RegisterRequest;
import com.wallet.payflow.dto.response.AuthResponse;
import com.wallet.payflow.dto.response.UserResponse;
import com.wallet.payflow.entity.User;
import com.wallet.payflow.repository.UserRepository;
import com.wallet.payflow.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request){
        UserResponse response = userService.register(request);
        log.info("Registered user: {}", response);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request){
        AuthResponse response = userService.login(request);
        log.info("Login confirmed");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/merchant-lookup")
    public ResponseEntity<UserResponse> lookupMerchant(@RequestParam String email){
        UserResponse response = userService.getMerchantByEmail(email);
        return ResponseEntity.ok(response);
    }
}
