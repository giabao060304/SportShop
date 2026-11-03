package com.sportshop.common.config;

import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class UploadWebConfig implements WebMvcConfigurer {
    @Value("${app.upload.dir:uploads}")
    private String dir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String loc = Path.of(dir).toAbsolutePath().normalize().toUri().toString();
        if (!loc.endsWith("/"))
            loc += "/";
        registry.addResourceHandler("/uploads/**").addResourceLocations(loc);
    }
}
