package com.rslab.bookhub

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rslab.bookhub.data.BookDto
import com.rslab.bookhub.viewmodel.BookViewModel
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnrememberedMutableState")
@Composable
fun HomeScreen(
    navController: NavController,
    bookViewModel: BookViewModel,
) {
    val context = LocalContext.current
    val uiState by bookViewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { bookViewModel.loadBooks(context) }

    val categories = remember(uiState.categories) { uiState.categories }
    var selectedCategoryIndex by rememberSaveable { mutableStateOf(0) }

    val booksToShow by derivedStateOf {
        if (categories.isEmpty()) uiState.mostPopular
        else categories.getOrNull(selectedCategoryIndex)?.books ?: uiState.mostPopular
    }


//    val infiniteTransition = rememberInfiniteTransition(label = "neon_anim")
//
//    val gradientShift by infiniteTransition.animateFloat(
//        initialValue = 0f,
//        targetValue = 1000f,
//        animationSpec = infiniteRepeatable(
//            animation = tween(6000, easing = LinearEasing),
//            repeatMode = RepeatMode.Restart
//        ),
//        label = "gradient_shift"
//    )
//
//    val glowAlpha by infiniteTransition.animateFloat(
//        initialValue = 0.4f,
//        targetValue = 1f,
//        animationSpec = infiniteRepeatable(
//            animation = tween(1200, easing = FastOutSlowInEasing),
//            repeatMode = RepeatMode.Reverse
//        ),
//        label = "glow_alpha"
//    )
//
//    val rainbowColors = listOf(
//        Color(0xFFF8BBD0),
//        Color(0xFFFFECCB),
//        Color(0xFFE6EE9C),
//        Color(0xFFB3E5FC),
//        Color(0xFFD7C9FF),
//        Color(0xFFFFCDE7)
//    )
//
//    val animatedBrush = Brush.linearGradient(
//        colors = rainbowColors,
//        start = Offset(0f + gradientShift, 0f),
//        end = Offset(1000f + gradientShift, 1000f)
//    )


    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                        Text(
                            "BOOK HUB",
                            modifier = Modifier.heightIn(max = 40.dp),
                            fontStyle = MaterialTheme.typography.titleLarge.fontStyle,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color.White,
                                    blurRadius = 30f
                                )
                            )
                        )
                },
                modifier = Modifier.heightIn(max = 70.dp)
                    .shadow(22.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp)),
//                    .background(animatedBrush)

//                colors = TopAppBarDefaults.topAppBarColors(
//                    containerColor = Color(0xFF4F5052),
//                    titleContentColor = Color.White)
            )

        }
    ) { innerPadding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 10.dp)
                .padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {

            item {
                SectionTitle("For You")
                ForYouRow(
                    books = uiState.mostPopular.take(10),
                    onClick = { navigateToBook(navController, it) }
                )
            }

            if (categories.isNotEmpty()) {
                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(categories.size) { index ->
                            val isSelected = index == selectedCategoryIndex

                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { selectedCategoryIndex = index },
                                color = if (isSelected) Color(0xFF397ED3) else Color(0xFFE4E4E4)
                            ) {
                                Text(
                                    text = categories[index].name,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    fontSize = 14.sp,
                                    color = if (isSelected) Color.White else Color.Black,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            items(booksToShow) { book ->
                BookListRow(
                    book = book,
                    onClick = { navigateToBook(navController, book) }
                )
            }
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
private fun ForYouRow(books: List<BookDto>, onClick: (BookDto) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(books) { b ->
            Card(
                modifier = Modifier
                    .width(120.dp)
                    .height(160.dp)
                    .clickable { onClick(b) }
                    .shadow(12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(Color.White)
            ) {
                Column {
                    val thumb = b.formats["image/jpeg"] ?: b.formats["image/png"]

                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(thumb)
                            .crossfade(true)
                            .build(),
                        contentDescription = b.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    )

                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(b.title, maxLines = 2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            b.authors.joinToString { it.name ?: "" }.ifBlank { "Unknown" },
                            fontSize = 11.sp,
                            color = Color(0xFF6B6B6B)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookListRow(book: BookDto, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .background(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val thumb = book.formats["image/jpeg"] ?: book.formats["image/png"]

        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(thumb)
                .crossfade(true)
                .build(),
            contentDescription = book.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 72.dp, height = 96.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(book.title, fontWeight = FontWeight.SemiBold, color = Color.Black)
            Spacer(Modifier.height(6.dp))

            Text(
                book.authors.joinToString { it.name ?: "" }
                    .ifBlank { "Unknown author" },
                fontSize = 13.sp,
                color = Color(0xFF0C0C0C)
            )

            Spacer(Modifier.height(8.dp))
            Row {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF050505)
                ) {
                    Text(
                        "${book.download_count} reads",
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    book.bookshelves.firstOrNull() ?: "Classic",
                    fontSize = 11.sp,
                    color = Color(0xFF070707)
                )
            }
        }
    }
}

private fun navigateToBook(navController: NavController, book: BookDto) {
    val preferred = book.formats["text/html"] ?: book.formats.values.firstOrNull()
    if (!preferred.isNullOrBlank()) {
        navController.navigate("reader?url=${URLEncoder.encode(preferred, "UTF-8")}")
    }
}
