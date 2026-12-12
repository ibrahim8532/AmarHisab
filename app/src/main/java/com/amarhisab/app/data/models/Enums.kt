package com.amarhisab.app.data.models

enum class TransactionType { INCOME, EXPENSE }

enum class PaymentMethod { CASH, BKASH, NAGAD, ROCKET, BANK, CARD, OTHER }

/**
 * RECEIVABLE = someone owes me (customer due, or money I lent).
 * PAYABLE    = I owe someone (money owed to others, or money I borrowed).
 */
enum class DueDirection { RECEIVABLE, PAYABLE }

/**
 * DUE  = ordinary due (customer due / owed to a supplier or other person).
 * LOAN = lent or borrowed money.
 *
 * RECEIVABLE + DUE  = customer owes me
 * PAYABLE    + DUE  = I owe others
 * RECEIVABLE + LOAN = lent money
 * PAYABLE    + LOAN = borrowed money
 */
enum class DueKind { DUE, LOAN }

enum class DueStatus { OPEN, PARTIAL, PAID }

enum class ThemeMode { SYSTEM, LIGHT, DARK }