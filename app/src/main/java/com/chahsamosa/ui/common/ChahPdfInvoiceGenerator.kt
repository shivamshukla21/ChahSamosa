package com.chahsamosa.ui.common

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chahsamosa.domain.model.OrderToken
import com.chahsamosa.domain.model.formatRupees
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Zero-cost, zero-storage-permission on-device PDF Tax/Order Invoice generator.
 * Uses Android's built-in PdfDocument + FileProvider cache sharing (0 KB extra APK bloat).
 */
object ChahPdfInvoiceGenerator {

    fun generateAndShareInvoice(
        context: Context,
        order: OrderToken,
        chahCoinValuePaise: Int = 100,
    ) {
        runCatching {
            val pdfFile = createInvoicePdfFile(context, order, chahCoinValuePaise)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "ChahSamosa Tax Invoice • Token #${order.tokenCode}")
                val exactPaidPaise = (order.grossPaise - order.instantDiscountPaise.coerceIn(0, order.grossPaise)).coerceAtLeast(0)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "ChahSamosa Digital Invoice for Token #${order.tokenCode} at ${order.vendorName} • Paid ${formatRupees(exactPaidPaise)}.",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share ChahSamosa PDF Invoice"))
        }.onFailure { err ->
            AppToastBus.showError("Could not generate PDF invoice: ${err.localizedMessage ?: "Retry"}")
        }
    }

    private fun createInvoicePdfFile(
        context: Context,
        order: OrderToken,
        chahCoinValuePaise: Int,
    ): File {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        // Clean stale PDFs older than 24h so cache stays tiny
        receiptsDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                old.delete()
            }
        }
        val safeToken = order.tokenCode.replace(Regex("[^A-Za-z0-9]"), "")
        val outFile = File(receiptsDir, "ChahSamosa_Invoice_${safeToken}_${order.id.takeLast(6)}.pdf")

        val pageWidth = 420
        val dynamicHeight = (590 + (order.items.size * 22)).coerceIn(620, 980)
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, dynamicHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val terracotta = Color.parseColor("#B8431B")
        val espresso = Color.parseColor("#2E1C14")
        val muted = Color.parseColor("#6B5B53")
        val softCream = Color.parseColor("#FFF6EC")
        val divider = Color.parseColor("#E8D6C6")
        val mintGreen = Color.parseColor("#1E7A4C")

        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), dynamicHeight.toFloat(), bgPaint)

        // Brand Header Band
        val headerPaint = Paint().apply { color = terracotta }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFE4CF")
            textSize = 10.5f
        }
        val tokenBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText("ChahSamosa", 24f, 38f, brandPaint)
        canvas.drawText("Crave It • Spot It • Grab It  |  Digital Tax Receipt", 24f, 58f, subtitlePaint)
        canvas.drawText("#${order.tokenCode}", pageWidth - 24f, 46f, tokenBadgePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 10.5f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espresso
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espresso
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espresso
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = divider
            strokeWidth = 1f
        }

        var y = 112f
        val leftX = 24f
        val rightX = pageWidth - 24f

        // Tapri & Order Meta Box
        val boxPaint = Paint().apply { color = softCream }
        canvas.drawRoundRect(leftX - 6f, y - 16f, rightX + 6f, y + 66f, 10f, 10f, boxPaint)

        canvas.drawText(order.vendorName.take(42), leftX + 4f, y, valuePaint)
        y += 16f
        if (order.vendorAddress.isNotBlank()) {
            canvas.drawText(order.vendorAddress.take(54), leftX + 4f, y, labelPaint)
            y += 15f
        }
        val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(order.createdAt))
        val slotMins = if (order.pickupSlotMinutes > 0) order.pickupSlotMinutes else 10
        val modeLabel = if (order.orderMode == "PREORDER") "Pre-Order Pickup (${slotMins}m)" else "Walk-In Express Counter"
        canvas.drawText("$modeLabel  •  $dateText", leftX + 4f, y, labelPaint)
        y += 15f
        canvas.drawText("Order ID: ${order.id}  •  Status: ${order.status}", leftX + 4f, y, labelPaint)

        y += 34f
        canvas.drawText("ITEMIZED SUMMARY", leftX, y, labelPaint)
        canvas.drawText("AMOUNT", rightX, y, Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 8f
        canvas.drawLine(leftX, y, rightX, y, linePaint)
        y += 18f

        if (order.items.isNotEmpty()) {
            order.items.forEach { item ->
                val lineLabel = "${item.qty}× ${item.itemName} (@ ${formatRupees(item.unitPricePaise)})"
                canvas.drawText(lineLabel.take(44), leftX, y, Paint(valuePaint).apply { typeface = Typeface.DEFAULT })
                canvas.drawText(formatRupees(item.lineTotalPaise), rightX, y, rightPaint)
                y += 20f
            }
        } else {
            canvas.drawText("Tapri Counter Order", leftX, y, Paint(valuePaint).apply { typeface = Typeface.DEFAULT })
            canvas.drawText(formatRupees(order.grossPaise), rightX, y, rightPaint)
            y += 20f
        }

        canvas.drawLine(leftX, y, rightX, y, linePaint)
        y += 20f

        val totalDiscountPaise = order.instantDiscountPaise.coerceIn(0, order.grossPaise)
        val coinDiscountPaise = (order.chahCoinsRedeemed * chahCoinValuePaise).coerceIn(0, totalDiscountPaise)
        val pureInstantDiscountPaise = (totalDiscountPaise - coinDiscountPaise).coerceAtLeast(0)
        val finalPaidPaise = (order.grossPaise - totalDiscountPaise).coerceAtLeast(0)

        fun drawRow(label: String, amount: String, colorOverride: Int? = null, bold: Boolean = false) {
            val lPaint = if (bold) valuePaint else labelPaint
            val rPaint = Paint(if (bold) rightBoldPaint else rightPaint).apply {
                if (colorOverride != null) color = colorOverride
            }
            canvas.drawText(label, leftX, y, lPaint)
            canvas.drawText(amount, rightX, y, rPaint)
            y += if (bold) 22f else 18f
        }

        drawRow("Items Subtotal", formatRupees(order.grossPaise))
        if (pureInstantDiscountPaise > 0) {
            drawRow("Instant / ChahPass Discount", "-${formatRupees(pureInstantDiscountPaise)}", mintGreen)
        }
        if (order.chahCoinsRedeemed > 0) {
            drawRow("ChahCoins Redeemed (${order.chahCoinsRedeemed} coins)", "-${formatRupees(coinDiscountPaise)}", mintGreen)
        } else if (totalDiscountPaise > 0 && pureInstantDiscountPaise == 0) {
            drawRow("Total Discount", "-${formatRupees(totalDiscountPaise)}", mintGreen)
        }
        if (totalDiscountPaise > 0 && pureInstantDiscountPaise > 0 && coinDiscountPaise > 0) {
            drawRow("Total Savings Applied", "-${formatRupees(totalDiscountPaise)}", mintGreen)
        }

        canvas.drawLine(leftX, y - 6f, rightX, y - 6f, linePaint)
        y += 10f
        drawRow("FINAL PAID (${order.paymentMethod})", formatRupees(finalPaidPaise), terracotta, bold = true)

        if (order.chahCoinsEarned > 0) {
            drawRow("ChahCoins Earned", "+${order.chahCoinsEarned} coins (${formatRupees(order.chahCoinsEarned * chahCoinValuePaise)})", mintGreen)
        }
        val derivedPaymentStatus = when {
            !order.refundId.isNullOrBlank() -> "REFUNDED"
            order.status == "CANCELLED" -> "CANCELLED / REFUND INITIATED"
            else -> "PAID (VERIFIED)"
        }
        drawRow("Payment Status", derivedPaymentStatus)
        if (!order.refundId.isNullOrBlank()) {
            drawRow("Refund Reference", order.refundId, terracotta)
        }

        y += 16f
        canvas.drawLine(leftX, y, rightX, y, linePaint)
        y += 18f
        canvas.drawText("Computer-generated invoice • ChahSamosa Hyperlocal Counter Pickup", leftX, y, labelPaint)
        y += 14f
        canvas.drawText("Taxes included as applicable at partner tapri. Thank you!", leftX, y, labelPaint)

        doc.finishPage(page)
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return outFile
    }
}
