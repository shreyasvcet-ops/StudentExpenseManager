import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * ============================================================================
 * Student Expense Manager - College Edition
 * File: Main.java
 *
 * This class serves as the core backend of the application:
 * 1. Hosts a built-in Java HTTP Server (no Tomcat, Spring, or Node.js needed).
 * 2. Serves static frontend assets (HTML, CSS, JavaScript).
 * 3. Provides RESTful API endpoints for transactions (GET, POST, DELETE).
 * 4. Manages persistent storage in 'Data/expenses.txt' using basic File I/O.
 * 5. Demonstrates Java Exception Handling (try-catch, try-with-resources).
 * 6. Demonstrates Method Overloading for adding transactions.
 * ============================================================================
 */
public class Main {

    // Server Port configuration
    public static final int PORT = 8080;

    // In-memory list of expenses (thread-safe operations with synchronized blocks)
    private static final List<Expense> expenses = new ArrayList<>();

    // File references for frontend and persistent data storage
    private static File frontendDir;
    private static File dataFile;

    public static void main(String[] args) {
        System.out.println("==================================================");
        System.out.println("  Student Expense Manager - Starting Server...   ");
        System.out.println("==================================================");

        // 1. Locate directories for Frontend and Data storage
        resolveDirectories();

        // 2. Load existing transactions from Data/expenses.txt
        loadExpensesFromFile();

        // 3. Initialize Java's built-in HTTP server with dynamic port fallback
        int port = 8080;
        HttpServer server = null;
        while (port <= 8090) {
            try {
                server = HttpServer.create(new InetSocketAddress(port), 0);
                break; // Successfully bound to port
            } catch (IOException e) {
                System.out.println("Port " + port + " is in use. Trying port " + (port + 1) + "...");
                port++;
            }
        }

        if (server == null) {
            System.err.println("Fatal Error: Could not bind to any port between 8080 and 8090.");
            return;
        }

        try {
            // Context 1: API endpoint for managing transactions
            // Handles GET (fetch all), POST (add new), DELETE (remove)
            server.createContext("/api/transactions", new TransactionApiHandler());

            // Context 2: Alternate POST endpoint for deleting transactions
            // Ensures maximum browser compatibility for delete actions
            server.createContext("/api/transactions/delete", new DeleteApiHandler());

            // Context 3: Static file handler for serving HTML, CSS, and JS
            server.createContext("/", new StaticFileHandler());

            // Use a multi-threaded executor to handle multiple HTTP requests concurrently
            server.setExecutor(Executors.newFixedThreadPool(10));

            server.start();

            String appUrl = "http://localhost:" + port;
            System.out.println(">> Server successfully started!");
            System.out.println(">> Open your browser at: " + appUrl);
            System.out.println(">> Press Ctrl+C in this console to stop the server.");
            System.out.println("==================================================");

            // Automatically open default web browser for the student
            try {
                if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                    java.awt.Desktop.getDesktop().browse(new java.net.URI(appUrl));
                } else {
                    new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", appUrl).start();
                }
            } catch (Exception e) {
                // If browser launch fails in headless environment, URL is already clearly printed
            }

        } catch (Exception e) {
            System.err.println("Fatal Error while configuring server: " + e.getMessage());
        }
    }

    /**
     * Resolves the Frontend folder and Data/expenses.txt file paths.
     * Works seamlessly whether run from project root, bin folder, or VS Code.
     */
    private static void resolveDirectories() {
        // Resolve Frontend directory
        frontendDir = new File("Frontend");
        if (!frontendDir.exists() || !frontendDir.isDirectory()) {
            frontendDir = new File("../Frontend");
        }

        // Resolve Data directory and expenses.txt file
        File dataDir = new File("Data");
        if (!dataDir.exists() || !dataDir.isDirectory()) {
            dataDir = new File("../Data");
            if (!dataDir.exists()) {
                dataDir = new File("Data");
                dataDir.mkdirs();
            }
        }
        dataFile = new File(dataDir, "expenses.txt");
        System.out.println("Frontend directory resolved to: " + frontendDir.getAbsolutePath());
        System.out.println("Data storage file resolved to:  " + dataFile.getAbsolutePath());
    }

    // ========================================================================
    // Concept: Method Overloading
    // We provide two versions of addExpense() to demonstrate compile-time
    // polymorphism and offer convenient ways to add transaction records.
    // ========================================================================

    /**
     * Method Overloading - Signature 1:
     * Accepts an already constructed Expense object.
     * Used when an Expense object has already been created and validated.
     */
    public static synchronized void addExpense(Expense expense) {
        expenses.add(expense);
        saveExpensesToFile();
    }

    /**
     * Method Overloading - Signature 2:
     * Accepts individual raw fields, automatically generates the next ID,
     * constructs a new Expense object, and delegates to Signature 1.
     *
     * Why this exists: Callers can directly pass values (e.g., from a test or form)
     * without manually instantiating the Expense object and calculating IDs.
     */
    public static synchronized void addExpense(String title, double amount, String type, String category, String date) {
        int nextId = getNextId();
        Expense newExpense = new Expense(nextId, title, amount, type, category, date);
        addExpense(newExpense); // Reuses Signature 1
    }

    /**
     * Calculates the next unique transaction ID based on highest existing ID.
     */
    private static synchronized int getNextId() {
        int maxId = 0;
        for (Expense exp : expenses) {
            if (exp.getId() > maxId) {
                maxId = exp.getId();
            }
        }
        return maxId + 1;
    }

    /**
     * Deletes a transaction by its ID and saves the updated list to file.
     * Returns true if found and removed, false otherwise.
     */
    public static synchronized boolean deleteExpenseById(int id) {
        boolean removed = expenses.removeIf(exp -> exp.getId() == id);
        if (removed) {
            saveExpensesToFile();
        }
        return removed;
    }

    // ========================================================================
    // Concept: Java File Handling & Persistence
    // Reading from and writing to 'Data/expenses.txt' using BufferedReader,
    // BufferedWriter, and Try-With-Resources for automatic resource closure.
    // ========================================================================

    /**
     * Loads saved transactions from Data/expenses.txt on server startup.
     * Demonstrates: Exception Handling (try-catch-finally or try-with-resources).
     */
    private static synchronized void loadExpensesFromFile() {
        expenses.clear();

        // If file does not exist, initialize it with sample student records
        if (!dataFile.exists()) {
            System.out.println("Data file not found. Creating sample student transactions...");
            initializeSampleData();
            return;
        }

        // Try-with-resources automatically closes BufferedReader when finished
        try (BufferedReader reader = new BufferedReader(new FileReader(dataFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Expense exp = Expense.fromFileString(line);
                if (exp != null) {
                    expenses.add(exp);
                }
            }
            System.out.println("Loaded " + expenses.size() + " transaction(s) from " + dataFile.getName());

            // If file was empty, initialize with sample records
            if (expenses.isEmpty()) {
                initializeSampleData();
            }
        } catch (IOException e) {
            System.err.println("Error reading from " + dataFile.getName() + ": " + e.getMessage());
        }
    }

    /**
     * Writes all in-memory transactions to Data/expenses.txt.
     * Format per line: id|title|amount|type|category|date
     */
    private static synchronized void saveExpensesToFile() {
        try {
            // Ensure parent directory exists
            File parent = dataFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(dataFile, StandardCharsets.UTF_8))) {
                for (Expense exp : expenses) {
                    writer.write(exp.toFileString());
                    writer.newLine(); // Line separator
                }
            }
        } catch (IOException e) {
            System.err.println("Error saving expenses to file: " + e.getMessage());
        }
    }

    /**
     * Initializes default realistic student transactions for demo and viva.
     */
    private static void initializeSampleData() {
        // Method Overloading in action: calling Signature 2 with raw values
        addExpense("Monthly College Allowance", 6000.00, "Income", "Pocket Money", "2026-10-01");
        addExpense("Semester Reference Books", 850.00, "Expense", "Books & Supplies", "2026-10-05");
        addExpense("Hostel Canteen Meals", 420.00, "Expense", "Food & Canteen", "2026-10-12");
        addExpense("College Bus Pass Recharge", 550.00, "Expense", "Transport", "2026-10-15");
        System.out.println("Initialized " + expenses.size() + " default transactions.");
    }

    // ========================================================================
    // Concept: Frontend-Backend Communication
    //
    // What is an HTTP request?
    // An HTTP request is a message sent by a client (like the web browser's
    // JavaScript) to a server (this Java program) asking to fetch data or
    // perform an action (e.g. GET to fetch, POST to add, DELETE to remove).
    //
    // How JavaScript sends data to Java:
    // JavaScript uses the modern fetch() API to send JSON strings in the
    // request body along with headers like 'Content-Type: application/json'.
    //
    // How Java returns a response:
    // Java reads the request, processes the data, sets HTTP status headers
    // (e.g. 200 OK, 400 Bad Request), sets 'Content-Type: application/json',
    // and writes bytes back to the exchange.getResponseBody() stream.
    // ========================================================================

    /**
     * Handler for /api/transactions
     * Supports:
     * - GET: Returns JSON array of all transactions
     * - POST: Adds a new transaction from JSON payload
     * - DELETE: Deletes transaction by '?id=X' query parameter
     * - OPTIONS: Pre-flight request for CORS compatibility
     */
    static class TransactionApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            String method = exchange.getRequestMethod();

            // Handle pre-flight OPTIONS request
            if ("OPTIONS".equalsIgnoreCase(method)) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            try {
                if ("GET".equalsIgnoreCase(method)) {
                    handleGet(exchange);
                } else if ("POST".equalsIgnoreCase(method)) {
                    handlePost(exchange);
                } else if ("DELETE".equalsIgnoreCase(method)) {
                    handleDelete(exchange);
                } else {
                    sendJsonResponse(exchange, 405, "{\"error\":\"Method Not Allowed\"}");
                }
            } catch (Exception e) {
                System.err.println("Exception handling API request: " + e.getMessage());
                sendJsonResponse(exchange, 500, "{\"error\":\"Internal Server Error: " + e.getMessage() + "\"}");
            }
        }

        /**
         * GET /api/transactions
         * Returns all transactions as a JSON array string: [{...}, {...}]
         */
        private void handleGet(HttpExchange exchange) throws IOException {
            StringBuilder json = new StringBuilder("[");
            synchronized (expenses) {
                for (int i = 0; i < expenses.size(); i++) {
                    json.append(expenses.get(i).toJson());
                    if (i < expenses.size() - 1) {
                        json.append(",");
                    }
                }
            }
            json.append("]");

            sendJsonResponse(exchange, 200, json.toString());
        }

        /**
         * POST /api/transactions
         * Parses incoming JSON transaction data, validates inputs, and saves.
         */
        private void handlePost(HttpExchange exchange) throws IOException {
            // Read request body sent by JavaScript fetch()
            String body = readRequestBody(exchange);

            // Extract fields using our beginner-friendly JSON helper
            String title = extractJsonField(body, "title");
            String amountStr = extractJsonField(body, "amount");
            String type = extractJsonField(body, "type");
            String category = extractJsonField(body, "category");
            String date = extractJsonField(body, "date");

            // Input Validation (Concept: Defensive Programming)
            if (title == null || title.trim().isEmpty()) {
                sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Title cannot be empty.\"}");
                return;
            }

            double amount;
            try {
                amount = Double.parseDouble(amountStr);
                if (amount <= 0) {
                    sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Amount must be a positive number.\"}");
                    return;
                }
            } catch (Exception e) {
                sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Invalid amount format. Must be a valid number.\"}");
                return;
            }

            if (type == null || (!type.equalsIgnoreCase("Income") && !type.equalsIgnoreCase("Expense"))) {
                sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Type must be either Income or Expense.\"}");
                return;
            }

            if (date == null || date.trim().isEmpty()) {
                sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Date is required.\"}");
                return;
            }

            if (category == null || category.trim().isEmpty()) {
                category = "General";
            }

            // Create and save new transaction using Method Overloading (Signature 2)
            addExpense(title.trim(), amount, type, category.trim(), date.trim());

            sendJsonResponse(exchange, 201, "{\"success\":true,\"message\":\"Transaction added successfully!\"}");
        }

        /**
         * DELETE /api/transactions?id=X
         * Deletes transaction by ID specified in query string.
         */
        private void handleDelete(HttpExchange exchange) throws IOException {
            String query = exchange.getRequestURI().getQuery();
            int id = -1;

            if (query != null && query.startsWith("id=")) {
                try {
                    id = Integer.parseInt(query.substring(3).trim());
                } catch (NumberFormatException e) {
                    sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Invalid ID parameter.\"}");
                    return;
                }
            }

            if (id <= 0) {
                sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Missing or invalid transaction ID.\"}");
                return;
            }

            boolean removed = deleteExpenseById(id);
            if (removed) {
                sendJsonResponse(exchange, 200, "{\"success\":true,\"message\":\"Transaction deleted successfully!\"}");
            } else {
                sendJsonResponse(exchange, 404, "{\"success\":false,\"message\":\"Transaction not found with ID: " + id + "\"}");
            }
        }
    }

    /**
     * Handler for /api/transactions/delete (POST alternative)
     * Reads JSON: {"id": 123} to delete a record.
     */
    static class DeleteApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                String body = readRequestBody(exchange);
                String idStr = extractJsonField(body, "id");
                try {
                    int id = Integer.parseInt(idStr);
                    boolean removed = deleteExpenseById(id);
                    if (removed) {
                        sendJsonResponse(exchange, 200, "{\"success\":true,\"message\":\"Transaction deleted successfully!\"}");
                    } else {
                        sendJsonResponse(exchange, 404, "{\"success\":false,\"message\":\"Transaction not found.\"}");
                    }
                } catch (Exception e) {
                    sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Invalid transaction ID format.\"}");
                }
            } else {
                sendJsonResponse(exchange, 405, "{\"error\":\"Method Not Allowed\"}");
            }
        }
    }

    /**
     * Handler for serving static frontend files:
     * - / -> Frontend/index.html
     * - /style.css -> Frontend/style.css
     * - /script.js -> Frontend/script.js
     */
    static class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            String path = exchange.getRequestURI().getPath();

            // Default route serves index.html
            if (path == null || path.equals("/") || path.isEmpty()) {
                path = "/index.html";
            }

            // Prevent path traversal attacks (security measure)
            if (path.contains("..")) {
                sendJsonResponse(exchange, 403, "Forbidden");
                return;
            }

            // Match requested file inside frontend directory
            File targetFile = new File(frontendDir, path.substring(1));

            if (!targetFile.exists() || targetFile.isDirectory()) {
                // If not found, return 404 Not Found
                String notFoundHtml = "<h1>404 - File Not Found</h1><p>Could not locate: " + path + "</p>";
                byte[] bytes = notFoundHtml.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
                exchange.sendResponseHeaders(404, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
                return;
            }

            // Determine appropriate MIME Content-Type header
            String contentType = "text/plain";
            String lower = targetFile.getName().toLowerCase();
            if (lower.endsWith(".html")) {
                contentType = "text/html; charset=UTF-8";
            } else if (lower.endsWith(".css")) {
                contentType = "text/css; charset=UTF-8";
            } else if (lower.endsWith(".js")) {
                contentType = "application/javascript; charset=UTF-8";
            } else if (lower.endsWith(".png")) {
                contentType = "image/png";
            } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                contentType = "image/jpeg";
            } else if (lower.endsWith(".svg")) {
                contentType = "image/svg+xml";
            }

            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, targetFile.length());

            // Stream file contents directly to HTTP response
            try (InputStream is = new FileInputStream(targetFile);
                 OutputStream os = exchange.getResponseBody()) {
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
            }
        }
    }

    // ========================================================================
    // Utility Helper Methods
    // ========================================================================

    /**
     * Reads the entire HTTP request body as a UTF-8 String.
     */
    private static String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    /**
     * Simple, transparent JSON value extractor.
     * Extracts field values from simple flat JSON strings without external libraries.
     * Easy for college students to explain line by line in a viva.
     */
    public static String extractJsonField(String json, String field) {
        if (json == null || field == null) return null;

        String searchPattern = "\"" + field + "\"";
        int keyIndex = json.indexOf(searchPattern);
        if (keyIndex == -1) return null;

        int colonIndex = json.indexOf(':', keyIndex + searchPattern.length());
        if (colonIndex == -1) return null;

        // Skip whitespace after colon
        int valueStart = colonIndex + 1;
        while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
            valueStart++;
        }

        if (valueStart >= json.length()) return null;

        // If value starts with quote, extract string between quotes
        if (json.charAt(valueStart) == '"') {
            valueStart++; // Skip opening quote
            int valueEnd = json.indexOf('"', valueStart);
            if (valueEnd == -1) return null;
            return json.substring(valueStart, valueEnd);
        } else {
            // Numeric or boolean value (read until comma, closing brace, or whitespace)
            int valueEnd = valueStart;
            while (valueEnd < json.length()) {
                char c = json.charAt(valueEnd);
                if (c == ',' || c == '}' || Character.isWhitespace(c)) {
                    break;
                }
                valueEnd++;
            }
            return json.substring(valueStart, valueEnd).trim();
        }
    }

    /**
     * Sends an HTTP response with JSON content and appropriate status code.
     */
    private static void sendJsonResponse(HttpExchange exchange, int statusCode, String responseText) throws IOException {
        byte[] bytes = responseText.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    /**
     * Adds Cross-Origin Resource Sharing (CORS) headers.
     * Allows seamless frontend-backend communication across ports or local servers.
     */
    private static void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}
