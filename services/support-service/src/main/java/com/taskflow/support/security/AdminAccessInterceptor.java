package com.taskflow.support.security;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.support.service.SupportAccessService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

public class AdminAccessInterceptor implements HandlerInterceptor {
    private final SupportAccessService supportAccessService;

    public AdminAccessInterceptor(SupportAccessService supportAccessService) {
        this.supportAccessService = supportAccessService;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        supportAccessService.requireAdmin(CurrentUser.userId());
        return true;
    }
}
