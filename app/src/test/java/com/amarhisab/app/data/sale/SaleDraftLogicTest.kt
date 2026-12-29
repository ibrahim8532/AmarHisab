package com.amarhisab.app.data.sale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleDraftLogicTest {

    private fun entry(
        requestId: String = "req-1",
        mode: DraftPaymentMode = DraftPaymentMode.CASH,
        received: String = "",
        customerId: Long? = null,
        newName: String = "",
        newPhone: String = "",
        lines: List<DraftLine> = listOf(DraftLine(1L, "2", "50"))
    ) = SaleDraftEntry(
        requestId = requestId,
        lines = lines,
        customerId = customerId,
        newCustomerName = newName,
        newCustomerPhone = newPhone,
        paymentMode = mode,
        receivedNowText = received,
        saleDateEpochDay = 20_000L
    )

    @Test
    fun cashEntry_totalReceivedNoCredit() {
        val result = SaleDraftLogic.validate(entry())
        assertTrue(result.isValid)
        assertEquals(10_000L, result.amounts?.totalPoisha)
        assertEquals(10_000L, result.amounts?.receivedPoisha)
        assertEquals(0L, result.amounts?.creditPoisha)
    }

    @Test
    fun creditEntry_requiresCustomer() {
        val noCustomer = SaleDraftLogic.validate(
            entry(mode = DraftPaymentMode.CREDIT)
        )
        assertEquals(DraftError.CUSTOMER_REQUIRED, noCustomer.error)

        val withCustomer = SaleDraftLogic.validate(
            entry(mode = DraftPaymentMode.CREDIT, customerId = 7L)
        )
        assertTrue(withCustomer.isValid)
        assertEquals(0L, withCustomer.amounts?.receivedPoisha)
        assertEquals(10_000L, withCustomer.amounts?.creditPoisha)
    }

    @Test
    fun creditEntry_newCustomerSatisfiesRequirement() {
        val result = SaleDraftLogic.validate(
            entry(
                mode = DraftPaymentMode.CREDIT,
                newName = "রহিম",
                newPhone = "01712345678"
            )
        )
        assertTrue(result.isValid)
    }

    @Test
    fun partialEntry_splitsReceivedAndCredit() {
        val result = SaleDraftLogic.validate(
            entry(
                mode = DraftPaymentMode.PARTIAL,
                received = "40",
                customerId = 7L
            )
        )
        assertTrue(result.isValid)
        assertEquals(4_000L, result.amounts?.receivedPoisha)
        assertEquals(6_000L, result.amounts?.creditPoisha)
    }

    @Test
    fun partialEntry_receivedMustBeBetweenZeroAndTotal() {
        assertEquals(
            DraftError.RECEIVED_OUT_OF_RANGE,
            SaleDraftLogic.validate(
                entry(
                    mode = DraftPaymentMode.PARTIAL,
                    received = "100",
                    customerId = 7L
                )
            ).error
        )
        assertEquals(
            DraftError.RECEIVED_INVALID,
            SaleDraftLogic.validate(
                entry(mode = DraftPaymentMode.PARTIAL, customerId = 7L)
            ).error
        )
    }

    @Test
    fun invalidLines_areRejected() {
        assertEquals(
            DraftError.NO_PRODUCT,
            SaleDraftLogic.validate(entry(lines = emptyList())).error
        )
        assertEquals(
            DraftError.INVALID_LINE,
            SaleDraftLogic.validate(
                entry(lines = listOf(DraftLine(null, "1", "50")))
            ).error
        )
        assertEquals(
            DraftError.INVALID_LINE,
            SaleDraftLogic.validate(
                entry(lines = listOf(DraftLine(1L, "0", "50")))
            ).error
        )
        // Product deleted since the draft was made.
        assertEquals(
            DraftError.INVALID_LINE,
            SaleDraftLogic.validate(entry(), validProductIds = setOf(2L)).error
        )
    }

    @Test
    fun batchTotals_sumValidAndMarkInvalid() {
        val totals = SaleDraftLogic.batchTotals(
            listOf(
                entry(requestId = "a"),
                entry(
                    requestId = "b",
                    mode = DraftPaymentMode.CREDIT,
                    customerId = 7L
                ),
                entry(
                    requestId = "c",
                    mode = DraftPaymentMode.PARTIAL,
                    received = "40",
                    customerId = 7L
                ),
                entry(requestId = "d", lines = emptyList())
            )
        )
        assertEquals(4, totals.entryCount)
        assertEquals(30_000L, totals.totalPoisha)
        assertEquals(14_000L, totals.receivedPoisha)
        assertEquals(16_000L, totals.creditPoisha)
        assertEquals(listOf(3), totals.invalidIndices)
    }

    @Test
    fun encodeDecode_roundTripsBengaliAndSeparators() {
        val original = entry(
            mode = DraftPaymentMode.PARTIAL,
            received = "40.50",
            newName = "রহিম | উদ্দিন, জুনিয়র; test",
            newPhone = "+880 1712-345678",
            lines = listOf(
                DraftLine(1L, "2", "50"),
                DraftLine(2L, "1.5", "33.33"),
                DraftLine()
            )
        ).copy(
            creditDueDateEpochDay = 20_010L,
            paymentMethodName = "BKASH",
            categoryId = 3L,
            categoryTouched = true,
            note = "নোট\nদ্বিতীয় লাইন | , ; % +",
            editingDraftId = 9L
        )
        val decoded = SaleDraftLogic.decode(SaleDraftLogic.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun decode_rejectsGarbage() {
        assertNull(SaleDraftLogic.decode(""))
        assertNull(SaleDraftLogic.decode("hello"))
        assertNull(SaleDraftLogic.decode("v2|a|b"))
    }

    @Test
    fun meaningfulInput_blankFormIsNotAnEntry() {
        assertFalse(entry(lines = listOf(DraftLine())).hasMeaningfulInput)
        assertTrue(entry().hasMeaningfulInput)
        assertTrue(
            entry(lines = listOf(DraftLine()), customerId = 7L)
                .hasMeaningfulInput
        )
    }

    @Test
    fun phoneValidation_matchesCustomerRules() {
        assertTrue(SaleDraftLogic.isValidPhone(""))
        assertTrue(SaleDraftLogic.isValidPhone("01712345678"))
        assertFalse(SaleDraftLogic.isValidPhone("123"))
        assertFalse(SaleDraftLogic.isValidPhone("abc-defghij"))
    }
}
