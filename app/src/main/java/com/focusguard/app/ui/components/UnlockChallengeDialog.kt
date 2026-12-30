package com.focusguard.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.domain.UnlockChallenge
import com.focusguard.app.domain.UnlockChallenges
import com.focusguard.app.ui.theme.FocusCoral
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.classicCardBorder

@Composable
fun UnlockChallengeDialog(
    challengeType: ChallengeType,
    actionLabel: String,
    difficulty: Int = 1,
    onSolved: () -> Unit,
    onDismiss: () -> Unit
) {
    val safeLevel = difficulty.coerceIn(1, 3)
    var seed by remember { mutableIntStateOf((System.currentTimeMillis() and 0xFFFF).toInt()) }
    val challenge = remember(challengeType, seed, safeLevel) {
        UnlockChallenges.generate(challengeType, seed, safeLevel)
    }

    var textInput by remember(challenge) { mutableStateOf("") }
    var errorMsg by remember(challenge) { mutableStateOf<String?>(null) }
    val tappedNumbers = remember(challenge) { mutableStateListOf<Int>() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = classicCardBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (safeLevel > 1) "MINDFUL CHECK · LEVEL $safeLevel" else "MINDFUL CHECK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = { seed++ },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = "New puzzle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(challenge.promptTitle, style = MaterialTheme.typography.headlineMedium)
                Text(
                    challenge.promptSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (challenge) {
                    is UnlockChallenge.MathChallenge -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = classicCardBorder(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${challenge.expression} = ?",
                                style = MaterialTheme.typography.headlineLarge,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp)
                            )
                        }
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it; errorMsg = null },
                            label = { Text("Your answer") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        errorMsg?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = FocusCoral)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) { Text("Keep focusing") }
                            Button(
                                onClick = {
                                    if (UnlockChallenges.verifyMath(challenge, textInput)) onSolved()
                                    else errorMsg = "Not quite — try again."
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text(actionLabel) }
                        }
                    }

                    is UnlockChallenge.TypingChallenge -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = classicCardBorder(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "\"${challenge.phrase}\"",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it; errorMsg = null },
                            label = { Text("Type the phrase above") },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        errorMsg?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = FocusCoral)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) { Text("Keep focusing") }
                            Button(
                                onClick = {
                                    if (UnlockChallenges.verifyTyping(challenge, textInput)) onSolved()
                                    else errorMsg = "Please match the phrase above."
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text(actionLabel) }
                        }
                    }

                    is UnlockChallenge.SequenceChallenge -> {
                        Text(
                            text = "Progress: ${tappedNumbers.size} / ${challenge.sorted.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tappedNumbers.size == challenge.sorted.size) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            challenge.numbers.chunked(3).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    row.forEach { num ->
                                        val isDone = num in tappedNumbers
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(54.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isDone) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surfaceContainer
                                                )
                                                .border(
                                                    BorderStroke(
                                                        1.dp,
                                                        if (isDone) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable(enabled = !isDone) {
                                                    if (UnlockChallenges.isSequenceTapCorrect(challenge, tappedNumbers.size, num)) {
                                                        tappedNumbers.add(num)
                                                        errorMsg = null
                                                        if (tappedNumbers.size == challenge.sorted.size) {
                                                            onSolved()
                                                        }
                                                    } else {
                                                        tappedNumbers.clear()
                                                        errorMsg = "Wrong order — starting over."
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$num",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = if (isDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        errorMsg?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = FocusCoral)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) { Text("Keep focusing") }
                        }
                    }
                }
            }
        }
    }
}
