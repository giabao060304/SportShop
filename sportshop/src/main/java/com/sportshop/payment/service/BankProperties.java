package com.sportshop.payment.service;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.payment.bank")
public record BankProperties(@NotBlank String bin, @NotBlank String account, @NotBlank String name) {
}
