package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Structured payment/debt page compatible with the legacy frontend contract. */
public final class PaymentSnapshot {
    public static final class Document {
        private final String label;
        private final String path;
        Document(String label, String path) { this.label = label; this.path = path; }
        public String label() { return label; }
        public String path() { return path; }
    }
    public static final class Item {
        private final String id, title, amount, detailPath;
        private final Map<String, String> fields;
        private final List<Document> documents;
        Item(String id, String title, String amount, Map<String, String> fields,
                String detailPath, List<Document> documents) {
            this.id = id; this.title = title; this.amount = amount; this.detailPath = detailPath;
            this.fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
            this.documents = Collections.unmodifiableList(new ArrayList<>(documents));
        }
        public String id() { return id; }
        public String title() { return title; }
        public String amount() { return amount; }
        public Map<String, String> fields() { return fields; }
        public String detailPath() { return detailPath; }
        public List<Document> documents() { return documents; }
    }
    private final List<Item> items;
    private final List<Document> documents;
    private final String detailPath, notice;
    PaymentSnapshot(List<Item> items, List<Document> documents, String detailPath, String notice) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.documents = Collections.unmodifiableList(new ArrayList<>(documents));
        this.detailPath = detailPath; this.notice = notice;
    }
    public List<Item> items() { return items; }
    public List<Document> documents() { return documents; }
    public String detailPath() { return detailPath; }
    public String notice() { return notice; }
}
