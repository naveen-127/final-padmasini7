package com.padmasiniAdmin.padmasiniAdmin_1.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.padmasiniAdmin.padmasiniAdmin_1.service.QuestionExcelImportService;

@RestController
@RequestMapping("/api")
public class QuestionExcelImportController {

    @Autowired
    private QuestionExcelImportService importService;

    @PostMapping(value = "/importQuestionsExcel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> importQuestions(
            @RequestParam("file") MultipartFile file,
            @RequestParam("dbname") String dbname,
            @RequestParam("subjectName") String subjectName,
            @RequestParam(value = "standard", required = false) String standard,
            @RequestParam(value = "language", defaultValue = "English") String language,
            @RequestParam(value = "subjectFilter", required = false) String subjectFilter,
            @RequestParam(value = "passMarks", defaultValue = "100") int passMarks,
            @RequestParam(value = "dryRun", defaultValue = "true") boolean dryRun) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "File is empty"));
            }
            Map<String, Object> result = importService.importExcel(
                    file.getInputStream(), dbname, subjectName, standard,
                    language, subjectFilter, passMarks, dryRun);
            result.put("status", "success");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, Object> err = new HashMap<>();
            err.put("status", "error");
            err.put("message", e.getMessage());
            return ResponseEntity.status(500).body(err);
        }
    }
}