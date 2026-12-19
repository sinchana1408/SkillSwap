package com.skillswap.config;

import com.skillswap.security.AuthRateLimitFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.*;

@Configuration
public class FilterRegistrationConfig {
    @Bean FilterRegistrationBean<AuthRateLimitFilter> disableContainerRegistration(AuthRateLimitFilter filter) {
        var bean = new FilterRegistrationBean<>(filter);
        bean.setEnabled(false);
        return bean;
    }
}

