package com.padmasiniAdmin.padmasiniAdmin_1.controller;

import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.padmasiniAdmin.padmasiniAdmin_1.service.LessonAccessService;

/** Admin: unlock / lock all lessons of a student (role "tester"). */
// Copy the same origins list your other working controllers use
@CrossOrigin(
        origins = { "http://localhost:5173", "https://YOUR-ADMIN-SITE-DOMAIN" },
        allowCredentials = "true"
)
@RestController
@RequestMapping("/api/lesson-access")
public class LessonAccessController {

    private final LessonAccessService service;

    public LessonAccessController(LessonAccessService service) {
        this.service = service;
    }

    public static class UnlockReq {
        public Boolean unlocked;
    }

    @GetMapping
    public ResponseEntity<?> list() {
        try {
            return ResponseEntity.ok(service.list());
        } catch (Exception e) {
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, e);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> setUnlocked(@PathVariable String id, @RequestBody UnlockReq r) {
        try {
            if (r == null || r.unlocked == null) {
                throw new IllegalArgumentException("\"unlocked\" (true or false) is required");
            }
            return ResponseEntity.ok(service.setUnlocked(id, r.unlocked));
        } catch (NoSuchElementException e) {
            return fail(HttpStatus.NOT_FOUND, e);
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    private ResponseEntity<?> fail(HttpStatus status, Exception e) {
        return ResponseEntity.status(status)
                .body(Map.of("status", "fail", "message", String.valueOf(e.getMessage())));
    }
}