package com.sportshop.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@Profile("render")
class FrontendConfig implements WebMvcConfigurer {

    // React Router handles these paths, including direct links and page reloads.
    static final String[] ROUTES = {
            "/", "/products", "/products/*", "/cart", "/checkout", "/payment/result", "/payment/vietqr/*",
            "/orders", "/orders/*", "/wishlist", "/profile", "/login", "/register",
            "/forgot-password", "/staff/**", "/admin/**"
    };

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String route : ROUTES) {
            registry.addViewController(route).setViewName("forward:/index.html");
        }
    }
}
