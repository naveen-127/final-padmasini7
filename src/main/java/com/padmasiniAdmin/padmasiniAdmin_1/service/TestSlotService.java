package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;

/**
 * Admin CRUD for the "testSlots" collection. Document shape (unchanged, so the student
 * website that books slots keeps working):
 *   { date: "2026-12-14", startTime: "10:00", endTime: "12:00",
 *     capacity: 50, active: true, bookedCount: 1 }
 * bookedCount is owned by the booking flow; the admin never edits it here.
 */
@Service
public class TestSlotService {

    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    @Autowired
    private MongoClient mongoClient;

    // the database that holds testSlots (change in application.properties if it is different)
    @Value("${app.testslots.database:studentUsers}")
    private String databaseName;

    @Value("${app.testslots.collection:testSlots}")
    private String collectionName;

    private MongoCollection<Document> col() {
        return mongoClient.getDatabase(databaseName).getCollection(collectionName);
    }

    // ── read ────────────────────────────────────────────────────────────────
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Document d : col().find().sort(Sorts.ascending("date", "startTime"))) {
            out.add(toMap(d));
        }
        return out;
    }

    // ── create ──────────────────────────────────────────────────────────────
    public Map<String, Object> create(String date, String startTime, String endTime,
                                      Integer capacity, Boolean active) {
        validate(date, startTime, endTime, capacity);
        if (exists(date, startTime, endTime, null)) {
            throw new IllegalArgumentException("A slot with the same date and time already exists");
        }

        Document d = new Document()
                .append("date", date)
                .append("startTime", startTime)
                .append("endTime", endTime)
                .append("capacity", capacity)
                .append("active", active == null || active)
                .append("bookedCount", 0);
        col().insertOne(d);
        return toMap(d);
    }

    // ── update ──────────────────────────────────────────────────────────────
    public Map<String, Object> update(String id, String date, String startTime, String endTime,
                                      Integer capacity, Boolean active) {
        validate(date, startTime, endTime, capacity);

        Document existing = col().find(idFilter(id)).first();
        if (existing == null) throw new NoSuchElementException("Slot not found");

        int booked = num(existing.get("bookedCount"));
        if (capacity < booked) {
            throw new IllegalArgumentException(
                    "Capacity cannot be less than the " + booked + " seat(s) already booked");
        }
        if (exists(date, startTime, endTime, idFilter(id))) {
            throw new IllegalArgumentException("A slot with the same date and time already exists");
        }

        col().updateOne(idFilter(id), Updates.combine(
                Updates.set("date", date),
                Updates.set("startTime", startTime),
                Updates.set("endTime", endTime),
                Updates.set("capacity", capacity),
                Updates.set("active", active == null || active)));

        return toMap(col().find(idFilter(id)).first());
    }

    // ── delete ──────────────────────────────────────────────────────────────
    public void delete(String id, boolean force) {
        Document existing = col().find(idFilter(id)).first();
        if (existing == null) throw new NoSuchElementException("Slot not found");

        int booked = num(existing.get("bookedCount"));
        if (booked > 0 && !force) {
            throw new IllegalStateException(
                    "This slot already has " + booked + " booking(s). Confirm to delete it anyway.");
        }
        col().deleteOne(idFilter(id));
    }

    // ── helpers ─────────────────────────────────────────────────────────────
    private void validate(String date, String start, String end, Integer capacity) {
        if (date == null || !DATE.matcher(date).matches())
            throw new IllegalArgumentException("Date is required (yyyy-MM-dd)");
        if (start == null || !TIME.matcher(start).matches())
            throw new IllegalArgumentException("Start time is required (HH:mm)");
        if (end == null || !TIME.matcher(end).matches())
            throw new IllegalArgumentException("End time is required (HH:mm)");
        if (end.compareTo(start) <= 0)
            throw new IllegalArgumentException("End time must be after the start time");
        if (capacity == null || capacity < 1 || capacity > 100000)
            throw new IllegalArgumentException("Capacity must be a whole number of at least 1");
    }

    private boolean exists(String date, String start, String end, Bson excludeId) {
        Bson f = Filters.and(
                Filters.eq("date", date),
                Filters.eq("startTime", start),
                Filters.eq("endTime", end));
        if (excludeId != null) f = Filters.and(f, Filters.not(excludeId));
        return col().countDocuments(f) > 0;
    }

    private static Bson idFilter(String id) {
        return Filters.eq("_id", ObjectId.isValid(id) ? new ObjectId(id) : id);
    }

    private static int num(Object o) {
        return o instanceof Number n ? n.intValue() : 0;
    }

    private static Map<String, Object> toMap(Document d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(d.get("_id")));
        m.put("date", d.getString("date"));
        m.put("startTime", d.getString("startTime"));
        m.put("endTime", d.getString("endTime"));
        m.put("capacity", num(d.get("capacity")));
        m.put("active", !Boolean.FALSE.equals(d.get("active")));
        m.put("bookedCount", num(d.get("bookedCount")));
        return m;
    }
}