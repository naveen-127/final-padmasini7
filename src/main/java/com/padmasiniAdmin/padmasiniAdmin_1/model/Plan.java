package com.padmasiniAdmin.padmasiniAdmin_1.model;

import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One card under a category. */
@Document(collection = "plans")
public class Plan {
    @Id
    public String id;
    public String categoryId;

    public String title;          // "NEET 2027 🚀"
    public String imageUrl;       // optional image (URL or base64 data-URL)
    public String ribbon;         // "RECOMMENDED" / "JEE EXCELLENCE" (top badge, optional)
    public boolean highlighted;   // light-green featured card
    public String offerText;      // "FOR NEET 2027 ASPIRANTS"
    public String price;          // "₹24,999"
    public String priceUnit;      // "/ valid until NEET 2027 exam"
    public List<String> features = new ArrayList<>();
    public String note;           // "Recommended for students in Class 12th..."
    public String buttonText;     // "ENROLL" / "ENQUIRY TO ENROLL"
    public String buttonType;     // "enroll" | "enquiry"
    public int sortOrder;
    public boolean active = true;
}