package com.shahaabapps.watchdog.feature.auth

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R

private val WORDMARK_BLUE = Color(0xFF1B5BE0)

/** The sheet's share of the welcome page: the sky takes the rest. */
private val WELCOME_SHEET = 300.dp
private val WELCOME_OVERLAP = 26.dp

/** Signed out: the family on the sky, then the name, what the app is for and the two ways in. */
@Composable
internal fun WelcomeScreen(onCreateAccount: () -> Unit, onSignIn: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(AUTH_PAGE)) {
        Box(Modifier.fillMaxWidth().height(maxHeight - WELCOME_SHEET).authSky(AppTheme.colors.dark)) {
            // The parents at the back, the children in front, as in the prototype.
            Figure(com.shahaabapps.core.ui.R.drawable.ok_grownup_dad, wide = 236.dp, across = (-88).dp, up = 118.dp)
            Figure(com.shahaabapps.core.ui.R.drawable.ok_grownup_nadia, wide = 236.dp, across = 84.dp, up = 126.dp)
            Figure(ChildCharacter.EMMA.picture, wide = 216.dp, across = (-82).dp, up = 8.dp)
            Figure(ChildCharacter.LEO.picture, wide = 216.dp, across = 86.dp, up = 14.dp)
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(min = WELCOME_SHEET + WELCOME_OVERLAP)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(AUTH_PAGE)
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Wordmark()
            Text(
                str(R.string.p_time_apps_and_places_for_your),
                color = LABEL,
                fontSize = 19.sp,
                lineHeight = 26.sp,
                modifier = Modifier.rise(),
            )
            AuthButton(text = str(R.string.p_create_an_account), enabled = true, loading = false, onClick = onCreateAccount, tall = false)
            AuthButton(
                text = str(R.string.p_i_already_have_an_account),
                enabled = true,
                loading = false,
                onClick = onSignIn,
                tall = false,
                soft = true,
            )
            Text(
                str(R.string.px_is_this_a_childs_phone),
                color = LABEL,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.rise().fillMaxWidth(),
            )
        }
    }
}

/** One of the family standing on the sky: [across] from the middle, [up] from the sky's bottom edge. */
@Composable
private fun BoxScope.Figure(@DrawableRes picture: Int, wide: Dp, across: Dp, up: Dp) {
    Image(
        painter = painterResource(picture),
        contentDescription = null,
        modifier = Modifier.align(Alignment.BottomCenter).offset(x = across, y = -up).size(wide),
    )
}

/** The name as it is drawn: small letters, tight, blue, with the last letter in amber. */
@Composable
private fun Wordmark() {
    val name = str(R.string.p_okiddo)
    val drawn = name.lowercase()
    Text(
        buildAnnotatedString {
            append(drawn.dropLast(1))
            withStyle(SpanStyle(color = AUTH_AMBER)) { append(drawn.takeLast(1)) }
        },
        color = if (AppTheme.colors.dark) Color.White else WORDMARK_BLUE,
        fontSize = 46.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.065).em,
        modifier = Modifier.rise().semantics {
            heading()
            contentDescription = name
        },
    )
}
