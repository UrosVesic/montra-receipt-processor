package com.urosvesic.montra.receiptprocessor.llm.mapper

import com.urosvesic.montra.receiptprocessor.llm.dto.LlmItem
import com.urosvesic.montra.receiptprocessor.llm.dto.LlmPayment
import com.urosvesic.montra.receiptprocessor.llm.dto.LlmReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.PaymentType
import com.urosvesic.montra.receiptprocessor.receipt.model.TransactionType
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LlmMappersTest {

    @Test
    fun `maps the gorivo receipt as the model would return it`() {
        val llm = LlmReceipt(
            businessName = "NAFTNA INDUSTRIJA SRBIJE",
            taxId = "104052135",
            locationName = "1052766-БС Пожаревац 1",
            address = "ЧЕДЕ ВАСОВИЋА 1",
            city = "ПОЖАРЕВАЦ",
            posTime = "2024-12-22T13:50:21",
            invoiceNumber = "K4U698N4-K4U698N4-809",
            transactionType = "SALE",
            payments = listOf(LlmPayment("CARD", BigDecimal("7522.20"))),
            totalAmount = BigDecimal("7522.20"),
            items = listOf(
                LlmItem(
                    name = "EVRO PREMIJUM BMB-95,2710124500 /LIT",
                    quantity = BigDecimal("41.79"),
                    unitPrice = BigDecimal("180.00"),
                    total = BigDecimal("7522.20"),
                    taxLabel = "Ђ",
                    taxRate = BigDecimal("20"),
                ),
            ),
        )

        val receipt = llm.toFiscalReceipt(journal = "ocr text", zone = ZoneId.of("Europe/Belgrade"))

        val h = receipt.header
        assertEquals("104052135", h.taxId)
        // local time on the receipt, read in the upload zone (+01:00 in December)
        assertEquals(OffsetDateTime.parse("2024-12-22T13:50:21+01:00"), h.posTime)
        assertEquals(LocalDateTime.parse("2024-12-22T13:50:21"), h.purchaseLocal)
        assertEquals(TransactionType.SALE, h.transactionType)
        assertEquals(PaymentType.CARD, h.payments.single().type)
        assertEquals(BigDecimal("41.79"), receipt.items.single().quantity)
        assertEquals("ocr text", receipt.journal)
    }

    @Test
    fun `fills gaps defensively`() {
        val receipt = LlmReceipt(
            transactionType = "something else",
            payments = listOf(LlmPayment("BITCOIN", BigDecimal.TEN), LlmPayment("CASH", null)),
            totalAmount = null,
            items = listOf(LlmItem(name = " Hleb ", total = BigDecimal("89.99"))),
            invoiceNumber = " INV-1 ",
            posTime = "yesterday",
        ).toFiscalReceipt(journal = "x", zone = ZoneOffset.UTC)

        assertEquals(TransactionType.SALE, receipt.header.transactionType)
        assertEquals(listOf(PaymentType.OTHER), receipt.header.payments.map { it.type })
        assertEquals(BigDecimal.ZERO, receipt.header.totalAmount)
        assertEquals("INV-1", receipt.header.invoiceNumber)
        assertNull(receipt.header.posTime)
        // unreadable time -> upload time
        assertNotNull(receipt.header.purchaseLocal)
        val item = receipt.items.single()
        assertEquals("Hleb", item.name)
        assertEquals(BigDecimal.ONE, item.quantity)
        assertEquals(BigDecimal("89.99"), item.unitPrice)
    }

    @Test
    fun `generates a stable invoice number when none is printed`() {
        val first = LlmReceipt(invoiceNumber = "  ").toFiscalReceipt(journal = "same text", zone = ZoneOffset.UTC)
        val second = LlmReceipt(invoiceNumber = null).toFiscalReceipt(journal = "same text", zone = ZoneOffset.UTC)
        val other = LlmReceipt().toFiscalReceipt(journal = "other text", zone = ZoneOffset.UTC)

        assertTrue(first.header.invoiceNumber.startsWith(GENERATED_INVOICE_PREFIX))
        assertEquals(first.header.invoiceNumber, second.header.invoiceNumber)
        assertNotEquals(first.header.invoiceNumber, other.header.invoiceNumber)
    }

    @Test
    fun `reads a time without offset in the upload zone`() {
        val time = checkNotNull(parseReceiptTime("2026-12-01T00:30", ZoneId.of("America/New_York")))

        assertEquals(LocalDateTime.parse("2026-12-01T00:30"), time.local)
        assertEquals(OffsetDateTime.parse("2026-12-01T00:30-05:00"), time.instant)
    }

    @Test
    fun `keeps the printed wall clock when the time has an offset`() {
        val time = checkNotNull(parseReceiptTime("2026-12-01T00:30+01:00", ZoneOffset.UTC))

        assertEquals(LocalDateTime.parse("2026-12-01T00:30"), time.local)
        assertEquals(OffsetDateTime.parse("2026-12-01T00:30+01:00"), time.instant)
    }

    @Test
    fun `returns null for an unreadable time`() {
        assertNull(parseReceiptTime("yesterday", ZoneOffset.UTC))
    }
}
