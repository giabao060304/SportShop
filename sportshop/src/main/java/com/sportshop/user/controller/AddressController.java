
package com.sportshop.user.controller;

import com.sportshop.user.dto.AddressDtos.*;
import com.sportshop.user.security.CurrentUser;
import com.sportshop.user.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users/me/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public List<AddressResponse> list(@AuthenticationPrincipal CurrentUser me) {
        return addressService.list(me.id());
    }

    @PostMapping
    public ResponseEntity<AddressResponse> create(@AuthenticationPrincipal CurrentUser me,
            @Valid @RequestBody AddressRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(addressService.create(me.id(), req));
    }

    @PutMapping("/{id}")
    public AddressResponse update(@AuthenticationPrincipal CurrentUser me, @PathVariable Long id,
            @Valid @RequestBody AddressRequest req) {
        return addressService.update(me.id(), id, req);
    }

    @PutMapping("/{id}/default")
    public ResponseEntity<Void> setDefault(@AuthenticationPrincipal CurrentUser me, @PathVariable Long id) {
        addressService.setDefault(me.id(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal CurrentUser me, @PathVariable Long id) {
        addressService.delete(me.id(), id);
        return ResponseEntity.noContent().build();
    }
}