package com.drivebeat.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.playback.external.ResumeOffer
import com.drivebeat.player.ui.icons.sourceIcon

/** "Continue: <song>" with the icon of where it will play. 48dp high. */
@Composable
fun ResumeOfferButton(offer: ResumeOffer, onAccept: () -> Unit, modifier: Modifier = Modifier) {
    val type = if (offer.linkedTrackId != null) SourceType.LOCAL else SourceType.EXTERNAL
    DbPillButton(
        sourceIcon(type, offer.song.appName), stringResource(R.string.resume_offer, offer.song.title), onAccept,
        modifier, highlighted = true,
    )
}
