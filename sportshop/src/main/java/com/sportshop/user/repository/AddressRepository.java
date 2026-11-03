package com.sportshop.user.repository;

import com.sportshop.user.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AddressRepository extends JpaRepository<Address, Long> {

    // Địa chỉ mặc định lên đầu, sau đó mới nhất trước
    List<Address> findByUserIdOrderByDefaultAddressDescIdDesc(Long userId);

    // Luôn tìm kèm userId để người này không đụng được địa chỉ của người khác
    Optional<Address> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Address a SET a.defaultAddress = false WHERE a.userId = :userId")
    void clearDefault(@Param("userId") Long userId);
}