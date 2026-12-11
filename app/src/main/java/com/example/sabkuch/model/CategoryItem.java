package com.example.sabkuch.model;

public class CategoryItem {
    public final String id;
    public final String label;

    public CategoryItem(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public static String getDisplayName(String categoryId) {
        if (categoryId == null) return "सभी";
        switch (categoryId) {
            case "song":
                return "लोकगीत";
            case "drama":
                return "नाटक";
            case "comedy":
                return "हास्य";
            case "story":
                return "कहानी";
            case "culture":
                return "संस्कृति";
            default:
                return categoryId;
        }
    }
}
