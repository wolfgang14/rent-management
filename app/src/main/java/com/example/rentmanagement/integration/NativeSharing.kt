package com.example.rentmanagement.integration

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import java.io.File
import java.io.FileOutputStream

object NativeSharing {
    fun shareReminder(
        context: Context,
        tenantName: String,
        amountDueMinor: Long,
    ) {
        val message = buildString {
            append("Hello ")
            append(tenantName)
            append(", this is a reminder that ")
            append(LocalFormatting.rupees(amountDueMinor))
            append(" in rent/dues is outstanding. Please contact your property manager to arrange payment.")
        }
        shareText(context, "Rent payment reminder", message)
    }

    fun shareText(context: Context, subject: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, subject))
    }

    fun sharePaymentReceipt(
        context: Context,
        tenant: TenantEntity,
        payment: PaymentTransactionEntity,
    ) {
        val file = createPdf(
            context = context,
            fileName = "receipt-${payment.id}.pdf",
            title = "Payment receipt",
            lines = listOf(
                "Tenant: ${tenant.name}",
                "Payment date: ${LocalFormatting.date(payment.paymentDate)}",
                "Amount received: ${LocalFormatting.rupees(payment.amount)}",
                "Payment mode: ${payment.paymentMode.name.replace('_', ' ')}",
                "Reference: ${payment.referenceId ?: "-"}",
                "Notes: ${payment.notes ?: "-"}",
            ),
        )
        sharePdf(context, file, "Payment receipt")
    }

    fun sharePdfReport(context: Context, title: String, lines: List<String>) {
        val file = createPdf(
            context = context,
            fileName = "rent-report-${System.currentTimeMillis()}.pdf",
            title = title,
            lines = lines,
        )
        sharePdf(context, file, title)
    }

    private fun createPdf(
        context: Context,
        fileName: String,
        title: String,
        lines: List<String>,
    ): File {
        val directory = File(context.cacheDir, "shared-documents")
        check(directory.exists() || directory.mkdirs()) { "Could not create report directory" }
        val file = File(directory, fileName)
        val document = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f }
            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            page.canvas.drawText(title, 40f, 55f, titlePaint)
            var y = 95f
            lines.forEach { line ->
                line.chunked(76).forEach { chunk ->
                    if (y > 790f) {
                        document.finishPage(page)
                        pageNumber++
                        page = document.startPage(
                            PdfDocument.PageInfo.Builder(595, 842, pageNumber).create(),
                        )
                        page.canvas.drawText("$title (continued)", 40f, 55f, titlePaint)
                        y = 95f
                    }
                    page.canvas.drawText(chunk, 40f, y, bodyPaint)
                    y += 24f
                }
            }
            document.finishPage(page)
            FileOutputStream(file).use(document::writeTo)
        } finally {
            document.close()
        }
        return file
    }

    private fun sharePdf(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, subject))
    }
}
