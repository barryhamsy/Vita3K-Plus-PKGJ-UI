package org.pkgj.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PkgjScreen(
    manager: PkgjManager,
    installedTitleIds: Set<String>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (manager.items.isEmpty() && !manager.loadingCatalog) {
            manager.loadCatalog(forceRefresh = false)
        }
    }

    val query = manager.searchQuery.trim()
    val filteredItems = remember(manager.items, query) {
        if (query.isEmpty()) {
            manager.items
        } else {
            manager.items.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.titleId.contains(query, ignoreCase = true) ||
                    it.region.contains(query, ignoreCase = true)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PKGj Store (${filteredItems.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { manager.loadCatalog(forceRefresh = true) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Catalog")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF061B44),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        containerColor = Color(0xFF071530)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PkgjCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = manager.selectedCategory == cat,
                        onClick = { manager.selectCategory(cat) },
                        label = { Text(cat.label) }
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = manager.searchQuery,
                    onValueChange = { manager.updateSearch(it) },
                    placeholder = { Text("Search title or ID...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (manager.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { manager.updateSearch("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                manager.loadingCatalog -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color(0xFF38BDF8))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Loading NoPayStation catalog...", color = Color.White)
                        }
                    }
                }
                manager.catalogError != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(manager.catalogError ?: "Error", color = Color(0xFFFCA5A5))
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { manager.loadCatalog(forceRefresh = true) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredItems, key = { it.contentId }) { item ->
                            val status = manager.itemStatuses[item.contentId]
                            val installed = VitaInstallTracker.isInstalled(context, item.titleId, installedTitleIds)
                            val downloadedPath = if (!installed && status?.downloading != true) {
                                VitaInstallTracker.resolvePkgPath(context, item)
                            } else {
                                null
                            }
                            PkgjItemRow(
                                item = item,
                                installed = installed,
                                downloadedNotInstalled = downloadedPath != null,
                                status = status,
                                onDownload = { manager.downloadAndAutoInstall(item) },
                                onInstall = { manager.installDownloaded(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PkgjItemRow(
    item: PkgjItem,
    installed: Boolean,
    downloadedNotInstalled: Boolean,
    status: PkgjItemStatus?,
    onDownload: () -> Unit,
    onInstall: () -> Unit
) {
    val sizeMb = item.sizeBytes / (1024f * 1024f)
    Surface(
        color = Color(0xFF0F244D),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.titleId} • ${item.region} • ${"%.1f".format(sizeMb)} MB",
                    color = Color(0xFF93C5FD),
                    fontSize = 12.sp
                )
                if (status != null && (status.downloading || status.installing)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { status.progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (status.downloading) "Downloading ${status.progress}%..." else "Installing ${status.progress}%...",
                        color = Color(0xFFBAE6FD),
                        fontSize = 11.sp
                    )
                } else if (status?.error != null) {
                    Text(text = status.error, color = Color(0xFFFCA5A5), fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            when {
                status?.downloading == true || status?.installing == true -> {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                installed -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Installed", color = Color(0xFF4ADE80), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
                downloadedNotInstalled -> {
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Install", fontSize = 12.sp)
                    }
                }
                else -> {
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
