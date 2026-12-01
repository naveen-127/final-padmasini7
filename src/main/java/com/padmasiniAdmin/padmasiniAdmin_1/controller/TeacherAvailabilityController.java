package com.padmasiniAdmin.padmasiniAdmin_1.controller;

import com.padmasiniAdmin.padmasiniAdmin_1.model.TeacherAvailability;
import com.padmasiniAdmin.padmasiniAdmin_1.service.TeacherAvailabilityService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/teacher-availability")
public class TeacherAvailabilityController {

    private final TeacherAvailabilityService service;

    public TeacherAvailabilityController(TeacherAvailabilityService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<?> all() { return ResponseEntity.ok(service.findAll()); }

    @GetMapping("/{teacherId}")
    public ResponseEntity<?> one(@PathVariable String teacherId) {
        return service.find(teacherId).<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(404).body(Map.of("message", "Not found")));
    }

    // NEW: add a teacher directly on the availability page
    @PostMapping
    public ResponseEntity<?> create(@RequestBody TeacherAvailability body) {
        try { return ResponseEntity.ok(service.create(body)); }
        catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/{teacherId}")
    public ResponseEntity<?> save(@PathVariable String teacherId, @RequestBody TeacherAvailability body) {
        try { return ResponseEntity.ok(service.save(teacherId, body)); }
        catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ── Resume PDF ──
    @PostMapping(value = "/{teacherId}/resume", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadResume(@PathVariable String teacherId, @RequestParam("file") MultipartFile file) {
        try { return ResponseEntity.ok(service.saveResume(teacherId, file)); }
        catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/{teacherId}/resume")
    public ResponseEntity<?> resume(@PathVariable String teacherId) {
        return service.getResume(teacherId).<ResponseEntity<?>>map(r -> ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(r.fileName).build().toString())
                .body(r.data))
            .orElse(ResponseEntity.status(404).body(Map.of("message", "No resume")));
    }

    @DeleteMapping("/{teacherId}/resume")
    public ResponseEntity<?> deleteResume(@PathVariable String teacherId) {
        service.deleteResume(teacherId);
        return ResponseEntity.ok(Map.of("message", "Resume removed"));
    }

    @DeleteMapping("/{teacherId}")
    public ResponseEntity<?> delete(@PathVariable String teacherId) {
        service.delete(teacherId);
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }
}