package com.padmasiniAdmin.padmasiniAdmin_1.controller.Video;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.padmasiniAdmin.padmasiniAdmin_1.service.S3Service;

@RestController
@RequestMapping("/api/subtopic-video")
public class SubtopicVideoController {

    @Autowired
    private S3Service s3Service;

    // POST /api/subtopic-video/upload  (multipart: file, folderName)
    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadVideo(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "folderName", defaultValue = "subtopics/videos") String folderName) {

        try {
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "No file received"));
            }

            String contentType = file.getContentType();
            if (contentType == null || !contentType.toLowerCase().startsWith("video/")) {
                return ResponseEntity.badRequest().body(Map.of("error", "Only video files are allowed"));
            }

            String fileUrl = s3Service.uploadVideo(file, folderName);
            return ResponseEntity.ok(Map.of("fileUrl", fileUrl));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }

    // DELETE /api/subtopic-video/delete-file  (json: { "fileUrl": "https://..." })
    @DeleteMapping("/delete-file")
    public ResponseEntity<Map<String, Object>> deleteVideo(@RequestBody Map<String, String> body) {
        try {
            String fileUrl = body.get("fileUrl");
            if (fileUrl == null || fileUrl.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "fileUrl is required"));
            }

            boolean deleted = s3Service.deleteFileByUrl(fileUrl);
            return ResponseEntity.ok(Map.of("status", deleted ? "deleted" : "skipped"));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }
}