package io.appfactory.veilcam.domain.sample

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Creates a realistic synthetic Darkroom Sample JPEG on disk containing:
 * - Real EXIF GPS coordinates, camera make/model, serial number, timestamp, and XMP packet
 * - Two stylized faces, a high-contrast license plate, a real ZXing QR badge, and PII contact card
 * So first-time users and QA can test 100% of VeilCam's redaction & EXIF diff tools in 1 tap.
 */
object SampleDarkroomGenerator {
    suspend fun generateSamplePhotoUri(context: Context): Uri = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawBackdrop(canvas, width, height)
        drawFacePortrait(canvas, cx = 310f, cy = 340f, scale = 1.0f, label = "Subject")
        drawFacePortrait(canvas, cx = 760f, cy = 365f, scale = 0.88f, label = "Bystander")
        drawVehiclePlate(canvas, left = 250f, top = 670f, right = 830f, bottom = 840f)
        drawDocumentCard(canvas, left = 90f, top = 920f, right = 990f, bottom = 1350f)

        val dir = File(context.filesDir, "samples").apply { mkdirs() }
        val outFile = File(dir, "veilcam_sample_street_doc.jpg")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        bitmap.recycle()

        val exif = ExifInterface(outFile)
        exif.setLatLong(37.77493, -122.41942)
        exif.setAttribute(ExifInterface.TAG_MAKE, "Google")
        exif.setAttribute(ExifInterface.TAG_MODEL, "Pixel 9 Pro")
        exif.setAttribute(ExifInterface.TAG_BODY_SERIAL_NUMBER, "SN-9482-VCAM-771")
        exif.setAttribute(ExifInterface.TAG_LENS_MODEL, "Pixel 50MP f/1.68")
        exif.setAttribute(ExifInterface.TAG_CAMERA_OWNER_NAME, "Demo Photographer")
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:11:30 14:22:08")
        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "-08:00")
        exif.setAttribute(
            ExifInterface.TAG_USER_COMMENT,
            "Captured outside Golden Gate Park lab",
        )
        exif.setAttribute(
            ExifInterface.TAG_XMP,
            "<x:xmpmeta><dc:creator>VeilCamSample</dc:creator></x:xmpmeta>",
        )
        exif.saveAttributes()

        Uri.fromFile(outFile)
    }

    private fun drawBackdrop(canvas: Canvas, width: Int, height: Int) {
        val bg = Paint().apply { color = Color.rgb(26, 30, 38) }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        val grid =
            Paint().apply {
                color = Color.rgb(42, 48, 60)
                strokeWidth = 2f
            }
        for (x in 0..width step 90) {
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), height.toFloat(), grid)
        }
        for (y in 0..height step 90) {
            canvas.drawLine(0f, y.toFloat(), width.toFloat(), y.toFloat(), grid)
        }
    }

    private fun drawFacePortrait(canvas: Canvas, cx: Float, cy: Float, scale: Float, label: String) {
        val r = (132f * scale).toInt().coerceAtLeast(32)
        val size = (r * 2.4f).toInt()
        val faceBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val center = size / 2f

        for (py in 0 until size) {
            for (px in 0 until size) {
                sampleFacePixel(px - center, py - center, r.toFloat())?.let { color ->
                    faceBmp.setPixel(px, py, color)
                }
            }
        }
        canvas.drawBitmap(faceBmp, cx - center, cy - center, null)
        faceBmp.recycle()

        val caption =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 188, 200)
                textSize = 26f
                textAlign = Paint.Align.CENTER
            }
        canvas.drawText(label, cx, cy + r * 1.38f, caption)
    }

    private fun sampleFacePixel(dx: Float, dy: Float, r: Float): Int? {
        val nx = dx / (r * 0.86f)
        val ny = dy / r
        val inHead = (nx * nx + ny * ny) <= 1f
        val hdx = dx / (r * 1.02f)
        val hdy = (dy + r * 0.25f) / (r * 0.96f)
        val inHair = (hdx * hdx + hdy * hdy) <= 1f
        val eyeDy = dy + r * 0.14f
        val eyeR2 = (r * 0.14f) * (r * 0.14f)
        val leftEyeDx = dx + r * 0.34f
        val rightEyeDx = dx - r * 0.34f
        val inEyes =
            (leftEyeDx * leftEyeDx + eyeDy * eyeDy <= eyeR2) ||
                (rightEyeDx * rightEyeDx + eyeDy * eyeDy <= eyeR2)
        val inMouth = kotlin.math.abs(dx) <= r * 0.28f && dy in (r * 0.32f)..(r * 0.44f)
        return when {
            inHead && inEyes -> Color.rgb(24, 24, 28)
            inHead && inMouth -> Color.rgb(156, 72, 72)
            inHead -> Color.rgb(228, 178, 146)
            inHair -> Color.rgb(38, 30, 28)
            else -> null
        }
    }

    private fun drawVehiclePlate(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val plateBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(242, 243, 246) }
        val border =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(28, 52, 92)
                style = Paint.Style.STROKE
                strokeWidth = 8f
            }
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, 20f, 20f, plateBg)
        canvas.drawRoundRect(rect, 20f, 20f, border)

        val plateText =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(16, 24, 42)
                textSize = 96f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
        canvas.drawText("7XKP-492", (left + right) / 2f, top + 122f, plateText)
    }

    private fun drawDocumentCard(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 247, 242) }
        canvas.drawRoundRect(RectF(left, top, right, bottom), 24f, 24f, cardPaint)

        val heading =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(17, 19, 24)
                textSize = 36f
                isFakeBoldText = true
            }
        val body =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(36, 40, 48)
                textSize = 32f
            }
        canvas.drawText("DELIVERY SLIP #8841", left + 38f, top + 68f, heading)
        canvas.drawText("Email: alex.mercer@example.org", left + 38f, top + 140f, body)
        canvas.drawText("Phone: (415) 555-0192", left + 38f, top + 202f, body)
        canvas.drawText("Addr: 742 Evergreen St", left + 38f, top + 264f, body)
        canvas.drawText("Auth QR:", left + 38f, top + 340f, body)

        drawSampleQr(canvas, left + 650f, top + 150f, size = 210)
    }

    private fun drawSampleQr(canvas: Canvas, left: Float, top: Float, size: Int) {
        val matrix = QRCodeWriter().encode("https://veilcam.local/pass/8841", BarcodeFormat.QR_CODE, size, size)
        val qrBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) {
                qrBmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        canvas.drawBitmap(qrBmp, left, top, null)
        qrBmp.recycle()
    }
}
