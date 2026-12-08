package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun BroadcastDealsOverviewSection(
    broadcastDeals: BroadcastDealsState,
    onOpenAuctionForSlot: (BroadcastDealSlotType) -> Unit,
    onExpireSlotForAuction: ((BroadcastDealSlotType) -> Unit)? = null,
    onResolveStreamCrash: ((PlayoffStreamCrashChoice) -> Unit)? = null,
    cashReservesMillions: Long = 0L,
    modifier: Modifier = Modifier
) {
    val combinedSentiment = broadcastDeals.combinedFanSentimentModifier
    val sentimentText = if (combinedSentiment >= 0) "+$combinedSentiment" else "$combinedSentiment"
    val sentimentColor = when {
        combinedSentiment > 0 -> EmeraldAccent
        combinedSentiment < 0 -> CrimsonAlert
        else -> GoldPrimary
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("broadcast_deals_slots_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        broadcastDeals.activeStreamCrashEvent?.let { crashEvent ->
            if (onResolveStreamCrash != null) {
                PlayoffStreamCrashCard(
                    event = crashEvent,
                    cashReservesMillions = cashReservesMillions,
                    onResolveChoice = onResolveStreamCrash
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, CyanAccent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .testTag("card_broadcast_deals_summary"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BROADCAST RIGHTS PORTFOLIO (${broadcastDeals.activeCount}/3 ACTIVE)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "+\$${broadcastDeals.totalAnnualPayoutMillions}M/yr Combined Payout",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = EmeraldAccent
                        )
                    }
                    Surface(
                        color = sentimentColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, sentimentColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "$sentimentText Sentiment/yr",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = sentimentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = broadcastDeals.lastSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val netSatColor = when {
                        broadcastDeals.networkSatisfaction >= 75 -> EmeraldAccent
                        broadcastDeals.networkSatisfaction < 50 -> CrimsonAlert
                        else -> GoldPrimary
                    }
                    Surface(
                        color = netSatColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, netSatColor.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("badge_network_satisfaction")
                    ) {
                        Text(
                            text = "Network Sat: ${broadcastDeals.networkSatisfaction}/100",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = netSatColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        BroadcastDealSlotType.entries.forEach { slotType ->
            val deal = broadcastDeals.getSlot(slotType)
            val accent = Color(slotType.accentHex)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.4.dp,
                        if (deal == null) AmberWarning else accent.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp)
                    )
                    .testTag("broadcast_slot_card_${slotType.key}"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slotType.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = accent,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = deal?.partnerName ?: "${slotType.displayName} • OPEN / EXPIRED",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = deal?.tagline?.ifBlank { slotType.slotSubtitle } ?: slotType.slotSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (deal != null) {
                            val archColor = Color(deal.archetype.accentHex)
                            Surface(
                                color = archColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = deal.archetype.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = archColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Surface(
                                color = AmberWarning.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "EXPIRED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = AmberWarning,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (deal != null) {
                        val sMod = if (deal.fanSentimentModifier >= 0) "+${deal.fanSentimentModifier}" else "${deal.fanSentimentModifier}"
                        val sColor = if (deal.fanSentimentModifier >= 0) EmeraldAccent else CrimsonAlert
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("PAYOUT", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = if (deal.annualGrowthRatePct > 0) {
                                        "\$${deal.annualPayoutMillions}M/yr (+${deal.annualGrowthRatePct}%/yr)"
                                    } else {
                                        "\$${deal.annualPayoutMillions}M/yr"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = EmeraldAccent
                                )
                            }
                            Column {
                                Text("TERM LEFT", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${deal.yearsRemaining} yr(s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldPrimary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("OFFSEASON SENTIMENT", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "$sMod/yr",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = sColor
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = EmeraldAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("badge_slot_bidding_stopped_${slotType.key}")
                            ) {
                                Text(
                                    text = "DEAL ACTIVE • BIDDING STOPPED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    color = EmeraldAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "Renews on expiry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (onExpireSlotForAuction != null) {
                            OutlinedButton(
                                onClick = { onExpireSlotForAuction(slotType) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_open_media_auction_${slotType.key}")
                            ) {
                                Text(
                                    text = "Opt Out & Open 3-Bid Bidding",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { onOpenAuctionForSlot(slotType) },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("btn_open_media_auction_${slotType.key}")
                        ) {
                            Text(
                                text = "Open Media Rights Auction (3 Bids • Bidding Open)",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaRightsAuctionModal(
    session: MediaRightsAuctionSession,
    isSlotLockedByActiveDeal: Boolean = false,
    onRunBiddingRound: () -> Unit = {},
    onAdjustOfferTerms: (offerId: String, termYears: Int, upfrontBonusMillions: Long, annualPayoutMillions: Long, patience: Int, note: String) -> Unit = { _, _, _, _, _, _ -> },
    onSignOffer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val bidding = session.biddingSession
    var selectedOfferId by remember(session.id) {
        mutableStateOf(bidding?.selectedOfferId ?: session.offers.firstOrNull()?.id.orEmpty())
    }
    val selectedOffer = session.offers.firstOrNull { it.id == selectedOfferId }
    val selectedNegotiated = bidding?.offers?.firstOrNull { it.id == selectedOfferId }
    val slotAccent = Color(session.slotType.accentHex)
    val currentRound = bidding?.biddingRound ?: 1

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .border(2.dp, slotAccent, RoundedCornerShape(20.dp))
                .testTag("modal_media_rights_auction"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val slotArchetypeName = BroadcastDealsEngine.requiredArchetypeForSlot(session.slotType).displayName
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MEDIA RIGHTS AUCTION • ${session.slotType.displayName.uppercase()} • ROUND $currentRound",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = slotAccent,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (session.triggeredByExpiration) {
                                "${session.slotType.displayName} Expired — 3 Bids"
                            } else {
                                "3 Competing $slotArchetypeName Bids"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_media_rights_auction")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Media Rights Auction"
                        )
                    }
                }

                val slotArchetypeDesc = BroadcastDealsEngine.requiredArchetypeForSlot(session.slotType).displayName
                Text(
                    text = "Compare 3 competing $slotArchetypeDesc bids, escalate rounds, and counter-structure term/upfront cash.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onRunBiddingRound,
                        enabled = !isSlotLockedByActiveDeal && (bidding?.isBiddingStopped != true),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_modal_run_bidding_round")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSlotLockedByActiveDeal) {
                                "Bidding Stopped (Deal Active)"
                            } else {
                                "Run Bidding Round ${currentRound + 1}"
                            },
                            fontWeight = FontWeight.Black,
                            color = if (isSlotLockedByActiveDeal) MaterialTheme.colorScheme.onSurfaceVariant else CyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("list_media_rights_offers"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        count = session.offers.size,
                        key = { idx -> session.offers[idx].id }
                    ) { idx ->
                        val offer = session.offers[idx]
                        val negOffer = bidding?.offers?.firstOrNull { it.id == offer.id }
                        val isSelected = offer.id == selectedOfferId
                        val archAccent = Color(offer.archetype.accentHex)
                        val sentSign = if (offer.fanSentimentModifier >= 0) "+${offer.fanSentimentModifier}" else "${offer.fanSentimentModifier}"
                        val sentColor = if (offer.fanSentimentModifier >= 0) EmeraldAccent else CrimsonAlert

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { selectedOfferId = offer.id }
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) GoldPrimary else archAccent.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag("card_media_auction_offer_$idx"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) GoldPrimary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = offer.partnerName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = offer.tagline,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        color = EmeraldAccent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (offer.annualGrowthRatePct > 0) {
                                                "\$${offer.annualPayoutMillions}M (+20%/yr)"
                                            } else {
                                                "\$${offer.annualPayoutMillions}M/yr"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = EmeraldAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = archAccent.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = offer.archetype.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = archAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = sentColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "$sentSign Sentiment",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = sentColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (negOffer != null) {
                                            "${offer.termYears}Y • +\$${negOffer.lumpSumBonusMillions}M"
                                        } else {
                                            "${offer.termYears}Y Term"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = GoldPrimary
                                    )
                                }

                                Text(
                                    text = offer.tradeoffNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (selectedNegotiated != null && !isSlotLockedByActiveDeal) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modal_slot_negotiation_controls")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Term: ${selectedNegotiated.termYears}Y • Upfront: +\$${selectedNegotiated.lumpSumBonusMillions}M",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldPrimary
                                )
                                Text(
                                    text = "Patience: ${selectedNegotiated.currentPatience}% • \$${selectedNegotiated.impact.cumulativeGrossValueMillions}M Total",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanAccent
                                )
                            }
                            Slider(
                                value = selectedNegotiated.termYears.toFloat(),
                                valueRange = 1f..7f,
                                steps = 5,
                                onValueChange = { newYears ->
                                    val clampedYears = newYears.toInt().coerceIn(1, 7)
                                    val yearDiff = clampedYears - selectedNegotiated.termYears
                                    val newAnnual = (selectedNegotiated.annualPayoutMillions + (yearDiff * 2L)).coerceAtLeast(18L)
                                    onAdjustOfferTerms(
                                        selectedNegotiated.id,
                                        clampedYears,
                                        selectedNegotiated.lumpSumBonusMillions,
                                        newAnnual,
                                        selectedNegotiated.currentPatience,
                                        "Countered to $clampedYears-year term at \$${newAnnual}M/yr."
                                    )
                                },
                                modifier = Modifier.testTag("slider_modal_slot_term")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (selectedOfferId.isNotBlank()) {
                            onSignOffer(selectedOfferId)
                        }
                    },
                    enabled = selectedOffer != null,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("btn_sign_media_auction_offer")
                ) {
                    Text(
                        text = selectedOffer?.let {
                            val bonusTag = selectedNegotiated?.let { neg -> " +\$${neg.lumpSumBonusMillions}M" } ?: ""
                            "Sign ${it.partnerName} (\$${it.annualPayoutMillions}M/yr$bonusTag)"
                        } ?: "Select a Broadcast Offer",
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PlayoffStreamCrashCard(
    event: PlayoffStreamCrashEvent,
    cashReservesMillions: Long,
    onResolveChoice: (PlayoffStreamCrashChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, CrimsonAlert, RoundedCornerShape(16.dp))
            .testTag("card_playoff_stream_crash"),
        colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.14f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(CrimsonAlert.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SignalWifiOff,
                        contentDescription = "Playoff Stream Crash",
                        tint = CrimsonAlert,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STREAMING EXCLUSIVE OUTAGE • Y${event.seasonYear} ${event.roundName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = CrimsonAlert,
                        letterSpacing = 0.7.sp
                    )
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = event.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            PlayoffStreamCrashChoice.entries.forEach { choice ->
                val canAfford = choice.cashDeltaMillions >= 0L || cashReservesMillions >= -choice.cashDeltaMillions
                if (choice == PlayoffStreamCrashChoice.ACKNOWLEDGE_AND_MONITOR) {
                    OutlinedButton(
                        onClick = { onResolveChoice(choice) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_stream_crash_${choice.name}")
                    ) {
                        Text(
                            text = choice.title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Button(
                        onClick = { onResolveChoice(choice) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (choice == PlayoffStreamCrashChoice.FAN_REBATES_SIMULCAST) CyanAccent else GoldPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_stream_crash_${choice.name}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (canAfford) choice.title else "${choice.title} (Insufficient Cash)",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = choice.subtitle,
                                color = Color.Black.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}
