package com.shahaabapps.shield.feature.pairing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.PairingCodec
import com.shahaabapps.core.model.PairingData
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.OkSkyPage
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R

@Composable
fun PairingScreen(
    child: ChildAccount,
    modifier: Modifier = Modifier,
    keysViewModel: PairingKeysViewModel = hiltViewModel(),
) {
    val publicKey by keysViewModel.publicKeyB64.collectAsStateWithLifecycle()
    val code by keysViewModel.code.collectAsStateWithLifecycle()
    val codeError by keysViewModel.error.collectAsStateWithLifecycle()
    val restoring by keysViewModel.restoring.collectAsStateWithLifecycle()
    if (restoring) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(str(R.string.k_bringing_your_rules_back)) },
            text = { Text(str(R.string.k_your_parent_is_restoring_this)) },
            confirmButton = { },
        )
    }
    val qrBitmap = remember(child.childId, code, publicKey) {
        code?.let { QrCodeGenerator.generate(PairingCodec.encode(PairingData(child.childId, it, publicKey))) }
    }

    val name = child.profile.name.ifBlank { null }
    OkSkyPage(
        title = str(R.string.k_let_a_parent_scan_this),
        subtitle = "${name?.let { "Hi $it. " }.orEmpty()}They open Okiddo, tap Add a child and point the camera here.",
        onBack = null,
        modifier = modifier,
    ) {
        // The code stays dark on white, on any theme, so it scans.
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(26.dp))
                .background(Color.White)
                .border(BorderStroke(1.5.dp, AppTheme.colors.separator), RoundedCornerShape(26.dp))
                .padding(Spacing.md),
            contentAlignment = Alignment.Center,
        ) {
            if (qrBitmap != null) {
                Image(bitmap = qrBitmap, contentDescription = str(R.string.k_pairing_qr_code), modifier = Modifier.size(200.dp))
            } else {
                Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                    AppLoader(size = 28.dp, color = QR_INK, strokeWidth = 3.dp)
                }
            }
        }

        codeError?.let { Text(it, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center) }
        Text(
            text = code?.let { "${it.take(HALF_CODE)} ${it.drop(HALF_CODE)}" } ?: "\u2026",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            letterSpacing = 6.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(AppTheme.colors.soft)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        )
        Text(
            str(R.string.k_or_they_type_this_code_it_changes),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.mainButton)
                .background(AppTheme.colors.soft)
                .padding(horizontal = Spacing.md, vertical = 16.dp),
        ) {
            AppLoader(size = 16.dp, color = AppTheme.colors.secondaryLabel, strokeWidth = 2.dp)
            Text(
                str(R.string.k_waiting_for_a_parent),
                style = OkType.label,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = Spacing.sm),
            )
        }
    }
}

private val QR_INK = Color(0xFF14213D)
private const val HALF_CODE = 4
