package com.padmasiniAdmin.padmasiniAdmin_1.repository;

import com.padmasiniAdmin.padmasiniAdmin_1.model.PlanCategory;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PlanCategoryRepository extends MongoRepository<PlanCategory, String> {
}