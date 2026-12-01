package com.padmasiniAdmin.padmasiniAdmin_1.repository;

import com.padmasiniAdmin.padmasiniAdmin_1.model.Plan;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PlanRepository extends MongoRepository<Plan, String> {
    List<Plan> findByCategoryIdOrderBySortOrderAsc(String categoryId);
    void deleteByCategoryId(String categoryId);
}