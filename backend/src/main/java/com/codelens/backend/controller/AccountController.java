package com.codelens.backend.controller;

import com.codelens.backend.dto.*;
import com.codelens.backend.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/me")
    public AccountResponse getMyAccount(Authentication authentication) {
        return accountService.getAccount(authentication.getName());
    }

    @PutMapping("/profile")
    public AccountResponse updateProfile(Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
        return accountService.updateProfile(authentication.getName(), request);
    }

    @PutMapping("/password")
    public ResponseEntity<ChangePasswordResponse> changePassword(
        Authentication authentication,
        @Valid @RequestBody ChangePasswordRequest request
    ) {
        accountService.changePassword(authentication.getName(), request);
        return ResponseEntity.ok(new ChangePasswordResponse("Password changed successfully."));
    }
}
