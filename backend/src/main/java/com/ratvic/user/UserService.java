package com.ratvic.user;

import com.ratvic.common.exception.ConflictException;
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
    private static String blankToNull(String value) {
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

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
        if (request.username() != null && !request.username().isBlank()) {
            String username = UsernamePolicy.normalise(request.username());
            userRepository.findByUsernameIgnoreCase(username)
                    .filter(other -> !other.getId().equals(userId))
                    .ifPresent(other -> {
                        throw new ConflictException("That username is already taken.");
                    });
            user.setUsername(username);
        }
        if (request.profession() != null) {
            user.setProfession(blankToNull(request.profession()));
        }
        if (request.about() != null) {
            user.setAbout(blankToNull(request.about()));
        }
        if (request.instructions() != null) {
            user.setInstructions(blankToNull(request.instructions()));
        }
        return UserResponse.from(userRepository.save(user));
    }
}
