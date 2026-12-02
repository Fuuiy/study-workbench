package com.example.demo.config;

import com.example.demo.auth.AuthFilter;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 注册鉴权 Filter。放在 @Configuration 里用 FilterRegistrationBean 注册，
 * 不声明为 @Component，避免 @WebMvcTest 切片被强制加登录校验。
 */
@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<AuthFilter> authFilterRegistration(AuthService authService,
                                                                     AppUserMapper appUserMapper,
                                                                     ObjectMapper objectMapper) {
        FilterRegistrationBean<AuthFilter> registration =
                new FilterRegistrationBean<>(new AuthFilter(authService, appUserMapper, objectMapper));
        registration.addUrlPatterns("/*");
        registration.setName("authFilter");
        registration.setOrder(1);
        return registration;
    }
}
