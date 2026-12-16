package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;

/**
 * Lets the admin unlock / lock all lessons of a student.
 *   unlocked  = the student document has  role: "tester"
 *   locked    = the student document has NO role field
 * Only the "tester" role is ever added or removed here; any other role is left untouched.
 */
@Service
public class LessonAccessService {

    private static final String TESTER = "tester";

    @Autowired
    private MongoClient mongoClient;

    // where the student documents live (change in application.properties if different)
    @Value("${app.students.database:studentUsers}")
    private String databaseName;

    @Value("${app.students.collection:studentUserDetail}")
    private String collectionName;

    private MongoCollection<Document> col() {
        return mongoClient.getDatabase(databaseName).getCollection(collectionName);
    }

    // ── list all students (only the fields the page needs; no passwords) ─────
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Document d : col().find()
                .projection(Projections.include(
                        "firstname", "lastname", "email", "mobile", "role", "plan", "planLabel", "endDate"))
                .sort(Sorts.descending("_id"))) {
            out.add(toMap(d));
        }
        return out;
    }

    // ── unlock (set role=tester) / lock (remove role=tester) ─────────────────
    public Map<String, Object> setUnlocked(String id, boolean unlocked) {
        Document existing = col().find(idFilter(id)).projection(Projections.include("role")).first();
        if (existing == null) throw new NoSuchElementException("Student not found");

        String role = str(existing.get("role"));

        if (unlocked) {
            if (!role.isEmpty() && !TESTER.equals(role)) {
                throw new IllegalStateException(
                        "This student already has the role \"" + role + "\". It was not changed.");
            }
            col().updateOne(idFilter(id), Updates.set("role", TESTER));
        } else {
            if (!role.isEmpty() && !TESTER.equals(role)) {
                throw new IllegalStateException(
                        "This student has the role \"" + role + "\", not tester. It was not changed.");
            }
            if (TESTER.equals(role)) {
                col().updateOne(idFilter(id), Updates.unset("role"));
            }
        }

        Document fresh = col().find(idFilter(id))
                .projection(Projections.include(
                        "firstname", "lastname", "email", "mobile", "role", "plan", "planLabel", "endDate"))
                .first();
        return toMap(fresh);
    }

    // ── helpers ──────────────────────────────────────────────────────────────
    private static Bson idFilter(String id) {
        return Filters.eq("_id", ObjectId.isValid(id) ? new ObjectId(id) : id);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static Map<String, Object> toMap(Document d) {
        String role = str(d.get("role"));
        String first = str(d.get("firstname"));
        String last = str(d.get("lastname"));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(d.get("_id")));
        m.put("name", (first + " " + last).trim());
        m.put("email", str(d.get("email")));
        m.put("mobile", str(d.get("mobile")));
        m.put("plan", str(d.get("plan")));
        m.put("planLabel", str(d.get("planLabel")));
        m.put("endDate", str(d.get("endDate")));
        m.put("role", role);
        m.put("unlocked", TESTER.equals(role));
        return m;
    }
}