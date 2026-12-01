package com.padmasiniAdmin.padmasiniAdmin_1.service;

import com.padmasiniAdmin.padmasiniAdmin_1.model.TeacherAvailability;
import com.padmasiniAdmin.padmasiniAdmin_1.model.TeacherResume;
import com.padmasiniAdmin.padmasiniAdmin_1.repository.TeacherResumeRepository;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import com.padmasiniAdmin.padmasiniAdmin_1.repository.TeacherAvailabilityRepository;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class TeacherAvailabilityService {

    private static final Set<String> DAYS = Set.of(
        "Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday");

    private static final long MAX_RESUME_BYTES = 5L * 1024 * 1024;   // 5 MB

    private final TeacherAvailabilityRepository repo;
    private final TeacherResumeRepository resumeRepo;

    public TeacherAvailabilityService(TeacherAvailabilityRepository repo, TeacherResumeRepository resumeRepo) {
        this.repo = repo;
        this.resumeRepo = resumeRepo;
    }

    public List<TeacherAvailability> findAll() { return repo.findAll(); }

    public Optional<TeacherAvailability> find(String teacherId) { return repo.findByTeacherId(teacherId); }

    /** New teacher added directly on the availability page (separate from Manage Staff). */
    public TeacherAvailability create(TeacherAvailability in) {
        if (in.teacherName == null || in.teacherName.isBlank())
            throw new IllegalArgumentException("Teacher name is required");
        TeacherAvailability doc = new TeacherAvailability();
        doc.teacherId = "manual-" + UUID.randomUUID();
        doc.standalone = true;
        return apply(doc, in);
    }

    /** Create or update availability for an existing id (staff teacher or standalone teacher). */
    public TeacherAvailability save(String teacherId, TeacherAvailability in) {
        TeacherAvailability doc = repo.findByTeacherId(teacherId).orElseGet(TeacherAvailability::new);
        doc.teacherId = teacherId;
        return apply(doc, in);
    }

    public void delete(String teacherId) {
        resumeRepo.deleteByTeacherId(teacherId);
        repo.deleteByTeacherId(teacherId);
    }

    /* ───── Resume (PDF only, max 5 MB) ───── */

    public TeacherAvailability saveResume(String teacherId, MultipartFile file) {
        TeacherAvailability doc = repo.findByTeacherId(teacherId)
            .orElseThrow(() -> new IllegalArgumentException("Save the teacher first"));
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a PDF file");
        if (file.getSize() > MAX_RESUME_BYTES) throw new IllegalArgumentException("Resume must be 5 MB or smaller");

        byte[] data;
        try { data = file.getBytes(); }
        catch (IOException e) { throw new IllegalArgumentException("Could not read the file"); }
        // real PDFs start with "%PDF" - do not trust the file extension alone
        if (data.length < 4 || data[0] != '%' || data[1] != 'P' || data[2] != 'D' || data[3] != 'F')
            throw new IllegalArgumentException("Only PDF files are allowed");

        String name = file.getOriginalFilename() == null ? "resume.pdf" : file.getOriginalFilename();
        name = name.replaceAll("[\\r\\n\"\\\\/]", "_");

        TeacherResume r = resumeRepo.findByTeacherId(teacherId).orElseGet(TeacherResume::new);
        r.teacherId = teacherId;
        r.fileName = name;
        r.data = data;
        r.uploadedAt = Instant.now();
        resumeRepo.save(r);

        doc.resumeName = name;
        doc.resumeSize = data.length;
        doc.resumeUploadedAt = r.uploadedAt;
        return repo.save(doc);
    }

    public Optional<TeacherResume> getResume(String teacherId) { return resumeRepo.findByTeacherId(teacherId); }

    public void deleteResume(String teacherId) {
        resumeRepo.deleteByTeacherId(teacherId);
        repo.findByTeacherId(teacherId).ifPresent(d -> {
            d.resumeName = null;
            d.resumeSize = 0;
            d.resumeUploadedAt = null;
            repo.save(d);
        });
    }

    private TeacherAvailability apply(TeacherAvailability doc, TeacherAvailability in) {
        List<TeacherAvailability.Slot> slots = in.slots == null ? new ArrayList<>() : in.slots;
        double total = 0;
        Map<String, List<LocalTime[]>> byDay = new HashMap<>();

        for (TeacherAvailability.Slot s : slots) {
            if (s.day == null || !DAYS.contains(s.day))
                throw new IllegalArgumentException("Invalid day: " + s.day);
            LocalTime start, end;
            try { start = LocalTime.parse(s.startTime); end = LocalTime.parse(s.endTime); }
            catch (Exception e) { throw new IllegalArgumentException("Time must be HH:mm"); }
            if (!end.isAfter(start))
                throw new IllegalArgumentException(s.day + ": end time must be after start time");
            for (LocalTime[] other : byDay.computeIfAbsent(s.day, k -> new ArrayList<>()))
                if (start.isBefore(other[1]) && end.isAfter(other[0]))
                    throw new IllegalArgumentException(s.day + ": time slots overlap");
            byDay.get(s.day).add(new LocalTime[]{start, end});
            total += ChronoUnit.MINUTES.between(start, end) / 60.0;
        }

        doc.teacherName = in.teacherName;
        doc.phone = in.phone;
        doc.email = in.email;
        doc.subjects = in.subjects == null ? new ArrayList<>() : in.subjects;
        doc.slots = slots;
        doc.notes = in.notes;
        doc.weeklyHours = Math.round(total * 100.0) / 100.0;
        doc.updatedAt = Instant.now();
        return repo.save(doc);
    }
}