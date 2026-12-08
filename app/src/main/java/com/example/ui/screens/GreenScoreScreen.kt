package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BadgeItem
import com.example.model.ConservationChallenge
import com.example.model.LeaderboardEntry
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalEcoColors

@Composable
fun GreenScoreScreen(
    profile: UserProfile?,
    currentUserId: String,
    badges: List<BadgeItem>,
    challenges: List<ConservationChallenge>,
    leaderboard: List<LeaderboardEntry>,
    modifier: Modifier = Modifier
) {
    val eco = LocalEcoColors.current
    val score = profile?.greenScore ?: 0L
    val milestoneTarget = when {
        score < 50 -> 50L
        score < 150 -> 150L
        score < 300 -> 300L
        else -> 500L
    }
    val milestoneLabel = when (milestoneTarget) {
        50L -> "Bronze Conservator (50 pts)"
        150L -> "Silver Guardian (150 pts)"
        300L -> "Gold Eco Leader (300 pts)"
        else -> "Platinum Sustainability Steward (500 pts)"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, eco.water)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Your Verified Green Score",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                )
                                Text(
                                    text = "$score pts",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = "Green Score Trophy",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Text(
                            text = "Next Milestone: $milestoneLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        LinearProgressIndicator(
                            progress = { (score.toFloat() / milestoneTarget.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.28f)
                        )

                        Surface(
                            color = Color.Black.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Points are awarded ONLY for verified consumption reductions (>=10% vs baseline) and resolved wastage reports—not simply for logging data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Monthly Challenges
        item {
            SectionHeader(
                title = "Monthly Conservation Challenges",
                subtitle = "Earn verified rewards by lowering usage & resolving wastage"
            )
        }

        items(challenges, key = { it.id }) { ch ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(ch.title, style = MaterialTheme.typography.titleMedium)
                        Surface(
                            color = if (ch.completed) eco.successContainer else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (ch.completed) "Completed" else "+${ch.rewardPoints} pts",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ch.completed) eco.success else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(ch.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(
                        progress = { ch.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Text(ch.progressText, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Digital Badges
        item {
            SectionHeader(
                title = "Digital Badges",
                subtitle = "${badges.count { it.unlocked }} of ${badges.size} unlocked"
            )
        }

        items(badges, key = { it.id }) { badge ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (badge.unlocked) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (badge.unlocked) eco.successContainer else MaterialTheme.colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (badge.unlocked) Icons.Default.Verified else Icons.Default.Lock,
                            contentDescription = badge.title,
                            tint = if (badge.unlocked) eco.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(badge.title, style = MaterialTheme.typography.titleSmall)
                        Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (badge.unlocked) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Unlocked", tint = eco.success)
                    }
                }
            }
        }

        // Leaderboard
        item {
            SectionHeader(
                title = "Conservation Leaderboard",
                subtitle = "Top verified savers across EcoPulse"
            )
        }

        if (leaderboard.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Leaderboard warming up",
                    message = "Members appear here as soon as profiles are active.",
                    icon = Icons.Default.Leaderboard
                )
            }
        } else {
            itemsIndexed(leaderboard, key = { _, e -> e.userId }) { idx, entry ->
                val isMe = entry.userId == currentUserId
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(34.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.displayName + if (isMe) " (You)" else "",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${entry.parsedAccountType.label} • ${entry.badgeCount} badge(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${entry.greenScore} pts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
