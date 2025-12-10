// File: WordPuzzleScreen.kt
package com.rslab.bookhub.ui.screens

import android.annotation.SuppressLint
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.consumeAllChanges
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rslab.bookhub.R
import com.rslab.bookhub.data.WordRepository
import com.rslab.bookhub.model.WordPuzzleViewModel
import com.rslab.bookhub.model.WordPuzzleViewModelFactory
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.IntSize

// small enum used only by UI to map to length ranges
enum class Category { EASY, MEDIUM, HARD }

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordPuzzleScreen(
    navController: androidx.navigation.NavController
) {
    // create repository & viewmodel factory with application context
    // inside WordPuzzleScreen composable at top
    val appContext = LocalContext.current.applicationContext
    val repo = remember { WordRepository(context = appContext) } // <-- correct ctor
    val factory = remember { WordPuzzleViewModelFactory(repo) }
    val viewModel: WordPuzzleViewModel = viewModel(factory = factory)


    // --- Config / state ---
    val uiState by viewModel.uiState.collectAsState()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val slotSizeDp = 56.dp
    val slotSpacingDp = 10.dp
    val boardPaddingDp = 12.dp

    val word = uiState.word.ifBlank { "HELLO" }
    val letters = remember(word) { word.toCharArray().map { it } }

    // category selection saved as String (rememberSaveable keeps across process death)
    var selectedCategoryName by rememberSaveable { mutableStateOf(Category.EASY.name) }
    val selectedCategory: Category = try {
        Category.valueOf(selectedCategoryName)
    } catch (t: Throwable) {
        Category.EASY
    }
    fun setSelectedCategory(cat: Category) { selectedCategoryName = cat.name }

    // when category changes, request a new initial word filtered by length range
    LaunchedEffect(selectedCategoryName) {
        val (minL, maxL) = rangeForCategory(selectedCategory)
        // use viewModel.loadInitial(minLen, maxLen) — DO NOT pass a CategoryKey as positional arg
        viewModel.loadInitial(minLen = minL, maxLen = maxL)
    }

    // tile descriptors
    data class TileDesc(val id: Int, val char: Char)
    val tileDescs = remember(word) { letters.mapIndexed { idx, c -> TileDesc(id = idx, char = c) } }

    val placedIndexMap = remember(word) { mutableStateMapOf<Int, Int?>().apply { tileDescs.forEach { put(it.id, null) } } }
    val placedStack = remember { mutableStateListOf<Int>() }
    val tileAnimMap = remember { mutableStateMapOf<Int, Animatable<Offset, AnimationVector2D>>() }
    val lastFreeOffsetMap = remember { mutableStateMapOf<Int, Offset>() }

    var boardTopLeft by remember { mutableStateOf(Offset.Zero) }
    var boardSizePx by remember { mutableStateOf(0) }
    var slotCenters by remember { mutableStateOf(listOf<Offset>()) }
    var scatteredForWord by rememberSaveable(word) { mutableStateOf(false) }

    val fingerAnim = remember { Animatable(0f) }
    var fingerPos by remember { mutableStateOf(Offset.Zero) }
    val fingerVisible = remember { mutableStateOf(true) }

    var hintPressed by rememberSaveable { mutableStateOf(false) }
    val hintScale by animateFloatAsState(targetValue = if (hintPressed) 1.18f else 1f, animationSpec = tween(200))
    val hintRotate by animateFloatAsState(targetValue = if (hintPressed) 12f else 0f, animationSpec = tween(250))

    var wrongWordMessage by remember { mutableStateOf<String?>(null) }
    val shakeAnim = remember { Animatable(0f) }

    // root size for optional clamping (if you want to keep tiles inside screen)
    var rootSize by remember { mutableStateOf(IntSize(0, 0)) }
    fun clampOffsetToRoot(off: Offset, tileSizePx: Float): Offset {
        val minX = 0f
        val minY = 0f
        val maxX = (rootSize.width - tileSizePx).coerceAtLeast(0f)
        val maxY = (rootSize.height - tileSizePx).coerceAtLeast(0f)
        return Offset(off.x.coerceIn(minX, maxX.toFloat()), off.y.coerceIn(minY, maxY.toFloat()))
    }

    // prepare anims
    LaunchedEffect(tileDescs.map { it.id }) {
        tileDescs.forEach { t ->
            tileAnimMap.getOrPut(t.id) { Animatable(Offset(0f, 2000f), Offset.VectorConverter) }
            lastFreeOffsetMap.putIfAbsent(t.id, Offset(0f, 2000f))
        }
    }

    fun computeSlotCenters(coordsTopLeft: Offset, sizePx: Int, slotDp: Dp, spacingDp: Dp, lettersCount: Int): List<Offset> {
        val slotPx = with(density) { slotDp.toPx() }.roundToInt()
        val spacePx = with(density) { spacingDp.toPx() }.roundToInt()
        val cellTotal = slotPx + spacePx
        val columns = max(1, (sizePx + spacePx) / cellTotal)
        val rows = ((lettersCount + columns - 1) / columns)
        val startX = coordsTopLeft.x + (sizePx - ((columns * slotPx) + ((columns - 1) * spacePx))) / 2f
        val startY = coordsTopLeft.y + with(density) { 8.dp.toPx() }
        val centers = mutableListOf<Offset>()
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val idx = r * columns + c
                if (idx >= lettersCount) break
                val cx = startX + c * (slotPx + spacePx) + slotPx / 2f
                val cy = startY + r * (slotPx + spacePx) + slotPx / 2f
                centers.add(Offset(cx, cy))
            }
        }
        return centers
    }

    fun scatterTilesOnce() {
        if (boardSizePx <= 0 || scatteredForWord) return
        val slotPx = with(density) { slotSizeDp.toPx() }.roundToInt()
        val tileSizePx = with(density) { slotSizeDp.toPx() }
        val areaTopF = boardTopLeft.y + boardSizePx + with(density) { 12.dp.toPx() }
        val areaLeftF = boardTopLeft.x + with(density) { 12.dp.toPx() }
        val areaWidthF = boardSizePx.toFloat() - with(density) { 24.dp.toPx() }
        val areaWidthInt = areaWidthF.roundToInt().coerceAtLeast(slotPx)
        val areaHeightInt = max(120, (boardSizePx / 3))
        tileDescs.forEachIndexed { idx, t ->
            val rnd = Random(idx + word.length)
            val xInt = areaLeftF.roundToInt() + rnd.nextInt(0, areaWidthInt)
            val yInt = areaTopF.roundToInt() + rnd.nextInt(0, areaHeightInt)
            val offRaw = Offset(xInt.toFloat(), yInt.toFloat())
            val off = clampOffsetToRoot(offRaw, tileSizePx)
            lastFreeOffsetMap[t.id] = off
            val anim = tileAnimMap[t.id]
            if (anim != null) {
                coroutineScope.launch { anim.animateTo(off, animationSpec = tween(420, easing = FastOutSlowInEasing)) }
            } else {
                tileAnimMap[t.id] = Animatable(off, Offset.VectorConverter)
            }
        }
        scatteredForWord = true
    }

    fun recomputeSlots(coordsTopLeft: Offset, sizePx: Int) {
        boardTopLeft = coordsTopLeft
        boardSizePx = sizePx
        slotCenters = computeSlotCenters(coordsTopLeft, sizePx, slotSizeDp, slotSpacingDp, letters.size)
        val nextIndex = slotCenters.indices.firstOrNull { i -> placedIndexMap.values.none { it == i } }
        if (nextIndex != null) {
            fingerPos = slotCenters[nextIndex]
            coroutineScope.launch {
                fingerAnim.animateTo(targetValue = 1f, animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse))
            }
        } else coroutineScope.launch { fingerAnim.snapTo(0f) }
        scatterTilesOnce()
    }

    fun snapTileToSlotWithPop(tileId: Int, slotIndex: Int) {
        val slotCenter = slotCenters.getOrNull(slotIndex) ?: return
        val tilePxF = with(density) { slotSizeDp.toPx() }
        val anim = tileAnimMap[tileId] ?: return
        placedIndexMap[tileId] = slotIndex
        placedStack.add(tileId)
        val rawTarget = Offset(slotCenter.x - tilePxF / 2f, slotCenter.y - tilePxF / 2f)
        val target = clampOffsetToRoot(rawTarget, tilePxF)
        coroutineScope.launch { anim.animateTo(target, animationSpec = tween(220, easing = FastOutSlowInEasing)) }
        lastFreeOffsetMap[tileId] = target
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun undoLastPlaced() {
        val lastId = placedStack.lastOrNull() ?: return
        placedStack.removeLast()
        placedIndexMap[lastId] = null
        val backOff = lastFreeOffsetMap[lastId] ?: Offset.Zero
        val tilePxF = with(density) { slotSizeDp.toPx() }
        val back = clampOffsetToRoot(backOff, tilePxF)
        val anim = tileAnimMap[lastId] ?: return
        coroutineScope.launch { anim.animateTo(back, animationSpec = tween(260, easing = FastOutSlowInEasing)) }
    }

    fun playWrongSubmitFeedback() {
        wrongWordMessage = "It is a wrong word"
        coroutineScope.launch {
            val seq = listOf(20f, -20f, 12f, -8f, 0f)
            for (v in seq) shakeAnim.animateTo(v, animationSpec = tween(60))
            kotlinx.coroutines.delay(900)
            wrongWordMessage = null
        }
    }

    // initial load on composition (ensures we attempt one fetch even before user toggles category)
    LaunchedEffect(Unit) {
        val (minL, maxL) = rangeForCategory(selectedCategory)
        viewModel.loadInitial(minLen = minL, maxLen = maxL)
    }

    // update placements when the word changes
    LaunchedEffect(word) {
        scatteredForWord = false
        placedStack.clear()
        placedIndexMap.clear()
        tileDescs.forEach { placedIndexMap[it.id] = null }
        tileDescs.forEach { lastFreeOffsetMap[it.id] = Offset(0f, 2000f) }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Word Lab", color = Color.White) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
        )
    }) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).onGloballyPositioned { coords -> rootSize = coords.size }) {
            uiState.backgroundUrl?.let { url ->
                AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
            } ?: Box(modifier = Modifier.fillMaxSize().background(Color(0xFF121212)))

            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Category row (UI only) — we convert to length filter when calling ViewModel
                Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Start) {
                        CategoryButton(text = "Easy", selected = selectedCategory == Category.EASY, onClick = { setSelectedCategory(Category.EASY) })
                        Spacer(modifier = Modifier.width(8.dp))
                        CategoryButton(text = "Medium", selected = selectedCategory == Category.MEDIUM, onClick = { setSelectedCategory(Category.MEDIUM) })
                        Spacer(modifier = Modifier.width(8.dp))
                        CategoryButton(text = "Hard", selected = selectedCategory == Category.HARD, onClick = { setSelectedCategory(Category.HARD) })
                    }
                    // undo + hint
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) undoLastPlaced() else {
                            val lastId = placedStack.lastOrNull(); if (lastId != null) {
                                placedStack.removeAt(placedStack.lastIndex)
                                placedIndexMap[lastId] = null
                                val back = lastFreeOffsetMap[lastId] ?: Offset.Zero
                                val anim = tileAnimMap[lastId]; if (anim != null) coroutineScope.launch { anim.animateTo(back) }
                            }
                        } }) { Icon(Icons.Default.Reply, contentDescription = "Reverse", tint = Color.White) }

                        IconButton(onClick = {
                            hintPressed = true
                            coroutineScope.launch { kotlinx.coroutines.delay(260); hintPressed = false }
                            val nextIndex = (0 until word.length).firstOrNull { slot -> placedIndexMap.values.none { it == slot } } ?: return@IconButton
                            val needed = word[nextIndex]
                            val tile = tileDescs.firstOrNull { placedIndexMap[it.id] == null && it.char.equals(needed, ignoreCase = true) } ?: return@IconButton
                            snapTileToSlotWithPop(tile.id, nextIndex)
                        }) { Icon(painter = painterResource(id = R.drawable.hint), contentDescription = "Hint", tint = Color.Unspecified, modifier = Modifier.size(22.dp)) }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Board
                val shakePx = shakeAnim.value
                Box(modifier = Modifier.fillMaxWidth(0.9f).align(Alignment.CenterHorizontally).aspectRatio(1f)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot(); val sizePx = coords.size.width.coerceAtMost(coords.size.height)
                        recomputeSlots(pos, sizePx)
                    }
                    .offset { IntOffset(shakePx.roundToInt(), 0) }
                    .shadow(12.dp, RoundedCornerShape(14.dp))
                    .border(width = 5.dp, color = Color(0xFF2B3A4B), shape = RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.TopCenter) {
                    Box(modifier = Modifier.padding(boardPaddingDp).fillMaxSize()) {
                        SquareFlowGridVisualTop(modifier = Modifier.fillMaxWidth(), slotSize = slotSizeDp, mainAxisSpacing = slotSpacingDp, crossAxisSpacing = slotSpacingDp, itemCount = letters.size, selection = tileDescs.map { placedIndexMap[it.id] })
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                wrongWordMessage?.let { Text(it, color = Color.Red, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally)) }

                Spacer(modifier = Modifier.weight(2f))

                // bottom controls: Skip & Submit
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    OutlinedButton(onClick = {
                        val (minL, maxL) = rangeForCategory(selectedCategory)
                        viewModel.loadNextLevel(true, minLen = minL, maxLen = maxL)
                    }) { Text("Skip") }

                    Button(onClick = {
                        val assembled = MutableList<Char?>(letters.size) { null }
                        tileDescs.forEach { td -> placedIndexMap[td.id]?.let { idx -> if (idx in assembled.indices) assembled[idx] = td.char } }
                        val candidate = assembled.joinToString("") { it?.toString() ?: "" }
                        if (candidate.equals(word, ignoreCase = true)) {
                            val (minL, maxL) = rangeForCategory(selectedCategory)
                            viewModel.loadNextLevel(true, minLen = minL, maxLen = maxL)
                        } else playWrongSubmitFeedback()
                    }, enabled = placedIndexMap.values.any { it != null }) { Text("Submit") }
                }
            }

            // finger overlay
            val tilePxF = with(LocalDensity.current) { slotSizeDp.toPx() }
            if (fingerVisible.value && slotCenters.isNotEmpty()) {
                val bob = fingerAnim.value * 8f
                Box(modifier = Modifier.offset { IntOffset((fingerPos.x - tilePxF / 2f).roundToInt(), (fingerPos.y - tilePxF / 1.8f + bob).roundToInt()) }.size(28.dp), contentAlignment = Alignment.Center) {
                    Icon(imageVector = Icons.Default.TouchApp, contentDescription = "Place", tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(28.dp))
                }
            }

            // draggable tiles visuals & gestures
            tileDescs.forEach { td ->
                val placed = placedIndexMap[td.id] != null
                val anim = tileAnimMap[td.id] ?: Animatable(Offset(0f, 2000f), Offset.VectorConverter).also { tileAnimMap[td.id] = it }
                val center = if (placed) {
                    val idx = placedIndexMap[td.id]!!
                    slotCenters.getOrNull(idx) ?: (anim.value + Offset(tilePxF / 2f, tilePxF / 2f))
                } else anim.value + Offset(tilePxF / 2f, tilePxF / 2f)

                Box(modifier = Modifier.offset { IntOffset((center.x - tilePxF / 2f).roundToInt(), (center.y - tilePxF / 2f).roundToInt()) }
                    .size(slotSizeDp).shadow(if (placed) 6.dp else 10.dp, RoundedCornerShape(8.dp)).background(if (placed) Color(0xFFF6E0C6) else Color(0xFFDDBA7F), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFFCC9B55), RoundedCornerShape(8.dp))
                    .pointerInput(slotCenters, placed) {
                        if (!placed) {
                            detectDragGestures(onDragEnd = {
                                val centerPos = anim.value + Offset(tilePxF / 2f, tilePxF / 2f)
                                val hitIndex = slotCenters.indexOfFirst { slotCenter ->
                                    val dx = slotCenter.x - centerPos.x
                                    val dy = slotCenter.y - centerPos.y
                                    val distSq = dx * dx + dy * dy
                                    val slotPx = tilePxF
                                    distSq <= (slotPx * 0.6f) * (slotPx * 0.6f)
                                }
                                if (hitIndex >= 0) {
                                    val occupied = placedIndexMap.values.any { it == hitIndex }
                                    if (!occupied) snapTileToSlotWithPop(td.id, hitIndex) else {
                                        val backRaw = lastFreeOffsetMap[td.id] ?: anim.value
                                        val back = clampOffsetToRoot(backRaw, tilePxF)
                                        coroutineScope.launch { anim.animateTo(back, animationSpec = tween(260, easing = FastOutSlowInEasing)) }
                                        lastFreeOffsetMap[td.id] = back
                                    }
                                } else {
                                    val backRaw = lastFreeOffsetMap[td.id] ?: anim.value
                                    val back = clampOffsetToRoot(backRaw, tilePxF)
                                    coroutineScope.launch { anim.animateTo(back, animationSpec = tween(260, easing = FastOutSlowInEasing)) }
                                }
                            }, onDrag = { change, dragAmount ->
                                change.consumeAllChanges()
                                val newRaw = anim.value + dragAmount
                                val clamped = clampOffsetToRoot(newRaw, tilePxF)
                                coroutineScope.launch { anim.snapTo(clamped) }
                                lastFreeOffsetMap[td.id] = clamped
                            })
                        }
                    }
                    .pointerInput(td.id) {
                        detectTapGestures(onTap = {
                            if (placedIndexMap[td.id] == null) {
                                val nextIndex = (0 until word.length).firstOrNull { slot -> placedIndexMap.values.none { it == slot } }
                                if (nextIndex != null) snapTileToSlotWithPop(td.id, nextIndex)
                            } else {
                                placedIndexMap[td.id] = null
                                val backRaw = lastFreeOffsetMap[td.id] ?: Offset(0f, 2000f)
                                val back = clampOffsetToRoot(backRaw, tilePxF)
                                coroutineScope.launch { anim.animateTo(back, animationSpec = tween(260, easing = FastOutSlowInEasing)) }
                                placedStack.remove(td.id)
                            }
                        })
                    }, contentAlignment = Alignment.Center) {
                    Text(td.char.toString(), fontSize = 22.sp, color = Color(0xFF3A2B1F))
                }
            }
        }
    }
}

/** small category button (same as used earlier) */
@Composable
private fun CategoryButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White
    Surface(tonalElevation = if (selected) 4.dp else 0.dp, shape = RoundedCornerShape(12.dp), color = background, modifier = Modifier.height(32.dp).defaultMinSize(minWidth = 70.dp)) {
        Box(modifier = Modifier.padding(horizontal = 8.dp).fillMaxHeight().wrapContentWidth(Alignment.CenterHorizontally).pointerInput(Unit) { detectTapGestures { onClick() } }, contentAlignment = Alignment.Center) {
            Text(text, color = contentColor, fontSize = 12.sp)
        }
    }
}

/** layout helper */
@Composable
fun SquareFlowGridVisualTop(modifier: Modifier = Modifier, slotSize: Dp, mainAxisSpacing: Dp = 0.dp, crossAxisSpacing: Dp = 0.dp, itemCount: Int, selection: List<Int?>) {
    Layout(modifier = modifier, content = {
        repeat(itemCount) { Box(modifier = Modifier.size(slotSize)) { } }
    }) { measurables, constraints ->
        val slotPx = slotSize.roundToPx()
        val spacingX = mainAxisSpacing.roundToPx()
        val spacingY = crossAxisSpacing.roundToPx()
        val maxWidth = constraints.maxWidth
        val cellTotal = slotPx + spacingX
        val columns = max(1, (maxWidth + spacingX) / cellTotal)
        val rows = (itemCount + columns - 1) / columns
        val childConstraints = androidx.compose.ui.unit.Constraints.fixed(slotPx, slotPx)
        val placeables = measurables.map { it.measure(childConstraints) }
        val heightUsed = (rows * slotPx) + ((rows - 1) * spacingY)
        layout(width = constraints.maxWidth, height = heightUsed.coerceAtLeast(0)) {
            for (i in placeables.indices) {
                val col = i % columns
                val row = i / columns
                val x = col * (slotPx + spacingX)
                val y = row * (slotPx + spacingY)
                placeables[i].placeRelative(x = x, y = y)
            }
        }
    }
}

/** map category -> min/max length */
private fun rangeForCategory(cat: Category): Pair<Int, Int> = when (cat) {
    Category.EASY -> 4 to 5
    Category.MEDIUM -> 6 to 7
    Category.HARD -> 8 to 10
}
