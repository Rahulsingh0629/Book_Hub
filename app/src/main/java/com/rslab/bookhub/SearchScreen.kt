package com.rslab.bookhub.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.rslab.bookhub.data.BookDto
import com.rslab.bookhub.viewmodel.BookViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navController: NavController,
    bookViewModel: BookViewModel = viewModel()
) {
    val dark = isSystemInDarkTheme()

    var query by remember { mutableStateOf("") }
    val context = LocalContext.current

    val uiState by bookViewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        bookViewModel.loadBooks(context)
    }

    val results = uiState.allBooks

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Search Books",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                modifier = Modifier
                    .height(65.dp)
                    .clip(
                        RoundedCornerShape(
                            bottomStart = 24.dp,
                            bottomEnd = 24.dp,
                            topStart = 24.dp,
                            topEnd = 24.dp
                        )
                    ),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
//                colors = TopAppBarDefaults.topAppBarColors(
//                    containerColor = if (dark) Color(0xFF397ED3) else Color.Black,
//                    titleContentColor = Color.White
//                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (dark) {
                        SolidColor(Color.Black)
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFE8EAF6),
                                Color.White
                            )
                        )
                    }
                )
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {

            Column(modifier = Modifier.fillMaxSize()) {

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = if (dark) Color.White else Color.Black
                        )
                    },
                    placeholder = {
                        Text(
                            "Search by title or author",
                            color = if (dark) Color.LightGray else Color.Gray
                        )
                    },
                    shape = RoundedCornerShape(30.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (dark) Color(0xFF182A8D) else Color(0xFF3F51B5),
                        unfocusedBorderColor = if (dark) Color(0xFF7485E0) else Color(0xFF9FA8DA),
                        cursorColor = if (dark) Color(0xFF4A59A6) else Color(0xFF3F51B5),
                        focusedTextColor = if (dark) Color.White else Color.Black,
                        unfocusedTextColor = if (dark) Color.White else Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(10.dp, RoundedCornerShape(30.dp))
                )

                Spacer(modifier = Modifier.height(16.dp))

                val filtered = remember(query, results) {
                    if (query.isBlank()) results
                    else results.filter { book ->
                        val authorMatch = book.authors.any {
                            it.name?.contains(query, ignoreCase = true) == true
                        }
                        val titleMatch = book.title.contains(query, ignoreCase = true)
                        titleMatch || authorMatch
                    }
                }

                Crossfade(targetState = filtered.isEmpty() && query.isNotBlank()) { noResult ->
                    if (noResult) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No books found.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (dark) Color.Gray else Color.DarkGray
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered) { book ->
                                SearchResultCard(book = book, darkMode = dark) {
                                    val preferred = book.formats["text/html"]
                                        ?: book.formats["text/plain; charset=utf-8"]
                                        ?: book.formats.values.firstOrNull()
                                    if (preferred != null) {
                                        navController.navigate(
                                            "reader?url=${java.net.URLEncoder.encode(preferred, "UTF-8")}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResultCard(book: BookDto, darkMode: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (darkMode) Color(0xFF1A1A1A) else Color.White
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            val imageUrl = book.formats["image/jpeg"]
                ?: book.formats["image/png"]
                ?: ""

            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = book.title,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (darkMode) Color.DarkGray else Color.LightGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        book.title.take(10),
                        color = if (darkMode) Color.White else Color.Black
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {

                Text(
                    text = book.title,
                    color = if (darkMode) Color.White else Color(0xFF1A237E),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2
                )

                Text(
                    text = book.authors.firstOrNull()?.name ?: "Unknown Author",
                    color = if (darkMode) Color.LightGray else Color.Gray,
                    fontSize = 13.sp
                )

                Text(
                    text = book.bookshelves.firstOrNull()?.removePrefix("Category: ") ?: "",
                    color = if (darkMode) Color(0xFF9FA8DA) else Color(0xFF7986CB),
                    fontSize = 12.sp
                )
            }
        }
    }
}
