package com.sportshop.common.setting;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class SettingService {

    private final SettingRepository repository;

    @Transactional(readOnly = true)
    public String getString(String key, String defaultValue) {
        return repository.findById(key).map(Setting::getSettingValue).orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public BigDecimal getMoney(String key, BigDecimal defaultValue) {
        return repository.findById(key).map(s -> new BigDecimal(s.getSettingValue().trim())).orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public int getInt(String key, int defaultValue) {
        return repository.findById(key).map(s -> Integer.parseInt(s.getSettingValue().trim())).orElse(defaultValue);
    }
}