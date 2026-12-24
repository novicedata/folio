package com.novicedata.twin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// The Undo pill is a passing offer: it fades after a few seconds. Undo stays in the edit bar, the rail and Home's menu.
// Cut out of LauncherScreen's one large composition (section split S1), so the pill's few values arrive as its own
// parameters instead of captures of Home's lambda; what it shows, when it shows and what a tap does are unchanged.
// bottomPadding already carries the dock clearance: the pill sits above the dock when it runs along the bottom.
@Composable
fun BoxScope.UndoPill(
    editRevision: Int,
    canUndoEdit: Boolean,
    sheetEmpty: Boolean,
    dragActive: Boolean,
    bottomPadding: Dp,
    onUndo: () -> Unit
) {
    var undoPillShown by remember { mutableStateOf(false) }
    LaunchedEffect(editRevision, canUndoEdit) {
        undoPillShown = canUndoEdit
        if (canUndoEdit) { delay(UNDO_PILL_MS); undoPillShown = false }
    }
    AnimatedVisibility(
        visible = undoPillShown && canUndoEdit && sheetEmpty && !dragActive,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding),
        // Settle in, Firm out; Reduce Motion fades in place with no slide (DYN-6, DYN-11).
        enter = if (LocalReduceMotion.current) fadeIn(tween(TwinMotion.FADE_MS))
            else fadeIn(TwinMotion.spring(TwinMotion.Settle)) +
                slideInVertically(TwinMotion.spring(TwinMotion.Settle, IntOffset(1, 1))) { it / 2 },
        exit = if (LocalReduceMotion.current) fadeOut(tween(TwinMotion.FADE_MS))
            else fadeOut(TwinMotion.spring(TwinMotion.Firm)) +
                slideOutVertically(TwinMotion.spring(TwinMotion.Firm, IntOffset(1, 1))) { it / 2 }
    ) {
        Surface(
            onClick = onUndo,
            shape = CircleShape,
            color = TwinColors.PopoverSurface.copy(alpha = .95f),
            border = TwinGlass.edge,
            shadowElevation = 8.dp
        ) {
            Row(
                Modifier.padding(horizontal = TwinSpace.COMFY.dp, vertical = TwinSpace.SMALL.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TwinSpace.SMALL.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = LocalAccent.current.ink, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.undo), color = Color.White, fontSize = TwinType.CAPTION.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
