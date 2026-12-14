package com.padmasiniAdmin.padmasiniAdmin_1.controller;

import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.padmasiniAdmin.padmasiniAdmin_1.service.TestSlotService;

/** Admin: add / edit / delete the test slots students can book. */
@RestController
@RequestMapping("/api/test-slots")
public class TestSlotController {

    private final TestSlotService service;

    public TestSlotController(TestSlotService service) {
        this.service = service;
    }

    public static class SlotReq {
        public String date;        // yyyy-MM-dd
        public String startTime;   // HH:mm
        public String endTime;     // HH:mm
        public Integer capacity;
        public Boolean active;
    }

    @GetMapping
    public ResponseEntity<?> list() {
        try {
            return ResponseEntity.ok(service.list());
        } catch (Exception e) {
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, e);
        }
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody SlotReq r) {
        try {
            return ResponseEntity.ok(service.create(r.date, r.startTime, r.endTime, r.capacity, r.active));
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody SlotReq r) {
        try {
            return ResponseEntity.ok(service.update(id, r.date, r.startTime, r.endTime, r.capacity, r.active));
        } catch (NoSuchElementException e) {
            return fail(HttpStatus.NOT_FOUND, e);
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id,
                                    @RequestParam(defaultValue = "false") boolean force) {
        try {
            service.delete(id, force);
            return ResponseEntity.ok(Map.of("status", "pass"));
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