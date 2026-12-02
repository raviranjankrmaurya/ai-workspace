package com.ratvic.user;

import com.ratvic.common.exception.NotFoundException;
import com.ratvic.user.dto.UpdateProfileRequest;
import com.ratvic.user.dto.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public AppUser requireById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("User not found."));
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return UserResponse.from(requireById(userId));
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        AppUser user = requireById(userId);
        if (request.displayName() != null && !request.displayName().isBlank()) {
            user.setDisplayName(request.displayName().trim());
        }
        if (request.defaultModelKey() != null) {
            user.setDefaultModelKey(request.defaultModelKey().isBlank() ? null : request.defaultModelKey().trim());
        }
        if (request.theme() != null) {
            user.setTheme(request.theme());
        }
        return UserResponse.from(userRepository.save(user));
    }
}
