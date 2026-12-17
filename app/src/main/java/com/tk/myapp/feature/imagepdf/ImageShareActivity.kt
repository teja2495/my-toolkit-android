package com.tk.myapp.feature.imagepdf

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tk.myapp.feature.phoneintegration.PhoneFileRepository
import com.tk.myapp.feature.phoneintegration.PhoneIntegrationController
import com.tk.myapp.feature.phoneintegration.PhoneIntegrationService
import com.tk.myapp.feature.phoneintegration.ShareHandlingMode
import com.tk.myapp.ui.screens.ImageShareFlow
import com.tk.myapp.ui.theme.MyAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shown when only images are shared to Toolkit. Lets the user send them to the Mac or merge
 * them into a PDF, arrange the pages, and save it to Downloads.
 */
class ImageShareActivity : ComponentActivity() {
    private val viewModel: ImagePdfViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val uris = SharedImages.extractUris(intent)
        if (uris.isEmpty()) {
            finish()
            return
        }
        viewModel.load(uris)
        val connectedMac = PhoneIntegrationController.getInstance(this).uiState.value.connectedPeerName
        setContent {
            MyAppTheme {
                ImageShareFlow(
                    viewModel = viewModel,
                    connectedMac = connectedMac,
                    onSendToMac = ::sendToMac,
                    onOpenPdf = ::openPdf,
                    onFinish = ::finish
                )
            }
        }
    }

    private fun sendToMac() {
        ContextCompat.startForegroundService(this, Intent(this, PhoneIntegrationService::class.java))
        val controller = PhoneIntegrationController.getInstance(this)
        controller.start()
        controller.handleShareIntent(intent = intent, mode = ShareHandlingMode.Background)
        finish()
    }

    private fun openPdf(uri: Uri) {
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(view) }
            .onFailure { Toast.makeText(this, "No app found to open PDFs.", Toast.LENGTH_SHORT).show() }
        finish()
    }
}

data class PdfPage(val id: Int, val uri: Uri)

sealed interface PdfSaveState {
    data object Idle : PdfSaveState
    data class Saving(val done: Int, val total: Int) : PdfSaveState
    data class Saved(val uri: Uri, val filename: String) : PdfSaveState
    data class Failed(val message: String) : PdfSaveState
}

class ImagePdfViewModel(application: Application) : AndroidViewModel(application) {
    private var originalOrder: List<PdfPage> = emptyList()

    val pages = mutableStateListOf<PdfPage>()
    val thumbnails = mutableStateMapOf<Int, Bitmap>()
    var showArrange by mutableStateOf(false)
    var fileName by mutableStateOf(defaultFileName())
    var saveState by mutableStateOf<PdfSaveState>(PdfSaveState.Idle)
        private set

    val isReordered: Boolean get() = pages.toList() != originalOrder.filter { it in pages }

    fun load(uris: List<Uri>) {
        if (originalOrder.isNotEmpty()) return
        originalOrder = uris.mapIndexed { index, uri -> PdfPage(index, uri) }
        pages.addAll(originalOrder)
        val context = getApplication<Application>()
        originalOrder.forEach { page ->
            viewModelScope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    ImagePdfWriter.decode(context, page.uri, THUMBNAIL_EDGE_PX)
                }
                if (bitmap != null) thumbnails[page.id] = bitmap
            }
        }
    }

    fun move(from: Int, to: Int) {
        if (from == to || from !in pages.indices || to !in pages.indices) return
        pages.add(to, pages.removeAt(from))
    }

    fun remove(page: PdfPage) {
        if (pages.size > 1) pages.remove(page)
    }

    fun resetOrder() {
        val remaining = pages.toSet()
        pages.clear()
        pages.addAll(originalOrder.filter { it in remaining })
    }

    fun dismissError() {
        if (saveState is PdfSaveState.Failed) saveState = PdfSaveState.Idle
    }

    fun save() {
        if (saveState is PdfSaveState.Saving) return
        val context = getApplication<Application>()
        val ordered = pages.map { it.uri }
        val name = fileName.trim().removeSuffix(".pdf").ifBlank { defaultFileName() } + ".pdf"
        saveState = PdfSaveState.Saving(0, ordered.size)
        viewModelScope.launch {
            saveState = runCatching {
                withContext(Dispatchers.IO) {
                    val temp = File(context.cacheDir, "image-pdf-${System.currentTimeMillis()}.pdf")
                    try {
                        ImagePdfWriter.write(context, ordered, temp) { done ->
                            viewModelScope.launch {
                                if (saveState is PdfSaveState.Saving) {
                                    saveState = PdfSaveState.Saving(done, ordered.size)
                                }
                            }
                        }
                        val uri = PhoneFileRepository(context)
                            .saveIncomingSharedFile(name, "application/pdf", temp)
                        PdfSaveState.Saved(uri, name)
                    } finally {
                        temp.delete()
                    }
                }
            }.getOrElse { PdfSaveState.Failed(it.message ?: "Couldn't create the PDF.") }
        }
    }

    private fun defaultFileName(): String =
        "Images " + SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.US).format(Date())

    private companion object {
        const val THUMBNAIL_EDGE_PX = 600
    }
}
