package com.joybeat.companion.ui.components

import android.content.res.Resources
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.joybeat.companion.data.model.AudioDeviceId

/**
 * Safely binds PNG product drawables for Zebronics Zeb-Thunder and OnePlus Nord Buds 3r
 * with graceful fallback vector drawables if a resource is missing, and renders the
 * custom-crafted vector wired-earphone icon for Makpower.
 */
@Composable
fun DeviceArtwork(
    deviceId: AudioDeviceId,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val context = LocalContext.current
    val resolvedResId = remember(deviceId) {
        val exists = try {
            context.resources.getResourceTypeName(deviceId.primaryDrawable) == "drawable"
        } catch (_: Resources.NotFoundException) {
            false
        }
        if (exists) deviceId.primaryDrawable else deviceId.fallbackDrawable
    }

    Image(
        painter = painterResource(id = resolvedResId),
        contentDescription = deviceId.displayName,
        contentScale = contentScale,
        modifier = modifier
    )
}
