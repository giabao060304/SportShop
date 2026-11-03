package com.sportshop.user.service;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.user.dto.UserDtos.*;
import com.sportshop.user.entity.User;
import com.sportshop.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.Collection;
import java.util.stream.Collectors;
import com.sportshop.user.entity.Role;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // Module khác (order, review...) gọi hàm này thay vì đụng UserRepository
    @Transactional(readOnly = true)
    public UserResponse getById(Long userId) {
        return UserResponse.from(findOrThrow(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest req) {
        User user = findOrThrow(userId);
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        return UserResponse.from(user); // entity đang được quản lý, tự UPDATE khi kết thúc transaction
    }

    /** Module review dùng: lấy tên hiển thị theo danh sách id. */
    @Transactional(readOnly = true)
    public Map<Long, String> getFullNames(Collection<Long> ids) {
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
    }

    /**
     * Admin cấp/thu hồi quyền nhân viên. Không cấp ADMIN qua API (tạo ADMIN bằng
     * cấu hình).
     */
    @Transactional
    public UserResponse changeRole(Long targetId, Long adminId, Role role) {
        if (targetId.equals(adminId))
            throw new BusinessException("Không thể đổi vai trò của chính mình");
        if (role == Role.ADMIN)
            throw new BusinessException("Không cấp quyền ADMIN qua API");
        User u = findOrThrow(targetId);
        if (u.getRole() == Role.ADMIN)
            throw new BusinessException("Không đổi vai trò của quản trị viên");
        u.setRole(role);
        return UserResponse.from(u);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User user = findOrThrow(userId);
        if (!passwordEncoder.matches(req.oldPassword(), user.getPassword())) {
            throw new BusinessException("Mật khẩu cũ không đúng");
        }
        user.setPassword(passwordEncoder.encode(req.newPassword()));
    }

    // ----- dành cho admin -----

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("id").descending());

        Page<User> result = (keyword == null || keyword.isBlank())
                ? userRepository.findAll(pageable)
                : userRepository.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                        keyword.trim(), keyword.trim(), pageable);

        return new PageResponse<UserResponse>(result.map(UserResponse::from));
    }

    @Transactional
    public UserResponse setEnabled(Long targetId, Long adminId, boolean enabled) {
        if (targetId.equals(adminId) && !enabled) {
            throw new BusinessException("Không thể tự khóa tài khoản của chính mình");
        }
        User user = findOrThrow(targetId);
        user.setEnabled(enabled);
        return UserResponse.from(user);
    }

    private User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy người dùng id = " + id));
    }
}