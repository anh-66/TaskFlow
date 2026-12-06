package com.taskflow.support.config;

import com.taskflow.support.security.AdminAccessInterceptor;
import com.taskflow.support.service.SupportAccessService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AdminWebConfiguration implements WebMvcConfigurer {
    private final SupportAccessService supportAccessService;

    public AdminWebConfiguration(SupportAccessService supportAccessService) {
        this.supportAccessService = supportAccessService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminAccessInterceptor(supportAccessService))
                .addPathPatterns("/api/v1/admin/**");
    }
}
