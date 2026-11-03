@file:Suppress("MagicNumber")

package com.vasyl.survivalai.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.R
import com.vasyl.survivalai.core.ui.theme.AppText

/**
 * Top bar with an optional icon-only back button and an optional Insight Terra logo. The title
 * takes the remaining width and ellipsizes, so the trailing actions never leave the screen. With
 * [logo] set, a blank [title] leaves the logo alone on the left, or in the middle when
 * [AppTopBarLogo.centered] (trailing content then sits at the end without moving it).
 */
@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    logo: AppTopBarLogo? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val logoHeight = logo?.height
    Column(modifier = modifier.fillMaxWidth()) {
        if (logo?.centered == true && title.isBlank() && onBack == null) {
            CenteredLogoRow(logo, title, trailing)
        } else Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(vertical = if (logoHeight != null) 4.dp else 0.dp)
                .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = BackArrow,
                        contentDescription = stringResource(R.string.app_back),
                        tint = AppText,
                    )
                }
            }
            if (logo != null) {
                TopBarLogo(logo.height, title, logo.modifier.padding(end = 4.dp))
            }
            if (title.isBlank()) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AppText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                        .semantics { heading() },
                )
            }
            if (trailing != null) trailing()
        }
        AppHairline()
    }
}

/** A top-bar logo of [height]; [centered] puts it mid-bar, and [modifier] carries any motion. */
class AppTopBarLogo(val height: Dp, val centered: Boolean = false, val modifier: Modifier = Modifier)

@Composable
private fun CenteredLogoRow(
    logo: AppTopBarLogo,
    title: String,
    trailing: @Composable (RowScope.() -> Unit)?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 4.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        TopBarLogo(logo.height, title, logo.modifier)
        if (trailing != null) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) { trailing() }
        }
    }
}

@Composable
private fun TopBarLogo(height: Dp, title: String, modifier: Modifier) {
    Image(
        painter = painterResource(R.drawable.insight_terra_logo_wordmark),
        contentDescription = stringResource(R.string.app_logo_description),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .height(height)
            .semantics { if (title.isBlank()) heading() },
    )
}

private val BackArrow: ImageVector by lazy {
    ImageVector.Builder(
        name = "Back",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(19f, 12f)
            lineTo(5f, 12f)
            moveTo(11f, 6f)
            lineTo(5f, 12f)
            lineTo(11f, 18f)
        }
    }.build()
}
