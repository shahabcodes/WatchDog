package com.shahaabapps.shield.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.PageButton
import com.shahaabapps.shield.ui.PageButtonKind
import com.shahaabapps.shield.ui.StartType
import com.shahaabapps.shield.ui.pageWash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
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

    // `.body.pad.top0`: the pale wash from the very top, 18 under the status bar, 20 at the sides, 48 below, 16 between parts.
    Column(
        modifier = modifier
            .fillMaxSize()
            .pageWash(AppTheme.colors.groupedBackground, AppTheme.colors.wash)
            .systemBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // The questions scroll; the two buttons stay at the bottom of the page.
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                str(R.string.k_who_is_this_phone_for),
                style = StartType.title,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Shapes.tile)
                    .clickable(role = Role.Button) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
            ) {
                if (state.photoUrl != null) {
                    AsyncImage(
                        model = state.photoUrl,
                        contentDescription = str(R.string.k_profile_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(FACE).clip(CircleShape).background(AppTheme.colors.selected),
                    )
                } else {
                    // Until a photo is chosen: the character every child starts with, on its blue.
                    ChildFace(name = state.name, childKey = "", size = FACE)
                }
                Text(
                    text = if (state.isUploadingPhoto) str(R.string.k_uploading) else str(R.string.k_tap_to_add_a_photo),
                    style = OkType.body.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            OkField(str(R.string.k_first_name), state.name, viewModel::onNameChange)

            // Drawn like the field above it, with a calendar at its end.
            val formatter = remember { SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()) }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    str(R.string.k_date_of_birth),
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
                        .clickable(role = Role.Button) { showDatePicker = true }
                        .padding(horizontal = 16.dp),
                ) {
                    val chosen = state.dateOfBirthMillis
                    Text(
                        text = chosen?.let { formatter.format(Date(it)) } ?: str(R.string.k_choose_a_date),
                        style = OkType.body.copy(fontSize = 17.sp),
                        color = if (chosen == null) AppTheme.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        OkIcons.Calendar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (state.errorMessage != null) {
                Text(text = state.errorMessage!!, color = AppTheme.colors.destructive, style = OkType.small)
            }
        }

        PageButton(
            text = if (state.isSaving) str(R.string.k_saving) else str(R.string.k_t_continue),
            kind = PageButtonKind.Primary,
            enabled = state.canSave,
            onClick = { viewModel.save(onSaved) },
        )

        // A phone that was set up before: skip the name and date. The parent brings
        // the rules back and the first details return by themselves. Plain words, no fill.
        PageButton(
            text = str(R.string.k_this_phone_was_here_before),
            kind = PageButtonKind.Plain,
            enabled = !state.isSaving,
            onClick = { viewModel.beginReconnect(onSaved) },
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
                }) { Text(str(R.string.k_done)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(str(R.string.k_cancel)) }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private val FACE = 92.dp
