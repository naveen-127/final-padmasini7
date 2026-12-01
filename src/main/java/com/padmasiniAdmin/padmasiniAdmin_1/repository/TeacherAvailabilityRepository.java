package com.padmasiniAdmin.padmasiniAdmin_1.repository;   // -> repository/

import com.padmasiniAdmin.padmasiniAdmin_1.model.TeacherAvailability;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface TeacherAvailabilityRepository extends MongoRepository<TeacherAvailability, String> {
    Optional<TeacherAvailability> findByTeacherId(String teacherId);
    void deleteByTeacherId(String teacherId);
}