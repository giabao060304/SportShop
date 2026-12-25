package com.sportshop.common.config;

import com.cloudinary.Cloudinary;
import com.sportshop.review.controller.ReviewMediaController;
import com.sportshop.review.service.ReviewCloudinaryService;
import com.sportshop.storage.service.CloudinaryStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class CloudinaryConfigTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(CloudinaryConfig.class, CloudinaryStorageService.class,
                    ReviewCloudinaryService.class, ReviewMediaController.class);

    @Test
    void cloudinaryProvidesOneClientForBothUploadServices() {
        context.withPropertyValues("app.storage.provider=cloudinary",
                        "app.storage.cloudinary.cloud-name=test-shop",
                        "app.storage.cloudinary.api-key=test-key",
                        "app.storage.cloudinary.api-secret=test-secret")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(Cloudinary.class)
                            .hasSingleBean(CloudinaryStorageService.class)
                            .hasSingleBean(ReviewCloudinaryService.class)
                            .hasSingleBean(ReviewMediaController.class);
                    assertThat(ctx.getBean(Cloudinary.class).config.cloudName).isEqualTo("test-shop");
                });
    }

    @Test
    void localStorageDoesNotRequireCloudinaryCredentials() {
        context.withPropertyValues("app.storage.provider=local")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(Cloudinary.class)
                        .doesNotHaveBean(CloudinaryStorageService.class)
                        .doesNotHaveBean(ReviewCloudinaryService.class)
                        .doesNotHaveBean(ReviewMediaController.class));
    }
}
