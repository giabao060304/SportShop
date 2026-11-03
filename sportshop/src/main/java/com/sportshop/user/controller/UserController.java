package com.sportshop.user.controller;

import com.sportshop.user.dto.UserDtos.*;
import com.sportshop.user.security.CurrentUser;
import com.sportshop.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public UserResponse me(@AuthenticationPrincipal CurrentUser me) {
        return userService.getById(me.id());
    }

    @PutMapping
    public UserResponse update(@AuthenticationPrincipal CurrentUser me,
            @Valid @RequestBody UpdateProfileRequest req) {
        return userService.updateProfile(me.id(), req);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal CurrentUser me,
            @Valid @RequestBody ChangePasswordRequest req) {
        userService.changePassword(me.id(), req);
        return ResponseEntity.noContent().build();
    }
}