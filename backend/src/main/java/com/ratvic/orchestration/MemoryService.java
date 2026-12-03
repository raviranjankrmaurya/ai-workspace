package com.ratvic.orchestration;

import com.ratvic.user.AppUser;
import com.ratvic.user.UserRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What the model knows about the person asking: profession, a short bio and standing instructions,
 * all editable in Settings. Sent as a system block on every request, never shown as a message.
 */
@Service
public class MemoryService {

    private final UserRepository userRepository;

    public MemoryService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public String suffix(UUID userId) {
        if (userId == null) {
            return "";
        }
        return userRepository.findById(userId)
                .map(this::render)
                .orElse("");
    }

    private String render(AppUser user) {
        List<String> lines = new ArrayList<>();
        if (notBlank(user.getProfession())) {
            lines.add("- Profession: " + user.getProfession().trim());
        }
        if (notBlank(user.getAbout())) {
            lines.add("- About: " + user.getAbout().trim());
        }
        if (notBlank(user.getInstructions())) {
            lines.add("- Standing instructions: " + user.getInstructions().trim());
        }
        if (lines.isEmpty()) {
            return "";
        }
        return """

                What you know about the person you are helping:
                """ + String.join("\n", lines) + """

                Use this only when it helps the answer. Never repeat it back unprompted.
                """;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
