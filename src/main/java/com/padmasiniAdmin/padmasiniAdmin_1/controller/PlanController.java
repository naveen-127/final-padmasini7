package com.padmasiniAdmin.padmasiniAdmin_1.controller;

import com.padmasiniAdmin.padmasiniAdmin_1.model.Plan;
import com.padmasiniAdmin.padmasiniAdmin_1.model.PlanCategory;
import com.padmasiniAdmin.padmasiniAdmin_1.repository.PlanCategoryRepository;
import com.padmasiniAdmin.padmasiniAdmin_1.repository.PlanRepository;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

/**
 * Same base path as your other controllers (frontend calls  API_BASE_URL + "/plans/...").
 * Response shape matches the rest of the app: { status: "pass" | "failed", message, ... }
 */
@RestController
@RequestMapping("/api")   // <-- change/remove if your other controllers use a different prefix
public class PlanController {

    private final PlanCategoryRepository categoryRepo;
    private final PlanRepository planRepo;

    public PlanController(PlanCategoryRepository categoryRepo, PlanRepository planRepo) {
        this.categoryRepo = categoryRepo;
        this.planRepo = planRepo;
    }

    private static Map<String, Object> pass(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("status", "pass");
        m.put("message", msg);
        return m;
    }

    private static Map<String, Object> fail(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("status", "failed");
        m.put("message", msg);
        return m;
    }

    /* ───────────── PUBLIC: used by the student website ─────────────
       Returns [{ id, name, heading, plans:[...] }] — active only, already sorted.
       Make sure this URL is permitted without login in your security config. */
    @GetMapping("/plans/catalog")
    public List<Map<String, Object>> catalog() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (PlanCategory c : categoryRepo.findAll(Sort.by("sortOrder"))) {
            if (!c.active) continue;
            List<Plan> plans = new ArrayList<>();
            for (Plan p : planRepo.findByCategoryIdOrderBySortOrderAsc(c.id)) {
                if (p.active) plans.add(p);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id);
            m.put("name", c.name);
            m.put("heading", c.heading);
            m.put("plans", plans);
            out.add(m);
        }
        return out;
    }

    /* ───────────── ADMIN: categories (the tabs) ───────────── */
    @GetMapping("/plans/categories")
    public List<PlanCategory> categories() {
        return categoryRepo.findAll(Sort.by("sortOrder"));
    }

    @PostMapping("/plans/categories")
    public Map<String, Object> addCategory(@RequestBody PlanCategory c) {
        if (c.name == null || c.name.trim().isEmpty()) return fail("Category name is required");
        c.id = null;
        c.name = c.name.trim();
        c.sortOrder = (int) categoryRepo.count();
        categoryRepo.save(c);
        return pass("Category added");
    }

    @PutMapping("/plans/categories/{id}")
    public Map<String, Object> updateCategory(@PathVariable String id, @RequestBody PlanCategory body) {
        return categoryRepo.findById(id).map(c -> {
            if (body.name != null && !body.name.trim().isEmpty()) c.name = body.name.trim();
            c.heading = body.heading;
            c.active = body.active;
            categoryRepo.save(c);
            return pass("Category updated");
        }).orElse(fail("Category not found"));
    }

    @DeleteMapping("/plans/categories/{id}")
    public Map<String, Object> deleteCategory(@PathVariable String id) {
        if (!categoryRepo.existsById(id)) return fail("Category not found");
        planRepo.deleteByCategoryId(id);   // remove its cards too
        categoryRepo.deleteById(id);
        return pass("Category and its plans deleted");
    }

    /* ───────────── ADMIN: plans (the cards) ───────────── */
    @GetMapping("/plans")
    public List<Plan> plans(@RequestParam String categoryId) {
        return planRepo.findByCategoryIdOrderBySortOrderAsc(categoryId);
    }

    @PostMapping("/plans")
    public Map<String, Object> addPlan(@RequestBody Plan p) {
        if (p.categoryId == null || !categoryRepo.existsById(p.categoryId)) return fail("Choose a valid category");
        if (p.title == null || p.title.trim().isEmpty()) return fail("Plan title is required");
        p.id = null;
        p.sortOrder = planRepo.findByCategoryIdOrderBySortOrderAsc(p.categoryId).size();
        planRepo.save(p);
        return pass("Plan added");
    }

    @PutMapping("/plans/{id}")
    public Map<String, Object> updatePlan(@PathVariable String id, @RequestBody Plan body) {
        return planRepo.findById(id).map(p -> {
            body.id = p.id;
            body.categoryId = p.categoryId;   // card can't be moved by accident
            body.sortOrder = p.sortOrder;
            planRepo.save(body);
            return pass("Plan updated");
        }).orElse(fail("Plan not found"));
    }

    @DeleteMapping("/plans/{id}")
    public Map<String, Object> deletePlan(@PathVariable String id) {
        if (!planRepo.existsById(id)) return fail("Plan not found");
        planRepo.deleteById(id);
        return pass("Plan deleted");
    }
}