package com.padmasiniAdmin.padmasiniAdmin_1.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One tab in "Choose Your Learning Plan" (NEET / JEE / Tutor / anything added later). */
@Document(collection = "plan_categories")
public class PlanCategory {
    @Id
    public String id;
    public String name;      // tab label, e.g. "NEET"
    public String heading;   // text under the tabs, e.g. "NEET SUCCESS PLANS 🎯"
    public int sortOrder;    // tab order
    public boolean active = true;
}