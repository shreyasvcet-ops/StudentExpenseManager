# Student Expense Manager

A student-focused expense tracking application built with Core Java, HTML, CSS and JavaScript.

## Features
- Income and expense tracking
- Categorized transactions
- REST API for listing, adding and deleting transactions
- Local text-file persistence
- Java OOP, exception handling and JSON responses

## Run locally
Install JDK 17 or newer. On Windows, run `run.bat`.

Alternatively, from the project root:

```sh
mkdir -p bin
javac -encoding UTF-8 -d bin Backend/Expense.java Backend/Main.java
java -cp bin Main
```

Open the localhost URL printed by the server (normally http://localhost:8080).

This is a local educational project, not a production financial service.
