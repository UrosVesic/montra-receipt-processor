package com.urosvesic.montra.receiptprocessor.category.service

import com.urosvesic.montra.receiptprocessor.category.client.JevCategoryClient
import com.urosvesic.montra.receiptprocessor.category.model.ReceiptCategory
import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptHeader
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptItem
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.math.BigDecimal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springaicommunity.typesafe.response.ChoiceAnswer

class ReceiptCategorizationServiceTest {

    private val jev = mockk<JevCategoryClient>()
    private val service = ReceiptCategorizationService(jev)

    private val receipt = FiscalReceipt(
        header = ReceiptHeader(
            taxId = "104052135", businessName = "NAFTNA INDUSTRIJA SRBIJE", locationName = "БС Пожаревац 1",
            address = null, city = null, posTime = null, invoiceNumber = "INV-1",
            totalAmount = BigDecimal("7522.20"), sdcTime = null,
        ),
        items = listOf(
            ReceiptItem(name = "EVRO PREMIJUM BMB-95", quantity = BigDecimal("41.79"), unitPrice = BigDecimal("180"), total = BigDecimal("7522.20")),
        ),
        journal = null,
    )

    private fun answer(value: String, confidence: Double) = ChoiceAnswer(value, mapOf(value to confidence), confidence)

    @Test
    fun `confident answer is used and jev sees merchant and items`() {
        val state = slot<Map<String, Any?>>()
        every { jev.categorize(capture(state)) } returns answer("FUEL_TRANSPORT", 0.9)

        assertEquals(ReceiptCategory.FUEL_TRANSPORT, service.categorize(receipt))
        assertEquals("NAFTNA INDUSTRIJA SRBIJE", state.captured["merchant"])
        assertEquals(listOf("EVRO PREMIJUM BMB-95"), state.captured["items"])
    }

    @Test
    fun `unsure answer becomes OTHER`() {
        every { jev.categorize(any()) } returns answer("GROCERIES", 0.3)

        assertEquals(ReceiptCategory.OTHER, service.categorize(receipt))
    }
}
