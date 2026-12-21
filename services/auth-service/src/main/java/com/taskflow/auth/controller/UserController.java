package com.taskflow.auth.controller;

import com.taskflow.auth.dto.ChangePasswordRequest;
import com.taskflow.auth.dto.LookupRequest;
import com.taskflow.auth.dto.LookupUserResponse;
import com.taskflow.auth.dto.OtpSentResponse;
import com.taskflow.auth.dto.UpdateProfileRequest;
import com.taskflow.auth.dto.UserResponse;
import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public UserResponse getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        return authService.getProfile(userIdFrom(jwt));
    }

    @PutMapping("/me")
    public UserResponse updateCurrentUser(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        return authService.updateProfile(userIdFrom(jwt), request);
    }

    @PostMapping("/me/password/otp")
    public OtpSentResponse sendChangePasswordOtp(@AuthenticationPrincipal Jwt jwt) {
        return authService.sendChangePasswordOtp(userIdFrom(jwt));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(userIdFrom(jwt), request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/me/avatar", consumes = "multipart/form-data")
    public UserResponse uploadAvatar(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("avatar") MultipartFile avatar) {
        return authService.updateAvatar(userIdFrom(jwt), avatar);
    }

    @DeleteMapping("/me/avatar")
    public UserResponse removeAvatar(@AuthenticationPrincipal Jwt jwt) {
        return authService.removeAvatar(userIdFrom(jwt));
    }

    /**
     * Tra cứu hồ sơ tối thiểu của nhiều người dùng theo ID (yêu cầu đăng nhập).
     * <p>
     * Body: {@code { "ids": [uuid, ...] }} (tối đa 100 ID, không được rỗng).
     * ID không tồn tại bị bỏ qua. Chỉ trả về id và displayName.
     */
    @PostMapping("/lookup")
    public List<LookupUserResponse> lookupUsers(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody LookupRequest request) {
        // jwt được yêu cầu để đảm bảo caller đã đăng nhập (Spring Security đã xử lý)
        return authService.lookupUsers(request.ids());
    }

    private UUID userIdFrom(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getClaimAsString("userId"));
        } catch (RuntimeException ex) {
            throw new AuthenticationException("Access token does not contain a valid userId");
        }
    }
}
