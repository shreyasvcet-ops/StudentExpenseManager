/**
 * ============================================================================
 * Student Expense Manager - College Edition
 * File: Expense.java
 *
 * This file demonstrates key Object-Oriented Programming (OOP) concepts:
 * 1. Classes and Objects: Represents real-world transactions.
 * 2. Encapsulation: Private/protected variables with public getters and setters.
 * 3. Inheritance: Base class 'Transaction' extended by 'Expense'.
 * 4. Polymorphism / Method Overriding: getSummary() overridden in Expense.
 * 5. Method Overloading: getFormattedDetails() with different parameters.
 * 6. Constructor Overloading: Multiple constructors for flexible object creation.
 * ============================================================================
 */

// ----------------------------------------------------------------------------
// Concept: Inheritance (Base Class)
// Transaction represents common properties of any financial record.
// ----------------------------------------------------------------------------
class Transaction {
    // Protected fields accessible by subclasses (Encapsulation)
    protected int id;
    protected String title;
    protected double amount;
    protected String type; // "Income" or "Expense"
    protected String date; // Format: "YYYY-MM-DD"

    // Base Class Constructor
    public Transaction(int id, String title, double amount, String type, String date) {
        this.id = id;
        this.title = title;
        this.amount = amount;
        this.type = type;
        this.date = date;
    }

    // Public Getters (Encapsulation)
    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public double getAmount() {
        return amount;
    }

    public String getType() {
        return type;
    }

    public String getDate() {
        return date;
    }

    // Base method that can be overridden by subclasses
    public String getSummary() {
        return "[" + type + "] " + title + " : Rs." + amount + " on " + date;
    }
}

// ----------------------------------------------------------------------------
// Concept: Inheritance (Subclass)
// Expense extends Transaction by adding category-specific information.
// ----------------------------------------------------------------------------
public class Expense extends Transaction {
    // Specific field unique to Expense
    private String category;

    /**
     * Primary Constructor:
     * Initializes all fields including category using the 'super' keyword.
     */
    public Expense(int id, String title, double amount, String type, String category, String date) {
        super(id, title, amount, type, date); // Call parent class constructor
        this.category = (category == null || category.trim().isEmpty()) ? "General" : category;
    }

    /**
     * Concept: Constructor Overloading
     * Second constructor without category parameter.
     * Useful when a student does not specify a category; defaults to "General".
     */
    public Expense(int id, String title, double amount, String type, String date) {
        this(id, title, amount, type, "General", date); // Call overloaded constructor
    }

    // Getter and Setter for Category
    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * Concept: Method Overriding (Polymorphism)
     * Overrides parent getSummary() to also include category info.
     */
    @Override
    public String getSummary() {
        return super.getSummary() + " (Category: " + category + ")";
    }

    /**
     * Concept: Method Overloading (Signature 1)
     * Returns simple title and amount formatted string.
     */
    public String getFormattedDetails() {
        return title + " - Rs. " + amount + " [" + type + "]";
    }

    /**
     * Concept: Method Overloading (Signature 2)
     * Overloaded version accepting a boolean flag.
     * If showFullDetails is true, includes category and date.
     * Demonstrates compile-time polymorphism.
     */
    public String getFormattedDetails(boolean showFullDetails) {
        if (showFullDetails) {
            return title + " - Rs. " + amount + " [" + type + " | Category: " + category + " | Date: " + date + "]";
        }
        return getFormattedDetails();
    }

    /**
     * Converts this Expense object to a single line for text-file storage.
     * Format: id|title|amount|type|category|date
     */
    public String toFileString() {
        // Sanitize any '|' characters to avoid corrupting file delimiter
        String safeTitle = title.replace("|", "/");
        String safeCategory = category.replace("|", "/");
        return id + "|" + safeTitle + "|" + amount + "|" + type + "|" + safeCategory + "|" + date;
    }

    /**
     * Parses a pipe-separated line from expenses.txt into an Expense object.
     * Demonstrates string splitting and exception handling.
     */
    public static Expense fromFileString(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }

        try {
            String[] tokens = line.split("\\|", -1);
            if (tokens.length >= 6) {
                int id = Integer.parseInt(tokens[0].trim());
                String title = tokens[1].trim();
                double amount = Double.parseDouble(tokens[2].trim());
                String type = tokens[3].trim();
                String category = tokens[4].trim();
                String date = tokens[5].trim();
                return new Expense(id, title, amount, type, category, date);
            }
        } catch (Exception e) {
            System.err.println("Error parsing line: " + line + " -> " + e.getMessage());
        }
        return null;
    }

    /**
     * Converts the Expense object to a simple JSON string.
     * Eliminates the need for external third-party JSON libraries.
     */
    public String toJson() {
        return String.format(
            "{\"id\":%d,\"title\":\"%s\",\"amount\":%.2f,\"type\":\"%s\",\"category\":\"%s\",\"date\":\"%s\"}",
            id,
            escapeJson(title),
            amount,
            escapeJson(type),
            escapeJson(category),
            escapeJson(date)
        );
    }

    /**
     * Simple JSON string escaping helper.
     */
    private static String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\b", "\\b")
                    .replace("\f", "\\f")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
    }
}
