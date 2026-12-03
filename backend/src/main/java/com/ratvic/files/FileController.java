package com.ratvic.files;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FileService.FileResponse> upload(@AuthenticationPrincipal UserPrincipal principal,
                                                        @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(fileService.upload(principal.id(), file));
    }

    @GetMapping
    public ApiResponse<List<FileService.FileResponse>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(fileService.list(principal.id()));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<ByteArrayResource> content(@AuthenticationPrincipal UserPrincipal principal,
                                                     @PathVariable UUID id) {
        byte[] bytes = fileService.content(principal.id(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new ByteArrayResource(bytes));
    }
}
