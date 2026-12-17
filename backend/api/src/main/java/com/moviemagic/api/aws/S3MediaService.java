package com.moviemagic.api.aws;

import com.moviemagic.api.exception.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Uploads movie posters, snack images, and theatre images to Amazon S3 when enabled,
 * or falls back cleanly to validated local upload storage in development mode.
 */
@Service
public class S3MediaService {

  private static final Logger log = LoggerFactory.getLogger(S3MediaService.class);
  private static final long MAX_BYTES = 5 * 1024 * 1024;
  private static final Set<String> ALLOWED_FOLDERS = Set.of("posters", "snacks", "theatres");
  private static final Set<String> ALLOWED_TYPES =
      Set.of("image/jpeg", "image/jpg", "image/png", "image/webp", "image/svg+xml");

  private final Optional<S3Client> s3Client;
  private final AwsProperties props;
  private final Path localUploadRoot;

  public S3MediaService(
      Optional<S3Client> s3Client,
      AwsProperties props,
      @Value("${app.media.local-upload-dir:uploads}") String localUploadDir) {
    this.s3Client = s3Client;
    this.props = props;
    this.localUploadRoot = Paths.get(localUploadDir).toAbsolutePath().normalize();
  }

  public Map<String, Object> uploadImage(MultipartFile file, String rawFolder) {
    if (file == null || file.isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Image file is required.");
    }
    if (file.getSize() > MAX_BYTES) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Image file must not exceed 5 MB.");
    }
    String contentType =
        file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
    if (!ALLOWED_TYPES.contains(contentType)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Only PNG, JPEG, WEBP, or SVG images are permitted.");
    }

    String folder =
        rawFolder != null && ALLOWED_FOLDERS.contains(rawFolder.trim().toLowerCase(Locale.ROOT))
            ? rawFolder.trim().toLowerCase(Locale.ROOT)
            : "posters";
    String ext = resolveExtension(file.getOriginalFilename(), contentType);
    String key = folder + "/" + UUID.randomUUID().toString().substring(0, 12) + ext;

    if (props.getS3().isEnabled()
        && s3Client.isPresent()
        && props.getS3().getBucketName() != null
        && !props.getS3().getBucketName().isBlank()) {
      return uploadToS3(file, key, contentType);
    }
    return uploadLocally(file, key);
  }

  private Map<String, Object> uploadToS3(MultipartFile file, String key, String contentType) {
    String bucket = props.getS3().getBucketName().trim();
    try {
      s3Client
          .get()
          .putObject(
              PutObjectRequest.builder()
                  .bucket(bucket)
                  .key(key)
                  .contentType(contentType)
                  .build(),
              RequestBody.fromBytes(file.getBytes()));

      String baseUrl = props.getS3().getPublicBaseUrl();
      String publicUrl =
          (baseUrl != null && !baseUrl.isBlank())
              ? baseUrl.replaceAll("/+$", "") + "/" + key
              : String.format(
                  "https://%s.s3.%s.amazonaws.com/%s", bucket, props.getRegion(), key);

      log.info("Uploaded media object to S3 bucket={} key={}", bucket, key);
      Map<String, Object> res = new LinkedHashMap<>();
      res.put("storage", "AWS_S3");
      res.put("key", key);
      res.put("url", publicUrl);
      return res;
    } catch (Exception ex) {
      log.error("S3 upload failed for key={}: {}", key, ex.getMessage());
      throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to upload media to Amazon S3.");
    }
  }

  private Map<String, Object> uploadLocally(MultipartFile file, String key) {
    try {
      Path target = localUploadRoot.resolve(key).normalize();
      if (!target.startsWith(localUploadRoot)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid media path.");
      }
      Files.createDirectories(target.getParent());
      Files.write(target, file.getBytes());

      Map<String, Object> res = new LinkedHashMap<>();
      res.put("storage", "LOCAL_MEDIA");
      res.put("key", key);
      res.put("url", "http://localhost:8080/uploads/" + key);
      return res;
    } catch (IOException ex) {
      throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save uploaded image.");
    }
  }

  private String resolveExtension(String filename, String contentType) {
    if (filename != null && filename.contains(".")) {
      String ext = filename.substring(filename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
      if (Set.of(".png", ".jpg", ".jpeg", ".webp", ".svg").contains(ext)) {
        return ext;
      }
    }
    return switch (contentType) {
      case "image/png" -> ".png";
      case "image/webp" -> ".webp";
      case "image/svg+xml" -> ".svg";
      default -> ".jpg";
    };
  }
}
