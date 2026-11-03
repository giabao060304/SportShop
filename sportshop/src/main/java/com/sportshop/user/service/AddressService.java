package com.sportshop.user.service;

import com.sportshop.common.exception.NotFoundException;
import com.sportshop.user.dto.AddressDtos.*;
import com.sportshop.user.entity.Address;
import com.sportshop.user.repository.AddressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;

    @Transactional(readOnly = true)
    public List<AddressResponse> list(Long userId) {
        return addressRepository.findByUserIdOrderByDefaultAddressDescIdDesc(userId)
                .stream().map(AddressResponse::from).toList();
    }

    // Module order gọi hàm này để lấy địa chỉ giao (sao chép vào đơn)
    @Transactional(readOnly = true)
    public AddressResponse getOfUser(Long userId, Long addressId) {
        return AddressResponse.from(findOwned(userId, addressId));
    }

    @Transactional
    public AddressResponse create(Long userId, AddressRequest req) {
        // Địa chỉ đầu tiên luôn là mặc định
        boolean makeDefault = req.defaultAddress() || addressRepository.countByUserId(userId) == 0;
        if (makeDefault) {
            addressRepository.clearDefault(userId);
        }

        Address a = Address.builder().userId(userId).defaultAddress(makeDefault).build();
        apply(a, req);
        return AddressResponse.from(addressRepository.save(a));
    }

    @Transactional
    public AddressResponse update(Long userId, Long addressId, AddressRequest req) {
        Address a = findOwned(userId, addressId);
        if (req.defaultAddress() && !a.isDefaultAddress()) {
            addressRepository.clearDefault(userId);
            a = findOwned(userId, addressId); // clearDefault làm mới lại bộ nhớ đệm nên đọc lại
            a.setDefaultAddress(true);
        }
        apply(a, req);
        return AddressResponse.from(a);
    }

    @Transactional
    public void setDefault(Long userId, Long addressId) {
        findOwned(userId, addressId); // kiểm tra quyền sở hữu
        addressRepository.clearDefault(userId);
        findOwned(userId, addressId).setDefaultAddress(true);
    }

    @Transactional
    public void delete(Long userId, Long addressId) {
        Address a = findOwned(userId, addressId);
        boolean wasDefault = a.isDefaultAddress();
        addressRepository.delete(a);
        addressRepository.flush();

        // Xóa địa chỉ mặc định thì chọn địa chỉ mới nhất còn lại làm mặc định
        if (wasDefault) {
            addressRepository.findByUserIdOrderByDefaultAddressDescIdDesc(userId)
                    .stream().findFirst().ifPresent(first -> first.setDefaultAddress(true));
        }
    }

    private Address findOwned(Long userId, Long addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy địa chỉ id = " + addressId));
    }

    private void apply(Address a, AddressRequest req) {
        a.setReceiverName(req.receiverName().trim());
        a.setPhone(req.phone());
        a.setProvince(req.province().trim());
        a.setDistrict(req.district().trim());
        a.setWard(req.ward().trim());
        a.setStreet(req.street().trim());
    }
}