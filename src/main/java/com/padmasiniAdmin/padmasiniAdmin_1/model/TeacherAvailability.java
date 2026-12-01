package com.padmasiniAdmin.padmasiniAdmin_1.model;   // -> model/

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "teacher_availability")
public class TeacherAvailability {

    public static class Slot {
        public String day;        // "Monday" ... "Sunday"
        public String startTime;  // "HH:mm" (24h)
        public String endTime;    // "HH:mm"
    }

    @Id
    public String id;

    @Indexed(unique = true)       // one availability record per teacher
    public String teacherId;
    public String teacherName;
    public String phone;
    public String email;
    public boolean standalone;   // true = added on the availability page (no login account)

    public List<String> subjects = new ArrayList<>();
    public List<Slot> slots = new ArrayList<>();
    public double weeklyHours;    // calculated on the server
    public String notes;
    public String resumeName;        // null = no resume uploaded
    public long resumeSize;
    public Instant resumeUploadedAt;
    public Instant updatedAt;
}