package com.brillo.staff.config;

import com.brillo.staff.security.StaffAuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final StaffAuthInterceptor staffAuthInterceptor;

    public WebConfig(StaffAuthInterceptor staffAuthInterceptor) {
        this.staffAuthInterceptor = staffAuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(staffAuthInterceptor)
                .addPathPatterns("/api/staff/**")
                .excludePathPatterns(
                        "/api/staff/auth/login",
                        "/api/staff/login",
                        "/api/staff/refresh",
                        "/api/staff/revoke",
                        "/api/staff/devices/activate",
                        "/api/staff/devices/*/staff");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }
}
