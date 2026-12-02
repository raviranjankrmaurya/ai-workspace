package com.ratvic.artifacts;

import com.ratvic.artifacts.dto.ArtifactResponse;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.security.UserPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/artifacts")
public class ArtifactController {

    private final ArtifactService artifactService;
    private final ArtifactLinkSigner linkSigner;

    public ArtifactController(ArtifactService artifactService, ArtifactLinkSigner linkSigner) {
        this.artifactService = artifactService;
        this.linkSigner = linkSigner;
    }

    @GetMapping
    public ApiResponse<List<ArtifactResponse>> list(@AuthenticationPrincipal UserPrincipal principal,
                                                    @RequestParam(name = "conversationId", required = false) UUID conversationId) {
        return ApiResponse.ok(artifactService.list(principal.id(), conversationId));
    }

    @GetMapping("/{id}")
    public ApiResponse<ArtifactResponse> get(@AuthenticationPrincipal UserPrincipal principal,
                                             @PathVariable UUID id) {
        return ApiResponse.ok(artifactService.response(principal.id(), id));
    }

    @GetMapping("/{id}/link")
    public ApiResponse<Map<String, String>> link(@AuthenticationPrincipal UserPrincipal principal,
                                                 @PathVariable UUID id) {
        Artifact artifact = artifactService.requireOwned(principal.id(), id);
        return ApiResponse.ok(Map.of("url", artifactService.contentUrl(artifact)));
    }

    /**
     * Serves artifact bytes. Authorised by a signed token rather than a header, because media tags
     * cannot send an Authorization header. HTML previews are served sandboxed.
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> content(@PathVariable UUID id,
                                          @RequestParam(name = "token", required = false) String token,
                                          @RequestParam(name = "variant", required = false) String variant) {
        Optional<ArtifactLinkSigner.SignedLink> verified = linkSigner.verify(token);
        if (verified.isEmpty() || !verified.get().artifactId().equals(id)) {
            throw new NotFoundException("Artifact not found.");
        }
        Artifact artifact = artifactService.requireOwned(verified.get().userId(), id);

        boolean wantsPreview = "preview".equalsIgnoreCase(variant);
        byte[] preview = wantsPreview ? artifactService.previewBytes(artifact) : null;
        byte[] body = preview != null ? preview : artifactService.content(artifact);

        MediaType mediaType;
        if (preview != null) {
            mediaType = MediaType.TEXT_HTML;
        } else if ("text/html".equalsIgnoreCase(artifact.getMimeType())) {
            mediaType = MediaType.TEXT_HTML;
        } else {
            mediaType = MediaType.parseMediaType(artifact.getMimeType());
        }

        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + artifact.getFileName() + "\"")
                .header("X-Content-Type-Options", "nosniff");
        if (MediaType.TEXT_HTML.equalsTypeAndSubtype(mediaType)) {
            builder.header("Content-Security-Policy",
                    "sandbox allow-same-origin; default-src 'none'; style-src 'unsafe-inline'; img-src data:");
        }
        return builder.body(body);
    }
}
