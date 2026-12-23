package com.example.purepdfviewer.feature.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

@Composable
fun HomeScreen(
    onOpenPdf: (Uri) -> Unit,
    onOpenRecent: () -> Unit,
    onHelp: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val cachedUri = copyUriToCache(context, uri)
            onOpenPdf(cachedUri)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFFF0F0F2) // Light gray background matching reference
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // Center Watermark Text "Pure PDF Viewer"
            Text(
                text = "Pure PDF Viewer",
                fontSize = 28.sp,
                fontWeight = FontWeight.Normal,
                fontStyle = FontStyle.Italic,
                color = Color.LightGray.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.Center)
            )

            // Top Menu Button
            Box(
                modifier = Modifier
                    .padding(16.dp)
                    .align(Alignment.TopEnd)
            ) {
                Surface(
                    onClick = { menuExpanded = true },
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE8E2F3), // Light lavender tint
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            tint = Color(0xFF4A3B5C)
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Open...") },
                        onClick = {
                            menuExpanded = false
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open recent...") },
                        onClick = {
                            menuExpanded = false
                            // If recent cached PDF exists, open it, else launch picker
                            val cacheFile = File(context.cacheDir, "current_pdf.pdf")
                            if (cacheFile.exists()) {
                                onOpenPdf(Uri.fromFile(cacheFile))
                            } else {
                                pdfPickerLauncher.launch(arrayOf("application/pdf"))
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Go to page...", color = Color.Gray) },
                        onClick = {
                            // Disabled when no PDF open on HomeScreen
                        },
                        enabled = false
                    )
                    DropdownMenuItem(
                        text = { Text("PDF Information", color = Color.Gray) },
                        onClick = {
                            // Disabled when no PDF open on HomeScreen
                        },
                        enabled = false
                    )
                    DropdownMenuItem(
                        text = { Text("Help") },
                        onClick = {
                            menuExpanded = false
                            showHelpDialog = true
                            onHelp()
                        }
                    )
                }
            }
        }
    }

    if (showHelpDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Help & Usage", fontWeight = FontWeight.Bold) },
            text = {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Tap 'Open...' in the menu to pick and view any PDF file from your device.",
                        fontSize = 14.sp
                    )
                    Text(
                        text = "2. Tap 'Open recent...' to re-open the last viewed document.",
                        fontSize = 14.sp
                    )
                    Text(
                        text = "3. Inside the viewer, use the top toolbar options to Share, Open in another app, or Jump to a specific page.",
                        fontSize = 14.sp
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(onClick = { showHelpDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

private fun copyUriToCache(context: Context, uri: Uri): Uri {
    return try {
        try {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
        } catch (_: Exception) {
        }

        val inputStream = context.contentResolver.openInputStream(uri)
        if (inputStream != null) {
            val cacheFile = File(context.cacheDir, "current_pdf.pdf")
            cacheFile.outputStream().use { output ->
                inputStream.copyTo(output)
            }
            inputStream.close()
            Uri.fromFile(cacheFile)
        } else {
            uri
        }
    } catch (e: Exception) {
        e.printStackTrace()
        uri
    }
}


