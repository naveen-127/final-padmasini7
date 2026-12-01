package com.padmasiniAdmin.padmasiniAdmin_1.repository;   // -> repository/

import com.padmasiniAdmin.padmasiniAdmin_1.model.TeacherResume;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface TeacherResumeRepository extends MongoRepository<TeacherResume, String> {
    Optional<TeacherResume> findByTeacherId(String teacherId);
    void deleteByTeacherId(String teacherId);
}