package com.sportshop.user.dto;

import com.sportshop.user.entity.Address;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class AddressDtos {

    private AddressDtos() {
    }

    public record AddressRequest(
            @NotBlank(message = "Tên người nhận không được trống") String receiverName,

            @NotBlank(message = "Số điện thoại không được trống") @Pattern(regexp = "^(0|\\+84)\\d{9}$", message = "Số điện thoại không hợp lệ") String phone,

            @NotBlank(message = "Tỉnh/thành không được trống") String province,
            @NotBlank(message = "Quận/huyện không được trống") String district,
            @NotBlank(message = "Phường/xã không được trống") String ward,
            @NotBlank(message = "Địa chỉ cụ thể không được trống") String street,
            boolean defaultAddress) {
    }

    public record AddressResponse(Long id, String receiverName, String phone, String province,
            String district, String ward, String street,
            boolean defaultAddress) {
        public static AddressResponse from(Address a) {
            return new AddressResponse(a.getId(), a.getReceiverName(), a.getPhone(), a.getProvince(),
                    a.getDistrict(), a.getWard(), a.getStreet(), a.isDefaultAddress());
        }
    }
}