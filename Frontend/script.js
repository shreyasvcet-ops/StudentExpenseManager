/**
 * ============================================================================
 * Student Expense Manager — College Edition
 * File: script.js
 *
 * This file handles all client-side logic using pure Vanilla JavaScript:
 * 1. Communicates with Java backend via HTTP fetch() (GET, POST, DELETE).
 * 2. Manipulates Document Object Model (DOM) to update UI dynamically.
 * 3. Client-side input validation for transaction title, amount, and date.
 * 4. Safe demo dataset loading with deduplication and Java persistence.
 * 5. Visual CSS/JavaScript animation when a new transaction is added.
 * ============================================================================
 */

// API Base URL (relative path, communicating directly with Java HttpServer)
const API_URL = '/api/transactions';

// State management
let allTransactions = [];
let currentFilter = 'all';
let newlyAddedId = null; // Tracks ID of newly added item for animation

// Realistic sample dataset for college students (persisted via Java backend)
const COLLEGE_DEMO_TRANSACTIONS = [
    { title: 'Monthly College Allowance', amount: 6000.00, type: 'Income', category: 'Pocket Money', date: '2026-10-01' },
    { title: 'Semester Reference Books', amount: 850.00, type: 'Expense', category: 'Books & Supplies', date: '2026-10-05' },
    { title: 'Hostel Canteen Meals', amount: 420.00, type: 'Expense', category: 'Food & Canteen', date: '2026-10-12' },
    { title: 'College Bus Pass Recharge', amount: 550.00, type: 'Expense', category: 'Transport', date: '2026-10-15' },
    { title: 'Part-time Project Stipend', amount: 2000.00, type: 'Income', category: 'Other', date: '2026-10-16' },
    { title: 'Department Lab Printouts', amount: 150.00, type: 'Expense', category: 'Books & Supplies', date: '2026-10-17' }
];

// DOM Element References
const totalIncomeEl = document.getElementById('totalIncome');
const totalExpenseEl = document.getElementById('totalExpense');
const remainingBalanceEl = document.getElementById('remainingBalance');
const transactionCountEl = document.getElementById('transactionCount');
const transactionTableBody = document.getElementById('transactionTableBody');
const emptyStateEl = document.getElementById('emptyState');
const transactionForm = document.getElementById('transactionForm');
const formAlert = document.getElementById('formAlert');
const loadDemoBtn = document.getElementById('loadDemoBtn');
const toastNotification = document.getElementById('toastNotification');

// Filter Buttons
const filterBtns = document.querySelectorAll('.filter-btn');

// ============================================================================
// 1. Application Initialization
// ============================================================================
document.addEventListener('DOMContentLoaded', () => {
    // Set default date in the form to today's date (YYYY-MM-DD)
    const today = new Date().toISOString().split('T')[0];
    document.getElementById('date').value = today;

    // Attach Event Listeners
    transactionForm.addEventListener('submit', handleFormSubmit);

    if (loadDemoBtn) {
        loadDemoBtn.addEventListener('click', handleLoadDemoData);
    }

    // Filter button event listeners
    filterBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            filterBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentFilter = btn.getAttribute('data-filter');
            renderTable();
        });
    });

    // Fetch initial transactions from Java backend
    fetchTransactions();
});

// ============================================================================
// 2. Frontend-Backend Communication via HTTP fetch()
//
// What is an HTTP request?
// It is an asynchronous message sent by the browser to the Java backend.
//
// How JavaScript sends data to Java:
// JavaScript uses fetch() with a URL, method ('GET', 'POST', 'DELETE'),
// and stringified JSON payload in the request body.
//
// How Java returns a response:
// Java's HttpServer processes the request, sets the HTTP response code
// (e.g., 200, 201, 400), and returns JSON text via exchange.getResponseBody().
// ============================================================================

/**
 * Fetches all transactions from Java Backend via GET /api/transactions
 */
async function fetchTransactions() {
    try {
        const response = await fetch(API_URL);
        if (!response.ok) {
            throw new Error(`HTTP Error: ${response.status}`);
        }
        allTransactions = await response.json();

        // Update Dashboard Cards & Transactions Table
        updateDashboard();
        renderTable();

    } catch (error) {
        console.error('Failed to fetch transactions from Java backend:', error);
        showToast('⚠️ Could not connect to Java backend. Is the server running?', true);
    }
}

/**
 * Handles Form Submission: Validates input and sends POST request to Java backend
 */
async function handleFormSubmit(event) {
    event.preventDefault(); // Prevent standard page reload

    // Read form values
    const title = document.getElementById('title').value.trim();
    const amountVal = document.getElementById('amount').value.trim();
    const type = document.getElementById('type').value;
    const category = document.getElementById('category').value;
    const date = document.getElementById('date').value;

    // Concept: Form Input Validation
    // Rule 1: Title must not be empty
    if (!title) {
        showFormAlert('Please enter a transaction title.', 'error');
        document.getElementById('title').focus();
        return;
    }

    // Rule 2: Amount must be a valid positive number
    const amount = parseFloat(amountVal);
    if (isNaN(amount) || amount <= 0) {
        showFormAlert('Please enter a valid positive amount greater than 0.', 'error');
        document.getElementById('amount').focus();
        return;
    }

    // Rule 3: Date must be selected
    if (!date) {
        showFormAlert('Please select a valid date.', 'error');
        document.getElementById('date').focus();
        return;
    }

    // Construct transaction payload object
    const payload = {
        title: title,
        amount: amount,
        type: type,
        category: category,
        date: date
    };

    // Send POST request to Java Backend
    try {
        const response = await fetch(API_URL, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(payload)
        });

        const result = await response.json();

        if (response.ok && result.success) {
            // Reset form inputs
            document.getElementById('title').value = '';
            document.getElementById('amount').value = '';
            showFormAlert('Transaction added successfully!', 'success');

            // Flag highest ID for animation highlight
            fetchTransactions().then(() => {
                // Find highest id (the newly created one)
                if (allTransactions.length > 0) {
                    const maxItem = allTransactions.reduce((prev, curr) => (curr.id > prev.id ? curr : prev), allTransactions[0]);
                    newlyAddedId = maxItem.id;
                    renderTable();
                    // Reset highlight after animation completes
                    setTimeout(() => { newlyAddedId = null; }, 1600);
                }
            });

            showToast(`Added: ${title} (₹${amount.toFixed(2)})`);
        } else {
            showFormAlert(result.message || 'Failed to add transaction.', 'error');
        }
    } catch (error) {
        console.error('Error adding transaction:', error);
        showFormAlert('Error communicating with Java backend.', 'error');
    }
}

/**
 * Deletes a transaction by ID via DELETE /api/transactions?id=X
 */
async function deleteTransaction(id, title) {
    const confirmed = confirm(`Are you sure you want to delete "${title}"?`);
    if (!confirmed) return;

    try {
        const response = await fetch(`${API_URL}?id=${id}`, {
            method: 'DELETE'
        });

        const result = await response.json();

        if (response.ok && result.success) {
            showToast(`Deleted transaction: ${title}`);
            // Reload updated transactions list
            fetchTransactions();
        } else {
            showToast(result.message || 'Failed to delete transaction.', true);
        }
    } catch (error) {
        console.error('Error deleting transaction:', error);
        showToast('Error communicating with Java backend.', true);
    }
}

// ============================================================================
// 3. Document Object Model (DOM) Manipulation
// ============================================================================

/**
 * Updates the 4 Dashboard summary cards:
 * 1. Total Income
 * 2. Total Expenses
 * 3. Remaining Balance (Income - Expenses)
 * 4. Total Number of Transactions
 */
function updateDashboard() {
    let income = 0;
    let expense = 0;

    allTransactions.forEach(item => {
        if (item.type === 'Income') {
            income += item.amount;
        } else if (item.type === 'Expense') {
            expense += item.amount;
        }
    });

    const balance = income - expense;

    // Update DOM values formatted to 2 decimal places
    totalIncomeEl.textContent = `₹${income.toFixed(2)}`;
    totalExpenseEl.textContent = `₹${expense.toFixed(2)}`;
    remainingBalanceEl.textContent = `₹${balance.toFixed(2)}`;
    transactionCountEl.textContent = allTransactions.length;

    // Visual cue if balance is negative
    if (balance < 0) {
        remainingBalanceEl.style.color = 'var(--expense-red)';
    } else {
        remainingBalanceEl.style.color = 'var(--primary-blue)';
    }
}

/**
 * Dynamically renders the transactions HTML table using DOM methods
 */
function renderTable() {
    // Clear existing table rows
    transactionTableBody.innerHTML = '';

    // Filter transactions based on active filter button
    let filtered = allTransactions;
    if (currentFilter !== 'all') {
        filtered = allTransactions.filter(t => t.type.toLowerCase() === currentFilter.toLowerCase());
    }

    // Toggle Empty State message
    if (filtered.length === 0) {
        emptyStateEl.classList.remove('hidden');
    } else {
        emptyStateEl.classList.add('hidden');
    }

    // Build table rows
    filtered.forEach((tx) => {
        const tr = document.createElement('tr');

        // Concept: CSS Animation on Newly Added Row
        if (tx.id === newlyAddedId) {
            tr.classList.add('row-animated');
        }

        // Amount prefix & class based on type
        const isIncome = tx.type === 'Income';
        const amountPrefix = isIncome ? '+ ₹' : '- ₹';
        const amountClass = isIncome ? 'amount-income' : 'amount-expense';
        const badgeClass = isIncome ? 'badge-income' : 'badge-expense';

        tr.innerHTML = `
            <td><strong>#${tx.id}</strong></td>
            <td><strong>${escapeHtml(tx.title)}</strong></td>
            <td class="${amountClass}">${amountPrefix}${Number(tx.amount).toFixed(2)}</td>
            <td><span class="badge ${badgeClass}">${tx.type}</span></td>
            <td><span class="category-tag">${escapeHtml(tx.category || 'General')}</span></td>
            <td>${escapeHtml(tx.date)}</td>
            <td>
                <button type="button" class="btn-delete" title="Delete record" onclick="deleteTransaction(${tx.id}, '${escapeHtml(tx.title)}')">
                    🗑️ Delete
                </button>
            </td>
        `;

        transactionTableBody.appendChild(tr);
    });
}

/**
 * Helper to escape HTML characters and prevent Cross-Site Scripting (XSS)
 */
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

/**
 * Displays feedback messages above the transaction form
 */
function showFormAlert(message, type) {
    formAlert.textContent = message;
    formAlert.className = `alert-box alert-${type}`;
    formAlert.classList.remove('hidden');

    // Auto-hide alert after 4 seconds
    setTimeout(() => {
        formAlert.classList.add('hidden');
    }, 4000);
}

/**
 * Concept: JavaScript/CSS Animation via Toast Notification
 */
function showToast(message, isError = false) {
    toastNotification.textContent = message;
    toastNotification.style.background = isError ? '#991b1b' : '#1e293b';
    toastNotification.classList.remove('hidden');

    setTimeout(() => {
        toastNotification.classList.add('hidden');
    }, 3200);
}

// ============================================================================
// 4. Load Demo Data (With Safety & Deduplication)
//
// Requirement:
// - Populate realistic sample college dataset.
// - Persist data through the existing Java backend (POST /api/transactions).
// - Do not create duplicates if demo records already exist.
// - Do not delete or overwrite user's existing records.
// - Update dashboard totals and table immediately.
// ============================================================================
async function handleLoadDemoData() {
    // 1. Identify which demo records do NOT already exist in allTransactions
    const itemsToAdd = COLLEGE_DEMO_TRANSACTIONS.filter(demo => {
        return !allTransactions.some(existing =>
            existing.title.toLowerCase().trim() === demo.title.toLowerCase().trim() &&
            existing.type.toLowerCase() === demo.type.toLowerCase()
        );
    });

    // 2. If all demo items already exist, inform user and prevent duplication
    if (itemsToAdd.length === 0) {
        showToast('ℹ️ Demo transactions already exist in your records. No duplicates added.');
        return;
    }

    // 3. User confirmation before adding records
    const confirmed = confirm(`Load ${itemsToAdd.length} realistic college sample transaction(s)?\nYour existing transactions will remain safe.`);
    if (!confirmed) return;

    // 4. Send each new transaction to the Java backend
    let addedCount = 0;
    try {
        for (const item of itemsToAdd) {
            const response = await fetch(API_URL, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify(item)
            });

            if (response.ok) {
                addedCount++;
            }
        }

        // 5. Immediately reload data from backend and update UI
        await fetchTransactions();
        showToast(`✅ Added ${addedCount} sample transaction(s) successfully!`);
    } catch (error) {
        console.error('Error loading demo data to Java backend:', error);
        showToast('⚠️ Error saving demo data to Java backend.', true);
    }
}
