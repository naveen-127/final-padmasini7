package com.padmasiniAdmin.padmasiniAdmin_1.model;   // -> model/

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

// The PDF bytes live in their own collection so the availability list stays light.
@Document(collection = "teacher_resumes")
public class TeacherResume {
    @Id
    public String id;

    @Indexed(unique = true)
    public String teacherId;
    public String fileName;
    public byte[] data;
    public Instant uploadedAt;
}