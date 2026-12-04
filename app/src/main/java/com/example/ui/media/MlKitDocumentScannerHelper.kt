package com.example.ui.media

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.IntentSender
import android.graphics.Bitmap
import com.example.data.ai.DocumentOcrExtraction
import com.example.domain.finance.MlKitDocumentOcrParser
import com.example.domain.model.DocumentType
import com.example.domain.model.ScannedDocument
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object MlKitDocumentScannerHelper {

    fun findActivity(context: Context): Activity? =
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()

    fun buildScannerOptions(
        pageLimit: Int = ScannedDocument.MAX_PAGES,
        allowGalleryImport: Boolean = true
    ): GmsDocumentScannerOptions =
        GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(allowGalleryImport)
            .setPageLimit(pageLimit.coerceIn(1, ScannedDocument.MAX_PAGES))
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

    suspend fun requestScannerIntentSender(
        activity: Activity,
        remainingPages: Int = ScannedDocument.MAX_PAGES
    ): Result<IntentSender> = runCatching {
        val options = buildScannerOptions(pageLimit = remainingPages.coerceIn(1, ScannedDocument.MAX_PAGES))
        val client = GmsDocumentScanning.getClient(options)
        suspendCancellableCoroutine { cont ->
            client.getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    if (cont.isActive) cont.resume(intentSender)
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
        }
    }

    data class MlKitOcrOutcome(
        val extraction: DocumentOcrExtraction,
        val rawText: String
    )

    suspend fun recognizeTextWithRawFromBitmaps(
        bitmaps: List<Bitmap>,
        hintType: DocumentType? = null
    ): Result<MlKitOcrOutcome> = withContext(Dispatchers.Default) {
        runCatching {
            val pagesToScan = bitmaps.take(ScannedDocument.MAX_PAGES)
            require(pagesToScan.isNotEmpty()) { "Capture or import a page before running OCR." }

            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val combinedText = buildString {
                    for (bitmap in pagesToScan) {
                        val image = InputImage.fromBitmap(bitmap, 0)
                        val visionText = suspendCancellableCoroutine { cont ->
                            recognizer.process(image)
                                .addOnSuccessListener { result ->
                                    if (cont.isActive) cont.resume(result)
                                }
                                .addOnFailureListener { err ->
                                    if (cont.isActive) cont.resumeWithException(err)
                                }
                        }
                        if (visionText.text.isNotBlank()) {
                            if (isNotEmpty()) append('\n')
                            append(visionText.text)
                        }
                    }
                }
                MlKitOcrOutcome(
                    extraction = MlKitDocumentOcrParser.parse(
                        rawText = combinedText,
                        hintType = hintType
                    ),
                    rawText = combinedText
                )
            } finally {
                runCatching { recognizer.close() }
            }
        }
    }

    suspend fun recognizeTextFromBitmaps(
        bitmaps: List<Bitmap>,
        hintType: DocumentType? = null
    ): Result<DocumentOcrExtraction> =
        recognizeTextWithRawFromBitmaps(bitmaps, hintType).map { it.extraction }
}
