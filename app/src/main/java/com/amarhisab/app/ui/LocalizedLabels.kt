package com.amarhisab.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.amarhisab.app.R
import com.amarhisab.app.data.models.PaymentMethod

@Composable
fun paymentMethodLabel(method: PaymentMethod): String = stringResource(
    when (method) {
        PaymentMethod.CASH -> R.string.payment_method_cash
        PaymentMethod.BKASH -> R.string.payment_method_bkash
        PaymentMethod.NAGAD -> R.string.payment_method_nagad
        PaymentMethod.ROCKET -> R.string.payment_method_rocket
        PaymentMethod.BANK -> R.string.payment_method_bank
        PaymentMethod.CARD -> R.string.payment_method_card
        PaymentMethod.OTHER -> R.string.payment_method_other
    }
)

@Composable
fun paymentMethodLabel(storedName: String): String {
    val method = PaymentMethod.entries.firstOrNull {
        it.name.equals(storedName.trim(), ignoreCase = true)
    }
    return if (method != null) paymentMethodLabel(method) else storedName
}

/**
 * Default categories are stored with Bengali names. Show the familiar
 * defaults in the current language, while leaving user-created names alone.
 */
@Composable
fun categoryDisplayName(storedName: String): String {
    val res = when (storedName.trim()) {
        "বিক্রি" -> R.string.category_default_sale
        "কাঁচামাল", "কাচা মাল", "কাঁচা মাল" ->
            R.string.category_default_raw_materials
        "যাতায়াত", "যাতায়াত" -> R.string.category_default_transport
        "অন্যান্য" -> R.string.category_default_other
        "ভাড়া", "ভাড়া" -> R.string.category_default_rent
        "বেতন" -> R.string.category_default_salary
        "মজুরি" -> R.string.category_default_wages
        "বিদ্যুৎ" -> R.string.category_default_electricity
        "গ্যাস" -> R.string.category_default_gas
        "প্যাকেজিং" -> R.string.category_default_packaging
        "ডেলিভারি" -> R.string.category_default_delivery
        else -> null
    }
    return if (res != null) stringResource(res) else storedName
}
