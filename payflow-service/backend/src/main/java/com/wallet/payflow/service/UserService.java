package com.wallet.payflow.service;

import com.wallet.payflow.dto.request.LoginRequest;
import com.wallet.payflow.dto.request.RegisterRequest;
import com.wallet.payflow.dto.response.AuthResponse;
import com.wallet.payflow.dto.response.UserResponse;

public interface UserService {
    UserResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    UserResponse getMerchantByEmail(String email);
}
