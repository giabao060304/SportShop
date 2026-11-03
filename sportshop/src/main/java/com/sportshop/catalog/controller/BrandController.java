package com.sportshop.catalog.controller;

import com.sportshop.catalog.dto.CatalogDtos.*;
import com.sportshop.catalog.service.BrandService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class BrandController {

    private final BrandService brandService;

    @GetMapping("/api/brands") // công khai
    public List<BrandResponse> list() {
        return brandService.list();
    }

    @PostMapping("/api/staff/brands")
    public ResponseEntity<BrandResponse> create(@Valid @RequestBody BrandRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(brandService.create(req));
    }

    @PutMapping("/api/staff/brands/{id}")
    public BrandResponse update(@PathVariable Long id, @Valid @RequestBody BrandRequest req) {
        return brandService.update(id, req);
    }

    @DeleteMapping("/api/staff/brands/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        brandService.delete(id);
        return ResponseEntity.noContent().build();
    }
}