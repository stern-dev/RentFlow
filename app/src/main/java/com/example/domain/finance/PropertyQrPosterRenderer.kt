package com.example.domain.finance

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import java.io.File
import java.io.FileOutputStream

data class PropertyQrPosterSpec(
    val intent: PropertyQrIntent,
    val property: Property,
    val unit: RentalUnit? = null,
    val category: MaintenanceCategory? = null,
    val priority: MaintenancePriority? = null,
    val areaHint: String? = null,
    val qrUri: String,
    val matrix: QrMatrixData?
) {
    val scopeBadge: String
        get() = if (unit != null) "UNIT ${unit.unitNumber.uppercase()}" else "WHOLE BUILDING"

    val headline: String
        get() = when (intent) {
            PropertyQrIntent.PROPERTY_HUB -> "Scan for Repairs & Rent"
            PropertyQrIntent.MAINTENANCE -> "Scan to Report Maintenance"
            PropertyQrIntent.PAYMENT -> "Scan to Pay Rent via M-Pesa"
        }

    val subtitle: String
        get() = when (intent) {
            PropertyQrIntent.PROPERTY_HUB -> "Open RentFlow QR Hub to log repairs or settle monthly rent."
            PropertyQrIntent.MAINTENANCE -> "Opens pre-filled maintenance ticket linked directly to this property."
            PropertyQrIntent.PAYMENT -> "Auto-fills M-Pesa Paybill / Till & account reference in RentFlow."
        }

    val effectivePaybill: String?
        get() = (unit?.mpesaPaybill ?: property.mpesaPaybill)
            ?.let { PaymentFormattingUtils.normalizeShortcode(it) }
            ?.takeIf { PaymentFormattingUtils.isValidMpesaShortcode(it) }

    val effectiveTill: String?
        get() = (unit?.mpesaTill ?: property.mpesaTill)
            ?.let { PaymentFormattingUtils.normalizeShortcode(it) }
            ?.takeIf { PaymentFormattingUtils.isValidMpesaShortcode(it) }

    val effectiveAccountRef: String?
        get() = if (effectivePaybill != null) {
            if (unit != null) {
                PaymentFormattingUtils.formatAccountReference(
                    prefix = unit.mpesaAccountPrefix ?: property.mpesaAccountPrefix,
                    unitNumber = unit.unitNumber
                )
            } else {
                PaymentFormattingUtils.sanitizeAccountToken(property.mpesaAccountPrefix ?: "")
                    .ifBlank { "UNIT-NO" }
            }
        } else null
}

/**
 * Renders high-contrast printable PNG posters containing ZXing QR matrices and exports
 * them via FileProvider without requiring external storage permissions.
 */
object PropertyQrPosterRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1480

    fun renderPosterBitmap(spec: PropertyQrPosterSpec): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Mist Blue architectural backdrop
        canvas.drawColor(Color.parseColor("#EDF2F7"))

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1E36") // MidnightInk
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 310f, headerPaint)

        val accentColor = when (spec.intent) {
            PropertyQrIntent.PAYMENT -> Color.parseColor("#0B8A42") // MpesaEmerald
            PropertyQrIntent.MAINTENANCE -> Color.parseColor("#2D5B8F") // MutedCobalt
            PropertyQrIntent.PROPERTY_HUB -> Color.parseColor("#1B3459") // MidnightSlate
        }

        // Brand pill + Scope pill
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("RENTFLOW PROPERTY NOTICE", 72f, 88f, brandPaint)

        val scopeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val scopeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val scopeWidth = scopeTextPaint.measureText(spec.scopeBadge) + 52f
        val scopeRect = RectF(WIDTH - 72f - scopeWidth, 50f, WIDTH - 72f, 106f)
        canvas.drawRoundRect(scopeRect, 28f, 28f, scopeBgPaint)
        canvas.drawText(spec.scopeBadge, scopeRect.left + 26f, 87f, scopeTextPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val propLabel = spec.property.name.ifBlank { "RentFlow Property" }.take(28)
        canvas.drawText(propLabel, 72f, 185f, titlePaint)

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 32f
        }
        val unitOrCity = buildList {
            spec.unit?.let { add("Unit ${it.unitNumber} (${it.unitTypeEnum().label})") }
            spec.property.city.takeIf { it.isNotBlank() }?.let(::add)
        }.joinToString(" • ").take(46)
        if (unitOrCity.isNotBlank()) {
            canvas.drawText(unitOrCity, 72f, 244f, subHeaderPaint)
        }

        // White QR poster body card
        val cardRect = RectF(64f, 344f, (WIDTH - 64).toFloat(), 1190f)
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C9D6E6")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 36f, 36f, cardFillPaint)
        canvas.drawRoundRect(cardRect, 36f, 36f, cardStrokePaint)

        val modeTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1E36")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(spec.headline, WIDTH / 2f, 430f, modeTitlePaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5B73")
            textSize = 27f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(spec.subtitle.take(66), WIDTH / 2f, 480f, bodyPaint)

        val areaChips = buildList {
            spec.category?.let { add("Category: ${it.label}") }
            spec.areaHint?.takeIf { it.isNotBlank() }?.let { add("Area: $it") }
            spec.priority?.takeIf { it != MaintenancePriority.MEDIUM }?.let { add("${it.label} Priority") }
        }.joinToString("  •  ")
        if (areaChips.isNotBlank() && spec.intent != PropertyQrIntent.PAYMENT) {
            val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2D5B8F")
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(areaChips.take(58), WIDTH / 2f, 526f, chipPaint)
        }

        // ZXing QR Matrix
        val matrix = spec.matrix ?: MpesaQrGenerator.encodeQrMatrix(spec.qrUri)
        if (matrix != null && matrix.size > 0) {
            val qrSize = 540f
            val qrLeft = (WIDTH - qrSize) / 2f
            val qrTop = 570f
            val quiet = 22f
            val frameRect = RectF(qrLeft - quiet, qrTop - quiet, qrLeft + qrSize + quiet, qrTop + qrSize + quiet)
            val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            canvas.drawRoundRect(frameRect, 24f, 24f, frameStroke)

            val moduleSize = qrSize / matrix.size.toFloat()
            val modulePaint = Paint().apply {
                color = Color.parseColor("#0F1E36")
                style = Paint.Style.FILL
                isAntiAlias = false
            }
            for (r in 0 until matrix.size) {
                for (c in 0 until matrix.size) {
                    if (matrix.isDarkAt(r, c)) {
                        val x = qrLeft + c * moduleSize
                        val y = qrTop + r * moduleSize
                        canvas.drawRect(x, y, x + moduleSize + 0.5f, y + moduleSize + 0.5f, modulePaint)
                    }
                }
            }
        }

        // Bottom info strip inside card or footer
        val footerRect = RectF(64f, 1220f, (WIDTH - 64).toFloat(), 1418f)
        val footerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFD")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(footerRect, 28f, 28f, footerFill)
        canvas.drawRoundRect(footerRect, 28f, 28f, cardStrokePaint)

        val footerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1E36")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5B73")
            textSize = 26f
        }

        val paymentLine = when {
            spec.intent == PropertyQrIntent.MAINTENANCE ->
                "Open RentFlow App → Scan QR → Confirm photo & description"
            spec.effectivePaybill != null ->
                "M-Pesa Paybill: ${PaymentFormattingUtils.formatShortcodeForDisplay(spec.effectivePaybill!!)}  •  Acc: ${spec.effectiveAccountRef}"
            spec.effectiveTill != null ->
                "M-Pesa Buy Goods Till: ${PaymentFormattingUtils.formatShortcodeForDisplay(spec.effectiveTill!!)}"
            else -> "Open RentFlow App → Scan QR to launch resident services"
        }
        canvas.drawText(
            if (spec.intent == PropertyQrIntent.MAINTENANCE) "How to Report an Issue" else "Resident Quick Instructions",
            100f,
            1285f,
            footerTitlePaint
        )
        canvas.drawText(paymentLine.take(64), 100f, 1340f, footerSubPaint)
        canvas.drawText(
            "Generated offline via RentFlow ZXing Property QR",
            100f,
            1384f,
            footerSubPaint
        )

        return bitmap
    }

    fun writePosterPngFile(context: Context, spec: PropertyQrPosterSpec): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeProp = spec.property.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "property" }
        val safeUnit = spec.unit?.unitNumber?.lowercase()?.replace(Regex("[^a-z0-9]+"), "_")?.trim('_')
        val scopePart = if (safeUnit.isNullOrBlank()) "building" else "unit_$safeUnit"
        val file = File(exportDir, "rentflow_qr_${safeProp}_${scopePart}_${spec.intent.uriHost}.png")
        val bitmap = renderPosterBitmap(spec)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    fun sharePosterPng(context: Context, spec: PropertyQrPosterSpec): Result<File> = runCatching {
        val file = writePosterPngFile(context, spec)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val targetLabel = if (spec.unit != null) {
            "${spec.property.name} Unit ${spec.unit.unitNumber}"
        } else {
            spec.property.name
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "RentFlow QR Poster — $targetLabel")
            putExtra(
                Intent.EXTRA_TEXT,
                "Printable ${spec.intent.label} QR Poster for $targetLabel.\nQR Link: ${spec.qrUri}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share RentFlow QR Poster").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        file
    }
}
