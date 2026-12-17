package com.tk.myapp.feature.imagepdf

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.Locale

/** Helpers for detecting image-only shares. */
object SharedImages {
    fun extractUris(intent: Intent): List<Uri> = when (intent.action) {
        Intent.ACTION_SEND -> listOfNotNull(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        )
        Intent.ACTION_SEND_MULTIPLE -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }
        else -> emptyList()
    }

    /** True when the share contains at least one file and every file is an image. */
    fun isImageOnlyShare(context: Context, intent: Intent): Boolean {
        val uris = extractUris(intent)
        if (uris.isEmpty()) return false
        return uris.all { uri ->
            val type = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                ?: intent.type
            type?.startsWith("image/") == true
        }
    }

    /** Copies [source] as an explicit intent for [target], re-granting read access to its files. */
    fun forward(context: Context, source: Intent, target: Class<*>): Intent {
        val uris = extractUris(source)
        return Intent(source).apply {
            setClass(context, target)
            if (uris.isNotEmpty()) {
                clipData = ClipData.newRawUri(null, uris.first()).also { clip ->
                    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

/** Decodes shared images and merges them into a single PDF, one image per page. */
object ImagePdfWriter {
    private const val PAGE_WIDTH_PT = 595f // A4 width in points
    private const val MAX_IMAGE_EDGE_PX = 2400
    private const val JPEG_QUALITY = 90

    /** Decodes [uri] with EXIF orientation applied and its long edge at most [maxEdge] pixels. */
    fun decode(context: Context, uri: Uri, maxEdge: Int): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        if (longEdge <= 0) return@runCatching null
        var sample = 1
        while (longEdge / (sample * 2) >= maxEdge) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return@runCatching null
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = orientationMatrix(orientation)
        val scale = maxEdge.toFloat() / maxOf(decoded.width, decoded.height)
        if (scale < 1f) matrix.postScale(scale, scale)
        if (matrix.isIdentity) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        }
    }.getOrNull()

    private fun orientationMatrix(orientation: Int) = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
        }
    }

    /**
     * Writes [uris] as a PDF to [output]. Each image becomes one page whose size matches the
     * image's aspect ratio at A4 width. Images are embedded as JPEG, so the file stays small.
     */
    fun write(
        context: Context,
        uris: List<Uri>,
        output: File,
        onProgress: (done: Int) -> Unit = {}
    ) {
        require(uris.isNotEmpty()) { "No images to merge." }
        CountingOutputStream(output.outputStream().buffered()).use { out ->
            val offsets = mutableMapOf<Int, Long>()
            fun beginObject(number: Int) {
                offsets[number] = out.count
                out.ascii("$number 0 obj\n")
            }

            out.write("%PDF-1.4\n%".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), '\n'.code.toByte()))

            // Object numbers: 1 catalog, 2 page tree, then page/content/image triples.
            val pageNumbers = uris.indices.map { 3 + it * 3 }
            beginObject(1)
            out.ascii("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            beginObject(2)
            out.ascii(
                "<< /Type /Pages /Kids [${pageNumbers.joinToString(" ") { "$it 0 R" }}] " +
                    "/Count ${uris.size} >>\nendobj\n"
            )

            uris.forEachIndexed { index, uri ->
                val pageObj = pageNumbers[index]
                val contentObj = pageObj + 1
                val imageObj = pageObj + 2
                val bitmap = decode(context, uri, MAX_IMAGE_EDGE_PX)
                    ?: error("Couldn't read image ${index + 1}.")
                val width = bitmap.width
                val height = bitmap.height
                val jpeg = toOpaqueJpeg(bitmap)
                bitmap.recycle()

                val pageWidth = PAGE_WIDTH_PT
                val pageHeight = PAGE_WIDTH_PT * height / width
                val w = "%.2f".format(Locale.US, pageWidth)
                val h = "%.2f".format(Locale.US, pageHeight)

                beginObject(pageObj)
                out.ascii(
                    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] " +
                        "/Resources << /XObject << /Im0 $imageObj 0 R >> >> " +
                        "/Contents $contentObj 0 R >>\nendobj\n"
                )

                val content = "q $w 0 0 $h 0 0 cm /Im0 Do Q".toByteArray(Charsets.US_ASCII)
                beginObject(contentObj)
                out.ascii("<< /Length ${content.size} >>\nstream\n")
                out.write(content)
                out.ascii("\nendstream\nendobj\n")

                beginObject(imageObj)
                out.ascii(
                    "<< /Type /XObject /Subtype /Image /Width $width /Height $height " +
                        "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode " +
                        "/Length ${jpeg.size} >>\nstream\n"
                )
                out.write(jpeg)
                out.ascii("\nendstream\nendobj\n")

                onProgress(index + 1)
            }

            val objectCount = 2 + uris.size * 3
            val xrefOffset = out.count
            out.ascii("xref\n0 ${objectCount + 1}\n0000000000 65535 f \n")
            for (number in 1..objectCount) {
                out.ascii("%010d 00000 n \n".format(Locale.US, offsets.getValue(number)))
            }
            out.ascii("trailer\n<< /Size ${objectCount + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        }
    }

    /** JPEG has no alpha, so transparent images are flattened onto white first. */
    private fun toOpaqueJpeg(bitmap: Bitmap): ByteArray {
        val source = if (bitmap.hasAlpha()) {
            Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
                Canvas(it).apply {
                    drawColor(Color.WHITE)
                    drawBitmap(bitmap, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
        } else {
            bitmap
        }
        return ByteArrayOutputStream().use { bytes ->
            source.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, bytes)
            if (source !== bitmap) source.recycle()
            bytes.toByteArray()
        }
    }

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var count = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }

        fun ascii(text: String) = write(text.toByteArray(Charsets.US_ASCII))
    }
}
