package com.rslab.bookhub

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.request.ImageRequest
import java.net.URLDecoder
import java.time.format.TextStyle

/**
 * ReaderScreen
 *
 * NOTE: Favorite button removed per request. All webview / progress / error behavior remains unchanged.
 */

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    url: String,
    onBack: () -> Unit,
    title: String?,
    author: String?,
    coverUrl: String?,
    reads: String?,
    category: String?
) {
    val context = LocalContext.current
    val decodedUrl = remember(url) { URLDecoder.decode(url, "UTF-8") }
    val decodedTitle = remember(title) { title?.let { URLDecoder.decode(it, "UTF-8") } ?: "" }
    val decodedAuthor = remember(author) { author?.let { URLDecoder.decode(it, "UTF-8") } ?: "" }
    val decodedCover = remember(coverUrl) { coverUrl?.let { URLDecoder.decode(it, "UTF-8") } ?: "" }
    val decodedReads = remember(reads) { reads?.let { URLDecoder.decode(it, "UTF-8") } ?: "" }
    val decodedCategory = remember(category) { category?.let { URLDecoder.decode(it, "UTF-8") } ?: "" }

    // local state for progress / error
    var progress by remember { mutableStateOf(0) }
    var hasError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Reader",
                        modifier = Modifier.heightIn(max = 40.dp),
                        fontStyle = MaterialTheme.typography.titleLarge.fontStyle,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        style = androidx.compose.ui.text.TextStyle(
                            shadow = Shadow(
                                color = Color.White,
                                blurRadius = 30f
                            )
                        )
                    )
                },
                modifier = Modifier.heightIn(max = 70.dp)
                    .shadow(20.dp, shape = RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp)),


                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                // Favorite button removed
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFE8EAF6),
                            Color(0xFFFFFFFF)
                        )
                    )
                )
                .padding(innerPadding)
        ) {
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = progress / 100f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = Color(0xFF3F51B5),
                    trackColor = Color(0xFFBBDEFB)
                )
            }

            if (hasError) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Failed to load book.",
                            fontSize = 18.sp,
                            color = Color.Gray
                        )
                        Text(
                            "Please check your internet connection.",
                            fontSize = 14.sp,
                            color = Color.LightGray
                        )
                        Button(
                            onClick = { hasError = false },
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    elevation = CardDefaults.cardElevation(8.dp)
                ) {
                    WebReaderView(
                        fileUrl = decodedUrl,
                        onProgress = { progress = it },
                        onError = { hasError = true }
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebReaderView(
    fileUrl: String,
    onProgress: (Int) -> Unit,
    onError: () -> Unit
) {
    // For PDFs, use Google Docs viewer for simple embedding
    val isPdf = fileUrl.endsWith(".pdf", ignoreCase = true)
    val finalUrl = if (isPdf) {
        "https://docs.google.com/gview?embedded=true&url=$fileUrl"
    } else {
        fileUrl
    }

    var savedScrollY by rememberSaveable { mutableStateOf(0) }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.allowContentAccess = true

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = false

                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        onError()
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.postDelayed({
                            view.scrollTo(0, savedScrollY)
                        }, 100)
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgress(newProgress)
                        view?.let { savedScrollY = it.scrollY }
                    }
                }

                loadUrl(finalUrl)
            }
        },
        update = { webView ->
            webView.loadUrl(finalUrl)
            webView.postDelayed({
                webView.scrollTo(0, savedScrollY)
            }, 200)
        },
        modifier = Modifier.fillMaxSize()
    )
}
