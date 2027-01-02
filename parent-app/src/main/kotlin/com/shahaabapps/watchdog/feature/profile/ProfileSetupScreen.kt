package com.shahaabapps.watchdog.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The pale blue that fades down from the top of a plain page, and how far it reaches. */
private val TOP_TINT = Color(0xFFE6F0FF)
private val TOP_TINT_DARK = Color(0xFF1B2A52)
private val TOP_TINT_REACH = 216.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    /** When the screen is reached to edit an existing profile, a Back button returns here; null during first-time setup. */
    onBack: (() -> Unit)? = null,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                if (bytes != null) viewModel.onPhotoPicked(bytes)
            }
        }
    }

    val tint = if (AppTheme.colors.dark) TOP_TINT_DARK else TOP_TINT
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0f)), endY = TOP_TINT_REACH.toPx())) }
            .systemBarsPadding(),
    ) {
        // The page's name, centred in a 56 dp bar. When editing an existing profile, a Back button sits at the start.
        Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 4.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onBack),
                ) {
                    Icon(
                        OkIcons.Back,
                        contentDescription = str(R.string.p_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(
                str(R.string.p_your_profile),
                style = OkType.childName.copy(fontSize = 19.sp, lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.lg, end = Spacing.lg, top = 6.dp, bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Shapes.tile)
                    .clickable(role = Role.Button) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .padding(vertical = Spacing.xs),
            ) {
                Box(
                    modifier = Modifier.size(92.dp).clip(CircleShape).background(AppTheme.colors.selected),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.photoUrl != null) {
                        AsyncImage(
                            model = state.photoUrl,
                            contentDescription = str(R.string.p_profile_photo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = AppTheme.colors.accent,
                            modifier = Modifier.size(52.dp),
                        )
                    }
                }
                Text(
                    text = if (state.isUploadingPhoto) str(R.string.p_uploading) else str(R.string.p_tap_to_add_a_photo),
                    style = OkType.label,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = Spacing.md),
                )
            }

            OkField(str(R.string.p_name), state.name, viewModel::onNameChange)
            DateRow(dateOfBirthMillis = state.dateOfBirthMillis, onClick = { showDatePicker = true })

            if (state.errorMessage != null) {
                Text(text = state.errorMessage!!, color = AppTheme.colors.destructive, style = OkType.small)
            }
        }
        CupertinoPrimaryButton(
            text = when {
                state.isSaving -> str(R.string.p_saving)
                onBack != null -> str(R.string.p_save)
                else -> str(R.string.p_t_continue)
            },
            onClick = { viewModel.save(onSaved) },
            enabled = state.canSave,
            modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = 24.dp),
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.dateOfBirthMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let(viewModel::onDateOfBirthSelected)
                    showDatePicker = false
                }) { Text(str(R.string.p_done)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(str(R.string.p_cancel)) }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DateRow(
    dateOfBirthMillis: Long?,
    onClick: () -> Unit,
) {
    val formatter = remember { SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()) }
    // The same name line and box as the field above it: 15 sp / 600, 7 dp under it, 54 dp tall, 17 sp inside.
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            str(R.string.p_date_of_birth),
            style = OkType.small.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(Shapes.field)
                .background(AppTheme.colors.card)
                .border(BorderStroke(1.5.dp, AppTheme.colors.strongLine), Shapes.field)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = dateOfBirthMillis?.let { formatter.format(Date(it)) } ?: str(R.string.p_choose_a_date),
                style = OkType.body.copy(fontSize = 17.sp),
                color = if (dateOfBirthMillis == null) AppTheme.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            // The small calendar at the end of the box, as a date box has in the design.
            Icon(
                OkIcons.Calendar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
