package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.io.InputStream;
import java.util.*;

import org.apache.poi.ss.usermodel.*;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;

@Service
public class QuestionExcelImportService {

    @Autowired
    private MongoClient mongoClient;

    // questions that belong to one existing lesson
    private static class Group {
        Document lesson;
        String lessonName;
        Document targetTest;          // null = lesson has no test yet
        String testName;
        List<Document> questions = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<Document> fresh = new ArrayList<>();
        int duplicates = 0;
    }

    public Map<String, Object> importExcel(InputStream in, String dbName, String collection,
                                           String standard, String language, String subjectFilter,
                                           int passMarks, boolean dryRun) throws Exception {

        MongoCollection<Document> col = mongoClient.getDatabase(dbName).getCollection(collection);

        // ---------- load the existing lessons (head units) of this subject ----------
        Bson lessonFilter = (standard != null && !standard.isBlank())
                ? Filters.eq("standard", standard) : new Document();
        List<Document> lessons = col.find(lessonFilter).into(new ArrayList<>());

        DataFormatter fmt = new DataFormatter();
        Map<String, Group> groups = new LinkedHashMap<>();
        Map<String, Integer> notFound = new LinkedHashMap<>();
        List<String> skipped = new ArrayList<>();
        int rowsRead = 0, matched = 0;

        // ---------- read the Excel ----------
        try (Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {          // row 0 = header
                Row row = sheet.getRow(i);
                if (row == null) continue;

                String year     = cell(fmt, row, 0);
                String lang     = cell(fmt, row, 3);
                String qno      = cell(fmt, row, 4);
                String subject  = cell(fmt, row, 5);
                String chapter  = cell(fmt, row, 6);
                String topic    = cell(fmt, row, 7);
                String question = cell(fmt, row, 8);
                String[] opts   = { cell(fmt, row, 9), cell(fmt, row, 10),
                                    cell(fmt, row, 11), cell(fmt, row, 12) };
                String letter   = cell(fmt, row, 13).toUpperCase();
                String correctText = cell(fmt, row, 14);
                String explanation = cell(fmt, row, 15);

                if (question.isEmpty()) continue;
                if (language != null && !language.isBlank() && !lang.equalsIgnoreCase(language)) continue;
                // only the subject of the page we are on
                if (subjectFilter != null && !subjectFilter.isBlank()
                        && !subject.equalsIgnoreCase(subjectFilter)) continue;
                rowsRead++;

                // correct answer
                int correctIndex = -1;
                if (letter.length() > 0) correctIndex = "ABCD".indexOf(letter.charAt(0));
                if (correctIndex < 0) {
                    for (int k = 0; k < 4; k++)
                        if (!correctText.isEmpty() && opts[k].equals(correctText)) correctIndex = k;
                }
                if (correctIndex < 0) {
                    skipped.add("Q" + qno + " (" + year + "): no valid correct answer");
                    continue;
                }

                // find the existing lesson for this chapter
                Document lesson = matchLesson(chapter, lessons);
                if (lesson == null) {
                    notFound.merge(chapter.isEmpty() ? "(empty chapter)" : chapter, 1, Integer::sum);
                    continue;
                }
                matched++;

                final Document lessonF = lesson;
                Group g = groups.computeIfAbsent(lesson.get("_id").toString(), k -> {
                    Group n = new Group();
                    n.lesson = lessonF;
                    n.lessonName = lessonF.getString("unitName");
                    return n;
                });
                if (!g.seen.add(question)) continue;                    // duplicate inside Excel

                Set<String> tags = new LinkedHashSet<>();
                for (String t : new String[]{ "NEET", year, subject, chapter, topic })
                    if (!t.isEmpty()) tags.add(t);

                g.questions.add(new Document("_id", new ObjectId())
                        .append("question", question)
                        .append("questionImages", new ArrayList<String>())
                        .append("option1", opts[0])
                        .append("option2", opts[1])
                        .append("option3", opts[2])
                        .append("option4", opts[3])
                        .append("explanation", explanation)
                        .append("solutionImages", new ArrayList<String>())
                        .append("correctIndex", correctIndex)
                        .append("rows", 0)
                        .append("cols", 0)
                        .append("tableData", new ArrayList<>())
                        .append("tags", new ArrayList<>(tags)));
            }
        }

        // ---------- decide target test + remove duplicates for each lesson ----------
        List<String> plan = new ArrayList<>();
        int toAdd = 0, duplicates = 0;

        for (Group g : groups.values()) {
            List<Document> tests = g.lesson.getList("test", Document.class, new ArrayList<>());
            String lessonNorm = norm(g.lessonName);

            for (Document t : tests)                                    // test named like the lesson
                if (lessonNorm.equals(norm(t.getString("testName")))) g.targetTest = t;
            if (g.targetTest == null && !tests.isEmpty()) g.targetTest = tests.get(0);

            g.testName = g.targetTest != null
                    ? g.targetTest.getString("testName")
                    : stripNumber(g.lessonName);

            Set<String> have = new HashSet<>();
            if (g.targetTest != null)
                for (Document q : g.targetTest.getList("questionsList", Document.class, new ArrayList<>()))
                    have.add(q.getString("question") == null ? "" : q.getString("question").trim());

            for (Document q : g.questions) {
                if (have.contains(q.getString("question").trim())) g.duplicates++;
                else g.fresh.add(q);
            }
            toAdd += g.fresh.size();
            duplicates += g.duplicates;

            plan.add(g.lessonName + "  ->  " + g.testName
                    + (g.targetTest == null ? " (new assessment)" : "")
                    + ":  +" + g.fresh.size()
                    + (g.duplicates > 0 ? "  (" + g.duplicates + " duplicates skipped)" : ""));
        }

        List<String> notFoundList = new ArrayList<>();
        for (var e : notFound.entrySet())
            notFoundList.add(e.getKey() + "  (" + e.getValue() + " questions)");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rowsRead", rowsRead);
        result.put("matched", matched);
        result.put("toAdd", toAdd);
        result.put("duplicates", duplicates);
        result.put("plan", plan);
        result.put("notFound", notFoundList);
        result.put("skipped", skipped);
        result.put("dryRun", dryRun);
        if (dryRun) return result;

        // ---------- write to Mongo ----------
        int added = 0;
        for (Group g : groups.values()) {
            if (g.fresh.isEmpty()) continue;

            if (g.targetTest == null) {
                Document newTest = new Document("testName", g.testName)
                        .append("marks", passMarks)
                        .append("subjectName", (subjectFilter == null || subjectFilter.isBlank())
                                ? collection : subjectFilter)
                        .append("unitName", g.lessonName)
                        .append("questionsList", g.fresh)
                        .append("tags", new ArrayList<>());
                col.updateOne(Filters.eq("_id", g.lesson.get("_id")), Updates.push("test", newTest));
            } else {
                col.updateOne(Filters.eq("_id", g.lesson.get("_id")),
                        Updates.pushEach("test.$[t].questionsList", g.fresh),
                        new UpdateOptions().arrayFilters(
                                List.of(Filters.eq("t.testName", g.testName))));
            }
            added += g.fresh.size();
        }

        result.put("added", added);
        return result;
    }

    // ---------------- helpers ----------------

    /** "12.KINETIC THEORY" and "Kinetic Theory" -> "kinetic theory" */
    private String norm(String s) {
        if (s == null) return "";
        String x = s.toLowerCase().replace("&", " and ");
        x = x.replaceFirst("^\\s*\\d+(\\.\\d+)*\\s*[.)\\-:]?\\s*", "");   // leading lesson number
        x = x.replaceAll("[^a-z0-9]+", " ").trim();
        return x;
    }

    private String stripNumber(String s) {
        String x = s.replaceFirst("^\\s*\\d+(\\.\\d+)*\\s*[.)\\-:]?\\s*", "").trim();
        return x.isEmpty() ? s : x;
    }

    private Document matchLesson(String chapter, List<Document> lessons) {
        String c = norm(chapter);
        if (c.isEmpty()) return null;

        // 1) exact match (ignoring number, case, symbols)
        for (Document l : lessons)
            if (c.equals(norm(l.getString("unitName")))) return l;

        // 2) partial match, only when exactly one lesson fits
        Document found = null;
        int count = 0;
        for (Document l : lessons) {
            String n = norm(l.getString("unitName"));
            if (n.length() >= 5 && c.length() >= 5 && (n.contains(c) || c.contains(n))) {
                found = l;
                count++;
            }
        }
        return count == 1 ? found : null;
    }

    private String cell(DataFormatter fmt, Row row, int idx) {
        Cell c = row.getCell(idx);
        return c == null ? "" : fmt.formatCellValue(c).trim();
    }
}