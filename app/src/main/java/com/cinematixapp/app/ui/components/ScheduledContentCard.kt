package com.cinematixapp.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.cinematixapp.app.Movie

@Composable
fun ScheduledContentCard(
    movie: Movie,
    onWatchClick: () -> Unit,
    onRemindMeClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScheduledViewModel = viewModel()
) {
    val countdownState by viewModel.countdownState.collectAsState()
    val isUnlocked by viewModel.isUnlocked.collectAsState()

    LaunchedEffect(movie) {
        viewModel.startCountdown(movie)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
    ) {
        Column {
            Box(modifier = Modifier.height(200.dp)) {
                val shimmer = shimmerBrush()
                
                SubcomposeAsyncImage(
                    model = movie.posterUrl,
                    loading = {
                        Box(modifier = Modifier.fillMaxSize().background(shimmer))
                    },
                    error = {
                        Box(modifier = Modifier.fillMaxSize().background(shimmer))
                    },
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                
                // Overlay Gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                )

                // Status Badge
                CinematixBadge(
                    text = if (isUnlocked) "متاح الآن" else "قريباً",
                    modifier = Modifier
                        .padding(12.dp)
                        .align(Alignment.TopStart)
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = movie.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(8.dp))

                Crossfade(targetState = isUnlocked, label = "ButtonTransition") { unlocked ->
                    if (unlocked) {
                        Button(
                            onClick = onWatchClick,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("شاهد الآن", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Column {
                            CountdownDisplay(countdownState)
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onRemindMeClick,
                                modifier = Modifier.fillMaxWidth(),
                                border = ButtonDefaults.outlinedButtonBorder.copy(width = 1.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ذكّرني", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CountdownDisplay(state: com.cinematixapp.app.CountdownState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimeUnit("أيام", state.days)
        TimeSeparator()
        TimeUnit("ساعات", state.hours)
        TimeSeparator()
        TimeUnit("دقائق", state.minutes)
        TimeSeparator()
        TimeUnit("ثواني", state.seconds)
    }
}

@Composable
fun TimeUnit(label: String, value: Long) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString().padStart(2, '0'),
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            color = Color.Gray,
            fontSize = 10.sp
        )
    }
}

@Composable
fun TimeSeparator() {
    Text(
        text = ":",
        color = Color.White,
        fontSize = 24.sp,
        modifier = Modifier.padding(bottom = 12.dp)
    )
}
