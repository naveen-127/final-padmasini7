
package com.padmasiniAdmin.padmasiniAdmin_1.service;

import com.padmasiniAdmin.padmasiniAdmin_1.model.MediaItem;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class S3Service {

    @Autowired
    private S3Client s3Client;

    @Autowired
    private S3Presigner s3Presigner;

    @Value("${aws.bucket.name}")
    private String bucketName;

    @Value("${aws.region}")
    private String region;

    // Upload posters and videos
    public List<MediaItem> uploadFiles(List<MultipartFile> files, String type)
            throws IOException {

        List<MediaItem> uploadedItems = new ArrayList<>();

        String folder = type.equals("poster") ? "posters/" : "videos/";

        for (MultipartFile file : files) {

            String originalFilename = file.getOriginalFilename();

            if (originalFilename == null || originalFilename.isBlank()) {
                originalFilename = "file";
            }

            String fileExtension = "";

            int dotIndex = originalFilename.lastIndexOf(".");

            if (dotIndex >= 0) {
                fileExtension = originalFilename.substring(dotIndex);
            }

            String uniqueFilename =
                    UUID.randomUUID().toString() + fileExtension;

            String s3Key = folder + uniqueFilename;

            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .contentType(file.getContentType())
                    .build();

            // No ACL because the S3 bucket does not support ACLs.
            s3Client.putObject(
                    putObjectRequest,
                    RequestBody.fromInputStream(
                            file.getInputStream(),
                            file.getSize()
                    )
            );

            // Permanent S3 object URL
            String permanentUrl = String.format(
                    "https://%s.s3.%s.amazonaws.com/%s",
                    bucketName,
                    region,
                    s3Key
            );

            MediaItem mediaItem = new MediaItem();

            mediaItem.setFilename(originalFilename);
            mediaItem.setUrl(permanentUrl);
            mediaItem.setS3Key(s3Key);
            mediaItem.setType(type);
            mediaItem.setSize(file.getSize());
            mediaItem.setContentType(file.getContentType());
            mediaItem.setUploadedAt(new Date());

            uploadedItems.add(mediaItem);
        }

        return uploadedItems;
    }

    // Delete file using S3 key
    public void deleteFile(String s3Key) {

        try {

            DeleteObjectRequest deleteObjectRequest =
                    DeleteObjectRequest.builder()
                            .bucket(bucketName)
                            .key(s3Key)
                            .build();

            s3Client.deleteObject(deleteObjectRequest);

        } catch (S3Exception e) {

            throw new RuntimeException(
                    "Failed to delete file from S3: " + e.getMessage()
            );
        }
    }

    // Upload subtopic video
    public String uploadVideo(MultipartFile file, String folderName)
            throws IOException {

        String safeFolder = (
                folderName == null
                        ? "subtopics/videos"
                        : folderName
        )
                .replace("\\", "/")
                .replace("..", "")
                .replaceAll("^/+", "")
                .replaceAll("/+$", "");

        if (safeFolder.isEmpty()) {
            safeFolder = "subtopics/videos";
        }

        String original = file.getOriginalFilename() == null
                ? "video.mp4"
                : file.getOriginalFilename();

        String safeName = original.replaceAll(
                "[^a-zA-Z0-9._-]",
                "_"
        );

        String s3Key = safeFolder
                + "/"
                + System.currentTimeMillis()
                + "-"
                + safeName;

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType(file.getContentType())
                .build();

        // Stream video instead of loading the entire file into memory.
        try (InputStream in = file.getInputStream()) {

            s3Client.putObject(
                    request,
                    RequestBody.fromInputStream(in, file.getSize())
            );
        }

        return String.format(
                "https://%s.s3.%s.amazonaws.com/%s",
                bucketName,
                region,
                s3Key
        );
    }

    // Delete S3 file using its full URL
    public boolean deleteFileByUrl(String fileUrl) {

        try {

            URI uri = URI.create(fileUrl);

            String host = uri.getHost();

            // Only delete files belonging to our S3 bucket.
            if (host == null ||
                    !host.equals(bucketName + ".s3." + region + ".amazonaws.com")) {
                return false;
            }

            String key = uri.getPath();

            if (key.startsWith("/")) {
                key = key.substring(1);
            }

            key = URLDecoder.decode(
                    key,
                    StandardCharsets.UTF_8
            );

            if (key.isBlank()) {
                return false;
            }

            deleteFile(key);

            return true;

        } catch (IllegalArgumentException e) {

            return false;
        }
    }
}
