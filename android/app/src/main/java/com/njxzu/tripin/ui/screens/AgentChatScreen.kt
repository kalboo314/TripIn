package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.RoundedField
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.AgentViewModel
import com.njxzu.tripin.viewmodel.ChatMessage

@Composable
fun AgentChatScreen(prefillCity: String?, onBack: () -> Unit, onViewItinerary: (Trip) -> Unit) {
    val vm: AgentViewModel = viewModel()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) { vm.seedGreetingIfNeeded(prefillCity) }

    // Item count = messages + typing indicator + result button.
    val itemCount = vm.messages.size + (if (vm.isThinking) 1 else 0) + (if (vm.resultTrip != null) 1 else 0)
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    TopBarScaffold(title = "Travel Agent", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(vm.messages, key = { it.id }) { Bubble(it) }
                if (vm.isThinking) {
                    item(key = "typing") { TypingIndicator(vm.statusText) }
                }
                vm.resultTrip?.let { trip ->
                    item(key = "result") {
                        PrimaryButton(
                            text = "View Full Itinerary",
                            icon = Icons.Filled.Map,
                            onClick = { onViewItinerary(trip) },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().background(TripTheme.card).navigationBarsPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoundedField(
                    value = vm.inputText,
                    onValueChange = { vm.inputText = it },
                    placeholder = "Plan my day in…",
                    singleLine = false,
                    maxLines = 4,
                    enabled = !vm.isThinking,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = vm::send, enabled = !vm.isThinking && vm.inputText.isNotBlank()) {
                    Icon(
                        Icons.Filled.ArrowCircleUp, "Send",
                        tint = if (!vm.isThinking && vm.inputText.isNotBlank()) TripTheme.coral else TripTheme.gray4,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Bubble(message: ChatMessage) {
    val isUser = message.role == ChatMessage.Role.USER
    Row(Modifier.fillMaxWidth()) {
        if (isUser) Spacer(Modifier.width(40.dp).weight(1f, fill = false))
        Text(
            message.text,
            color = if (isUser) Color.White else TripTheme.navy,
            fontSize = 16.sp,
            modifier = Modifier
                .weight(1f, fill = false)
                .shadow(2.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(if (isUser) TripTheme.coral else TripTheme.card)
                .padding(12.dp),
        )
        if (!isUser) Spacer(Modifier.width(40.dp))
    }
}

@Composable
private fun TypingIndicator(status: String) {
    Row(Modifier.fillMaxWidth()) {
        Row(
            Modifier.clip(RoundedCornerShape(16.dp)).background(TripTheme.card).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), color = TripTheme.textSecondary, strokeWidth = 2.dp)
            Text(status.ifEmpty { "Thinking…" }, fontSize = 12.sp, color = TripTheme.textSecondary)
        }
        Spacer(Modifier.width(40.dp))
    }
}
