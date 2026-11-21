package com.urosvesic.montra.receiptprocessor.receipt.repository

import com.urosvesic.montra.receiptprocessor.category.model.ReceiptCategory
import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptItem
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptSource
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptStatus
import com.urosvesic.montra.receiptprocessor.receipt.model.SavedReceipt
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
class ReceiptRepository(private val jdbc: JdbcClient) {

    /**
     * Inserts the receipt, or, if the user already has one with this invoice number, leaves it
     * untouched. Always returns the row's id; `created` says whether this call inserted it.
     * The no-op `do update` makes `returning` yield the existing row on conflict, and
     * `xmax = 0` is true only for freshly inserted rows.
     */
    fun upsert(
        userId: String,
        source: ReceiptSource,
        status: ReceiptStatus,
        category: ReceiptCategory?,
        receipt: FiscalReceipt,
        paymentsJson: String,
    ): SavedReceipt {
        val h = receipt.header
        return jdbc.sql(
            """
            insert into montra.receipts (
                user_id, source, status, tax_id, business_name, location_name, address, city,
                pos_time, invoice_type, transaction_type, payments, invoice_number, total_amount,
                sdc_time, journal, verification_url, category, currency, purchase_local)
            values (
                :userId, :source, :status, :taxId, :businessName, :locationName, :address, :city,
                :posTime, :invoiceType, :transactionType, cast(:payments as jsonb), :invoiceNumber,
                :totalAmount, :sdcTime, :journal, :verificationUrl, :category, :currency, :purchaseLocal)
            on conflict (user_id, invoice_number)
            do update set user_id = excluded.user_id
            returning id, (xmax = 0) as created
            """.trimIndent(),
        )
            .param("userId", userId)
            .param("source", source.name)
            .param("status", status.name)
            .param("taxId", h.taxId)
            .param("businessName", h.businessName)
            .param("locationName", h.locationName)
            .param("address", h.address)
            .param("city", h.city)
            .param("posTime", h.posTime)
            .param("invoiceType", h.invoiceType.name)
            .param("transactionType", h.transactionType.name)
            .param("payments", paymentsJson)
            .param("invoiceNumber", h.invoiceNumber)
            .param("totalAmount", h.totalAmount)
            .param("sdcTime", h.sdcTime)
            .param("journal", receipt.journal)
            .param("verificationUrl", receipt.verificationUrl)
            .param("category", category?.name)
            .param("currency", h.currency)
            .param("purchaseLocal", h.purchaseLocal ?: LocalDateTime.now(ZoneOffset.UTC))
            .query { rs, _ -> SavedReceipt(rs.getObject("id", UUID::class.java), rs.getBoolean("created")) }
            .single()
    }

    fun findIdByInvoiceNumber(userId: String, invoiceNumber: String): UUID? =
        jdbc.sql("select id from montra.receipts where user_id = :userId and invoice_number = :invoiceNumber")
            .param("userId", userId)
            .param("invoiceNumber", invoiceNumber)
            .query(UUID::class.java)
            .optional()
            .orElse(null)

    fun insertItem(receiptId: UUID, lineNo: Int, item: ReceiptItem) {
        jdbc.sql(
            """
            insert into montra.receipt_items (
                receipt_id, line_no, name, gtin, quantity, unit_price, total,
                tax_label, tax_rate, tax_base_amount, vat_amount)
            values (
                :receiptId, :lineNo, :name, :gtin, :quantity, :unitPrice, :total,
                :taxLabel, :taxRate, :taxBaseAmount, :vatAmount)
            """.trimIndent(),
        )
            .param("receiptId", receiptId)
            .param("lineNo", lineNo)
            .param("name", item.name)
            .param("gtin", item.gtin)
            .param("quantity", item.quantity)
            .param("unitPrice", item.unitPrice)
            .param("total", item.total)
            .param("taxLabel", item.taxLabel)
            .param("taxRate", item.taxRate)
            .param("taxBaseAmount", item.taxBaseAmount)
            .param("vatAmount", item.vatAmount)
            .update()
    }
}
