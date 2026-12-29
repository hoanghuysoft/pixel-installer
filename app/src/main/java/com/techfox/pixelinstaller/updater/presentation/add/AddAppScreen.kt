package com.techfox.pixelinstaller.updater.presentation.add

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.updater.domain.model.UpdateSourceType
import com.techfox.pixelinstaller.updater.presentation.InstalledAppItem
import com.techfox.pixelinstaller.updater.presentation.UpdatesViewModel
import com.techfox.pixelinstaller.updater.presentation.dialog.AppPickerDialog

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun AddAppScreen(
    viewModel: UpdatesViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialUrl: String = "",
    initialCategory: String = "",
    initialIncludePrereleases: Boolean = false,
    initialTargetPackageName: String? = null,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var urlText by remember(initialUrl) { mutableStateOf(initialUrl) }
    var categoryText by remember(initialCategory) { mutableStateOf(initialCategory) }
    var customRegexText by remember { mutableStateOf("") }
    var includePrereleases by remember(initialIncludePrereleases) { mutableStateOf(initialIncludePrereleases) }
    var selectedApp by remember { mutableStateOf<InstalledAppItem?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }

    val detectedSourceType = remember(urlText) {
        if (urlText.isBlank()) null else UpdateSourceType.fromUrl(urlText)
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    Text(
                        text = stringResource(R.string.updates_dialog_title),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.basicMarquee(),
                    )
                },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = onBackClick,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        containerColor = Color.Transparent,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaxWidthContainer(
                    maxWidth = 680.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = Spacing.L, vertical = Spacing.M),
                ) {
                    Button(
                        onClick = {
                            viewModel.addTrackedAppFromUrl(
                                context = context,
                                url = urlText.trim(),
                                includePrereleases = includePrereleases,
                                targetPackageName = selectedApp?.packageName ?: initialTargetPackageName,
                                category = categoryText.trim().takeIf { it.isNotBlank() },
                                onSuccess = onBackClick,
                            )
                        },
                        enabled = urlText.isNotBlank() && !uiState.isAdding,
                        shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        if (uiState.isAdding) {
                            androidx.compose.material3.LoadingIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(Spacing.S))
                            Text("Fetching Release Info…")
                        } else {
                            Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(Spacing.S))
                            Text(stringResource(R.string.updates_dialog_add_btn))
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        MaxWidthContainer(
            maxWidth = 680.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.L, vertical = Spacing.M),
            verticalArrangement = Arrangement.spacedBy(Spacing.L),
        ) {
            // Source URL Section
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "App Source URL",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (detectedSourceType != null && detectedSourceType != UpdateSourceType.UNKNOWN) {
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = detectedSourceType.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = Spacing.S, vertical = Spacing.XS),
                            )
                        }
                    }
                }

                androidx.compose.material3.SegmentedListItem(
                    selected = false,
                    onClick = {},
                    colors = androidx.compose.material3.ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    shapes = androidx.compose.material3.ListItemDefaults.segmentedShapes(index = 0, count = 1),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.XS),
                        verticalArrangement = Arrangement.spacedBy(Spacing.M),
                    ) {
                        Text(
                            text = "Paste a GitHub repository, GitLab, Codeberg, F-Droid package, or direct APK URL.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = urlText,
                            onValueChange = { urlText = it },
                            label = { Text(stringResource(R.string.updates_dialog_url_label)) },
                            placeholder = { Text("https://github.com/owner/repo") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Link, contentDescription = null)
                            },
                            trailingIcon = {
                                if (urlText.isNotBlank()) {
                                    ExpressiveIconButton(
                                        onClick = { urlText = "" },
                                        icon = Icons.Rounded.Clear,
                                        contentDescription = "Clear",
                                        containerColor = Color.Transparent,
                                    )
                                } else {
                                    ExpressiveIconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            val clip = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                                            if (!clip.isNullOrBlank()) {
                                                urlText = clip.trim()
                                            }
                                        },
                                        icon = Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste",
                                        containerColor = Color.Transparent,
                                    )
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                            isError = !uiState.error.isNullOrBlank(),
                        )
                    }
                }
            }

            // Link to Installed App Section
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                Text(
                    text = "Installed App Link",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                androidx.compose.material3.SegmentedListItem(
                    selected = false,
                    onClick = { if (selectedApp == null) showAppPicker = true },
                    colors = androidx.compose.material3.ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    shapes = androidx.compose.material3.ListItemDefaults.segmentedShapes(index = 0, count = 1),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.XS),
                        verticalArrangement = Arrangement.spacedBy(Spacing.M),
                    ) {
                        if (selectedApp != null) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(Spacing.M),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedApp!!.appName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${selectedApp!!.packageName} (v${selectedApp!!.versionName})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    ExpressiveIconButton(
                                        onClick = { selectedApp = null },
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        containerColor = Color.Transparent,
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Optionally select an installed app to guarantee exact package matching and auto-version detection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            ExpressiveButton(
                                onClick = { showAppPicker = true },
                                text = "Pick from installed apps",
                                modifier = Modifier.fillMaxWidth(),
                                mode = ButtonMode.FilledTonal,
                                icon = Icons.Rounded.Apps,
                                height = 48.dp,
                            )
                        }
                    }
                }
            }

            // Configuration & Preferences Section (connected SegmentedListItem group)
            AddAppConfigSection(
                categoryText = categoryText,
                onCategoryChange = { categoryText = it },
                categories = uiState.categories,
                includePrereleases = includePrereleases,
                onIncludePrereleasesChange = { includePrereleases = it },
                customRegexText = customRegexText,
                onCustomRegexChange = { customRegexText = it },
            )

            Spacer(modifier = Modifier.height(60.dp))
        }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            installedApps = uiState.installedApps,
            isLoading = uiState.isLoadingInstalledApps,
            onLoadApps = { viewModel.loadInstalledApps(context) },
            onAppSelected = { app ->
                selectedApp = app
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false },
        )
    }
}
