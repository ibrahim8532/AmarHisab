
package com.amarhisab.app.ui

import androidx.annotation.StringRes
import com.amarhisab.app.R
import com.amarhisab.app.data.repositories.BlockReason
import com.amarhisab.app.data.repositories.RepoError
import com.amarhisab.app.data.repositories.ValidationField
import com.amarhisab.app.data.repositories.ValidationProblem

@StringRes
fun RepoError.toMessageRes(): Int = when (this) {
    is RepoError.Validation -> when (field) {
        ValidationField.CATEGORY -> R.string.error_category_invalid
        ValidationField.CUSTOMER -> R.string.error_customer_invalid
        else -> problem.toMessageRes()
    }

    RepoError.NotFound -> R.string.error_not_found
    is RepoError.Blocked -> reason.toMessageRes()
    RepoError.Unexpected -> R.string.error_unexpected
}

@StringRes
fun ValidationProblem.toMessageRes(): Int = when (this) {
    ValidationProblem.REQUIRED -> R.string.error_required
    ValidationProblem.TOO_LONG -> R.string.error_too_long
    ValidationProblem.INVALID -> R.string.error_invalid
    ValidationProblem.DUPLICATE -> R.string.error_duplicate
    ValidationProblem.OUT_OF_RANGE -> R.string.error_out_of_range
}

@StringRes
fun BlockReason.toMessageRes(): Int = when (this) {
    BlockReason.CUSTOMER_HAS_OUTSTANDING_DUES ->
        R.string.blocked_customer_has_dues

    BlockReason.DUE_HAS_PAYMENTS ->
        R.string.blocked_due_has_payments

    BlockReason.PAYMENT_EXCEEDS_OUTSTANDING ->
        R.string.blocked_payment_exceeds

    BlockReason.PAYMENT_ALREADY_SAVED ->
        R.string.blocked_payment_saved

    BlockReason.BUSINESS_HAS_OUTSTANDING_DUES ->
        R.string.blocked_business_has_dues

    BlockReason.BUSINESS_HAS_FINANCIAL_RECORDS ->
        R.string.blocked_business_has_records

    BlockReason.CATEGORY_IN_USE ->
        R.string.blocked_category_in_use

    BlockReason.TRANSACTION_ALREADY_SAVED ->
        R.string.blocked_payment_saved

    BlockReason.DUE_LINKED_TO_SALE ->
        R.string.blocked_due_has_payments

    BlockReason.TRANSACTION_HAS_CREDIT ->
        R.string.blocked_business_has_records
}
