package com.moviemagic.api.controller;

import com.moviemagic.api.aws.S3MediaService;
import com.moviemagic.api.service.AdminService;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/media")
@PreAuthorize("hasRole('ADMIN')")
public class MediaController {

  private final S3MediaService mediaService;
  private final AdminService adminService;

  public MediaController(S3MediaService mediaService, AdminService adminService) {
    this.mediaService = mediaService;
    this.adminService = adminService;
  }

  @PostMapping("/upload")
  public ResponseEntity<Map<String, Object>> upload(
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "folder", defaultValue = "posters") String folder,
      Authentication auth) {
    Map<String, Object> result = mediaService.uploadImage(file, folder);
    adminService.recordAudit(
        auth.getName(), "MEDIA_UPLOADED", String.valueOf(result.get("key")), String.valueOf(result.get("storage")));
    return ResponseEntity.ok(result);
  }
}
