package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.time.LocalDate;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Produces numbers like PLF/26-27/00046 (Indian financial year Apr-Mar).
 * The counter lives in the "counters" collection: { _id: "invoice-26-27", seq: 45 }.
 * To continue after your existing website invoices, insert that document with your last number.
 */
@Service
public class InvoiceNumberService {

    private final MongoTemplate mongo;

    @Value("${app.invoice.prefix:PLF}")
    private String prefix;

    public InvoiceNumberService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public String next(LocalDate date) {
        int startYear = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        String fy = String.format("%02d-%02d", startYear % 100, (startYear + 1) % 100);

        Document doc = mongo.findAndModify(
                Query.query(Criteria.where("_id").is("invoice-" + fy)),
                new Update().inc("seq", 1),
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                Document.class,
                "counters");

        int seq = ((Number) doc.get("seq")).intValue();
        return String.format("%s/%s/%05d", prefix, fy, seq);
    }
}