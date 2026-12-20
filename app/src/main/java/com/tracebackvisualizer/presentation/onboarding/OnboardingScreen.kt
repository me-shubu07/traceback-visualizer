package com.tracebackvisualizer.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.presentation.components.AppBackground
import com.tracebackvisualizer.presentation.components.BrandMark
import com.tracebackvisualizer.presentation.components.InfoPill
import com.tracebackvisualizer.presentation.components.SurfaceCard
import com.tracebackvisualizer.presentation.theme.AppPalette
import com.tracebackvisualizer.presentation.theme.LocalAppPalette
import kotlinx.coroutines.launch

private val Periwinkle: Color
    @Composable get() = LocalAppPalette.current.periwinkle

private val Coral: Color
    @Composable get() = LocalAppPalette.current.coral

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

private val Amber: Color
    @Composable get() = LocalAppPalette.current.amber

private val Ice: Color
    @Composable get() = LocalAppPalette.current.text

private val Muted: Color
    @Composable get() = LocalAppPalette.current.muted

private val CardSlate: Color
    @Composable get() = LocalAppPalette.current.card

private val DeepSlate: Color
    @Composable get() = LocalAppPalette.current.surface

private val OutlineSlate: Color
    @Composable get() = LocalAppPalette.current.outline

private data class OnboardingPage(
    val eyebrow: String,
    val title: String,
    val body: String,
    val accent: (AppPalette) -> Color,
)

private val pages = listOf(
    OnboardingPage(
        eyebrow = "READ THE CLUE",
        title = "A traceback is a story",
        body = "The last line names the error. The lines above show the path Python took to reach it.",
        accent = { it.coral },
    ),
    OnboardingPage(
        eyebrow = "BUILD THE PICTURE",
        title = "See the failing line and values",
        body = "TraceBack connects the exception to your code, highlights the exact line and marks unknown runtime values honestly.",
        accent = { it.mint },
    ),
    OnboardingPage(
        eyebrow = "STAY IN CONTROL",
        title = "Local first, private by default",
        body = "Python is parsed on your device, never executed. The optional AI layer only runs when you turn it on with your own key.",
        accent = { it.periwinkle },
    ),
)

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val finished by viewModel.finished.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val palette = LocalAppPalette.current
    val accent = pages[pagerState.currentPage].accent(palette)

    LaunchedEffect(finished) {
        if (finished) onFinished()
    }

    AppBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(38)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "TraceBack Visualizer",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ice,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { viewModel.finish() }) {
                    Text("Skip", color = Muted)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                pageSpacing = 24.dp,
            ) { page ->
                OnboardingPageContent(pages[page], page)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pages.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (index == pagerState.currentPage) 22.dp else 7.dp, 7.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (index == pagerState.currentPage) accent
                                else OutlineSlate,
                            ),
                    )
                }
            }

            Button(
                onClick = {
                    if (pagerState.currentPage == pages.lastIndex) {
                        viewModel.finish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF07121F),
                ),
            ) {
                Text(
                    text = if (pagerState.currentPage == pages.lastIndex) {
                        "Start debugging"
                    } else {
                        "Continue"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage, index: Int) {
    val accent = page.accent(LocalAppPalette.current)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        when (index) {
            0 -> TracebackIllustration()
            1 -> StoryIllustration()
            else -> PrivacyIllustration()
        }
        Spacer(Modifier.height(30.dp))
        Text(
            text = page.eyebrow,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineMedium,
            color = Ice,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = page.body,
            style = MaterialTheme.typography.bodyLarge,
            color = Muted,
        )
    }
}

@Composable
private fun TracebackIllustration() {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        color = DeepSlate,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            InfoPill("traceback.txt", Coral)
            Spacer(Modifier.height(6.dp))
            listOf(
                "Traceback (most recent call last):" to Muted,
                "  File \"main.py\", line 3" to Muted,
                "    print(student[\"score\"])" to Ice,
                "KeyError: 'score'" to Coral,
            ).forEach { (line, color) ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = com.tracebackvisualizer.presentation.theme.CodeFontFamily,
                    ),
                    color = color,
                )
            }
        }
    }
}

@Composable
private fun StoryIllustration() {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StoryLine(Icons.Outlined.Search, "Python stopped here", "line 3", Mint)
            StoryLine(Icons.Outlined.History, "Variables at this point", "2 known", Periwinkle)
            StoryLine(Icons.Outlined.AutoAwesome, "How to move forward", "a safe edit", Amber)
        }
    }
}

@Composable
private fun StoryLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Ice, style = MaterialTheme.typography.bodyMedium)
            Text(detail, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PrivacyIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Periwinkle.copy(alpha = 0.28f), CardSlate, Color.Transparent),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(94.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Periwinkle.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = Periwinkle,
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "No code executed",
                color = Ice,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Static analysis on this device",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}
