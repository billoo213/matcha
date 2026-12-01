package com.matcha.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// --- Modèles de données ---
data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Bitmap
)

data class DailyForecast(
    val dayName: String,
    val maxTemp: Int,
    val minTemp: Int,
    val description: String
)

data class WeatherData(
    val city: String,
    val temperature: Int,
    val description: String,
    val forecasts: List<DailyForecast>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                MatchaLauncherScreen()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MatchaLauncherScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("matcha_launcher_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    // --- Heure & Date en temps réel ---
    var currentTime by remember { mutableStateOf(Calendar.getInstance().time) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Calendar.getInstance().time
            delay(1000L)
        }
    }

    // --- Liste de toutes les applications installées ---
    var installedApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    LaunchedEffect(Unit) {
        installedApps = loadInstalledApps(context)
    }

    // --- 6 Emplacements d'icônes à droite de l'écran d'accueil ---
    val favoriteSlots = remember {
        mutableStateListOf<String?>().apply {
            for (i in 0 until 6) {
                add(prefs.getString("slot_$i", null))
            }
        }
    }

    fun saveSlot(index: Int, packageName: String?) {
        favoriteSlots[index] = packageName
        prefs.edit().apply {
            if (packageName == null) remove("slot_$index")
            else putString("slot_$index", packageName)
            apply()
        }
    }

    // --- États des boîtes de dialogue ---
    var selectedSlotForAction by remember { mutableStateOf<Int?>(null) }
    var selectedSlotForPicker by remember { mutableStateOf<Int?>(null) }
    var showAllAppsDrawer by remember { mutableStateOf(false) }
    var showWeatherDialog by remember { mutableStateOf(false) }

    // --- État Météo ---
    var cityName by remember { mutableStateOf(prefs.getString("weather_city", "Paris") ?: "Paris") }
    var weatherData by remember {
        mutableStateOf(
            WeatherData(
                city = cityName,
                temperature = 21,
                description = "Ciel dégagé",
                forecasts = listOf(
                    DailyForecast("Mar", 22, 14, "Ciel dégagé"),
                    DailyForecast("Mer", 24, 15, "Ensoleillé"),
                    DailyForecast("Jeu", 20, 13, "Nuageux")
                )
            )
        )
    }
    var isLoadingWeather by remember { mutableStateOf(false) }

    fun refreshWeather(targetCity: String) {
        scope.launch {
            isLoadingWeather = true
            val result = fetchWeatherForCity(targetCity)
            if (result != null) {
                weatherData = result
                cityName = result.city
                prefs.edit().putString("weather_city", result.city).apply()
            }
            isLoadingWeather = false
        }
    }

    LaunchedEffect(Unit) {
        refreshWeather(cityName)
    }

    // Gestion du bouton Retour sur le Launcher
    BackHandler(enabled = showAllAppsDrawer || selectedSlotForPicker != null || selectedSlotForAction != null) {
        when {
            selectedSlotForPicker != null -> selectedSlotForPicker = null
            selectedSlotForAction != null -> selectedSlotForAction = null
            showAllAppsDrawer -> showAllAppsDrawer = false
        }
    }

    // Formatage des dates en Français
    val frenchLocale = Locale.FRENCH
    val dayOfWeekUpper = remember(currentTime) {
        SimpleDateFormat("EEEE", frenchLocale).format(currentTime).uppercase(frenchLocale)
    }
    val dayNumber = remember(currentTime) {
        SimpleDateFormat("dd", frenchLocale).format(currentTime)
    }
    val monthShort = remember(currentTime) {
        SimpleDateFormat("MMM", frenchLocale).format(currentTime).uppercase(frenchLocale).replace(".", "")
    }
    val fullDateSecond = remember(currentTime) {
        val raw = SimpleDateFormat("EEEE d MMMM yyyy", frenchLocale).format(currentTime)
        raw.replaceFirstChar { it.titlecase(frenchLocale) }
    }
    val hourStr = remember(currentTime) { SimpleDateFormat("HH", frenchLocale).format(currentTime) }
    val minStr = remember(currentTime) { SimpleDateFormat("mm", frenchLocale).format(currentTime) }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. FOND D'ÉCRAN (fond1.png ou fallback Matcha)
        MatchaBackground()

        // 2. INTERFACE PRINCIPALE ADAPTATIVE
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val screenHeight = maxHeight
            val screenWidth = maxWidth

            // --- EN HAUT À GAUCHE : Jour en gras de bas en haut + Combinaison Jour/Mois ---
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Jour de la semaine en gras écrit de bas en haut complètement à gauche
                Text(
                    text = dayOfWeekUpper,
                    color = Color(0xFFF6F8E8),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                    modifier = Modifier.verticalBottomToTop()
                )

                Spacer(modifier = Modifier.width(10.dp))

                // Combinaison élégante pour le nombre de jours et le mois
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(
                            color = Color.Black.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = dayNumber,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 30.sp
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .width(28.dp)
                            .padding(vertical = 4.dp),
                        thickness = 1.5.dp,
                        color = Color(0xFFD4E69C)
                    )
                    Text(
                        text = monthShort,
                        color = Color(0xFFD4E69C),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                }
            }

            // --- EN HAUT À DROITE : Horloge Digitale Flip Clock ---
            FlipClockWidget(
                hour = hourStr,
                minute = minStr,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 20.dp, end = 16.dp)
            )

            // --- DEUXIÈME AFFICHAGE DE LA DATE + MÉTÉO (en dessous de l'horloge) ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        top = screenHeight * 0.27f,
                        start = 18.dp,
                        end = 86.dp // Laisse l'espace pour la colonne des 6 icônes à droite
                    )
            ) {
                // Deuxième affichage de la date (inspiré de source1.jpg dans la bande vert clair)
                Surface(
                    color = Color(0xFF2E3A1C).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = fullDateSecond,
                        color = Color(0xFF232D14),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Widget Météo personnalisable (en dessous de l'horloge)
                WeatherWidgetCard(
                    weather = weatherData,
                    isLoading = isLoadingWeather,
                    onClick = { showWeatherDialog = true }
                )
            }

            // --- À DROITE DE L'ÉCRAN D'ACCUEIL : 6 Icônes personnalisables ---
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp, top = 76.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (slotIndex in 0 until 6) {
                    val pkg = favoriteSlots[slotIndex]
                    val appInfo = remember(pkg, installedApps) {
                        installedApps.find { it.packageName == pkg }
                    }

                    CustomizableAppSlot(
                        appInfo = appInfo,
                        onClick = {
                            if (appInfo == null) {
                                // Si l'emplacement est vide, ouvre directement le sélecteur d'application
                                selectedSlotForPicker = slotIndex
                            } else {
                                // Message demandé : Voulez-vous retirer ou remplacer l'icône (ou ouvrir)
                                selectedSlotForAction = slotIndex
                            }
                        },
                        onLongClick = {
                            selectedSlotForAction = slotIndex
                        }
                    )
                }
            }

            // --- EMPLACEMENT CONVENABLE (En bas à gauche) : Icône Toutes les applications ---
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 26.dp, bottom = 32.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF4F682C),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(60.dp)
                        .clickable { showAllAppsDrawer = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "Toutes les applications",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Applications",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // --- DIALOGUE : Voulez-vous retirer ou remplacer l'icône ? ---
        if (selectedSlotForAction != null) {
            val slotIndex = selectedSlotForAction!!
            val currentPkg = favoriteSlots[slotIndex]
            val currentApp = installedApps.find { it.packageName == currentPkg }

            AlertDialog(
                onDismissRequest = { selectedSlotForAction = null },
                title = {
                    Text(
                        text = currentApp?.label ?: "Emplacement ${slotIndex + 1}",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text("Voulez-vous ouvrir l'application, remplacer l'icône ou retirer l'icône de l'écran d'accueil ?")
                },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (currentApp != null) {
                            Button(
                                onClick = {
                                    launchApp(context, currentApp.packageName)
                                    selectedSlotForAction = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F682C))
                            ) {
                                Text("Ouvrir ${currentApp.label}")
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                val targetSlot = slotIndex
                                selectedSlotForAction = null
                                selectedSlotForPicker = targetSlot
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remplacer l'icône")
                        }

                        if (currentApp != null) {
                            OutlinedButton(
                                onClick = {
                                    saveSlot(slotIndex, null)
                                    selectedSlotForAction = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                            ) {
                                Text("Retirer l'icône")
                            }
                        }
                    }
                }
            )
        }

        // --- SÉLECTEUR D'APPLICATION (pour installer une icône sur l'un des 6 emplacements) ---
        if (selectedSlotForPicker != null) {
            val slotIndex = selectedSlotForPicker!!
            AppDrawerOverlay(
                title = "Choisir une application (Emplacement ${slotIndex + 1})",
                apps = installedApps,
                onDismiss = { selectedSlotForPicker = null },
                onAppSelected = { app ->
                    saveSlot(slotIndex, app.packageName)
                    selectedSlotForPicker = null
                }
            )
        }

        // --- TIROIR DE TOUTES LES APPLICATIONS ---
        if (showAllAppsDrawer) {
            AppDrawerOverlay(
                title = "Toutes les applications",
                apps = installedApps,
                onDismiss = { showAllAppsDrawer = false },
                onAppSelected = { app ->
                    showAllAppsDrawer = false
                    launchApp(context, app.packageName)
                }
            )
        }

        // --- DIALOGUE PERSONNALISATION MÉTÉO ---
        if (showWeatherDialog) {
            WeatherCityDialog(
                currentCity = cityName,
                onDismiss = { showWeatherDialog = false },
                onCitySelected = { newCity ->
                    showWeatherDialog = false
                    refreshWeather(newCity)
                },
                onOpenGoogleWeather = {
                    showWeatherDialog = false
                    val query = Uri.encode("météo $cityName")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$query"))
                    context.startActivity(intent)
                }
            )
        }
    }
}

// --- COMPOSANT : Fond d'écran fond1.png (avec secours automatique) ---
@Composable
fun MatchaBackground() {
    val context = LocalContext.current
    val drawableId = remember {
        context.resources.getIdentifier("fond1", "drawable", context.packageName)
    }

    if (drawableId != 0) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = "Fond Matcha",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        // Rendu fidèle de fond1.png si l'image n'a pas encore été copiée dans res/drawable/
        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val foldX = w * 0.38f

            val bands = listOf(
                Triple(0f, 0.25f, Pair(Color(0xFF728C32), Color(0xFF667F2B))),
                Triple(0.25f, 0.39f, Pair(Color(0xFFC5DC7E), Color(0xFFB5CC6E))),
                Triple(0.39f, 0.51f, Pair(Color(0xFFFDFDFD), Color(0xFFF2F2F2))),
                Triple(0.51f, 0.65f, Pair(Color(0xFFF9B69B), Color(0xFFF2A88B))),
                Triple(0.65f, 1.0f, Pair(Color(0xFFFC6C95), Color(0xFFF25C87)))
            )

            bands.forEach { (startRatio, endRatio, colors) ->
                val topY = h * startRatio
                val bandH = h * (endRatio - startRatio)
                // Colonne gauche
                drawRect(
                    color = colors.first,
                    topLeft = Offset(0f, topY),
                    size = Size(foldX, bandH)
                )
                // Zone principale droite
                drawRect(
                    color = colors.second,
                    topLeft = Offset(foldX, topY),
                    size = Size(w - foldX, bandH)
                )
            }
        }
    }
}

// --- COMPOSANT : Flip Clock (Horloge digitale à volets en haut à droite) ---
@Composable
fun FlipClockWidget(
    hour: String,
    minute: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlipClockCard(value = hour)
        Text(
            text = ":",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold
        )
        FlipClockCard(value = minute)
    }
}

@Composable
fun FlipClockCard(value: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 76.dp, height = 84.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF28311B),
                        Color(0xFF1B2212),
                        Color(0xFF28311B)
                    )
                )
            )
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(250))
            },
            label = "FlipClockAnimation"
        ) { targetValue ->
            Text(
                text = targetValue,
                color = Color(0xFFF5F9E9),
                fontSize = 44.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        // Ligne centrale typique des horloges Flip Clock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Color.Black.copy(alpha = 0.65f))
        )
    }
}

// --- COMPOSANT : Carte Météo ---
@Composable
fun WeatherWidgetCard(
    weather: WeatherData,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.85f),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF556B2F),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = weather.city,
                        color = Color(0xFF222222),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }

                Text(
                    text = if (isLoading) "..." else "${weather.temperature}°C",
                    color = Color(0xFF4F682C),
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp
                )
            }

            Text(
                text = "${weather.description} • Cliquez pour changer de ville",
                color = Color(0xFF444444),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            if (weather.forecasts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weather.forecasts.take(3).forEach { day ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .background(
                                    Color(0xFF728C32).copy(alpha = 0.12f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = day.dayName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E3A1C)
                            )
                            Text(
                                text = "${day.maxTemp}° / ${day.minTemp}°",
                                fontSize = 11.sp,
                                color = Color(0xFF333333)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- COMPOSANT : Emplacement d'icône (parmi les 6 à droite) ---
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomizableAppSlot(
    appInfo: AppInfo?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .shadow(if (appInfo != null) 6.dp else 0.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (appInfo != null) Color(0xFF22252A).copy(alpha = 0.88f)
                else Color.White.copy(alpha = 0.28f)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(8.dp)
    ) {
        if (appInfo != null) {
            Image(
                bitmap = appInfo.icon.asImageBitmap(),
                contentDescription = appInfo.label,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Ajouter une application",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

// --- COMPOSANT : Liste des applications avec barre de recherche en haut ---
@Composable
fun AppDrawerOverlay(
    title: String,
    apps: List<AppInfo>,
    onDismiss: () -> Unit,
    onAppSelected: (AppInfo) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE1F2617))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // En-tête + bouton fermer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fermer",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Barre de recherche en haut
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher une application...", color = Color.LightGray) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Effacer", tint = Color.White)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFFC5DC7E),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Grille d'applications
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 80.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAppSelected(app) }
                            .padding(6.dp)
                    ) {
                        Image(
                            bitmap = app.icon.asImageBitmap(),
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = app.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

// --- COMPOSANT : Boîte de dialogue pour changer la ville de la météo ---
@Composable
fun WeatherCityDialog(
    currentCity: String,
    onDismiss: () -> Unit,
    onCitySelected: (String) -> Unit,
    onOpenGoogleWeather: () -> Unit
) {
    var cityInput by remember { mutableStateOf(currentCity) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personnaliser la Météo", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Entrez le nom de la ville souhaitée (affichage en °C et prévisions des jours) :")
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text("Ville (ex: Paris, Alger, Lyon, Tokyo...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = onOpenGoogleWeather,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Ouvrir Google Météo complet")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (cityInput.isNotBlank()) {
                        onCitySelected(cityInput.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F682C))
            ) {
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

// --- UTILITAIRE : Écriture verticale de bas en haut ---
fun Modifier.verticalBottomToTop() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.height, placeable.width) {
        placeable.place(
            x = -(placeable.width / 2 - placeable.height / 2),
            y = -(placeable.height / 2 - placeable.width / 2)
        )
    }
}.graphicsLayer {
    rotationZ = -90f
}

// --- UTILITAIRE : Chargement des applications installées ---
suspend fun loadInstalledApps(context: Context): List<AppInfo> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }

    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(mainIntent, 0)
    }

    resolveInfos
        .mapNotNull { info ->
            val pkg = info.activityInfo.packageName
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm).toString()
            val drawable = info.loadIcon(pm)
            AppInfo(
                label = label,
                packageName = pkg,
                icon = drawableToBitmap(drawable)
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 128
    val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 128
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

fun launchApp(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
        context.startActivity(launchIntent)
    }
}

// --- UTILITAIRE : Récupération météo en temps réel (Open-Meteo en °C et Français) ---
suspend fun fetchWeatherForCity(cityQuery: String): WeatherData? = withContext(Dispatchers.IO) {
    try {
        val encoded = URLEncoder.encode(cityQuery, "UTF-8")
        val geoUrl = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=fr&format=json")
        val geoConn = (geoUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
        }
        val geoResponse = geoConn.inputStream.bufferedReader().readText()
        val geoJson = JSONObject(geoResponse)
        val results = geoJson.optJSONArray("results") ?: return@withContext null
        if (results.length() == 0) return@withContext null

        val firstCity = results.getJSONObject(0)
        val resolvedName = firstCity.optString("name", cityQuery)
        val country = firstCity.optString("country", "")
        val displayCity = if (country.isNotBlank()) "$resolvedName, $country" else resolvedName
        val lat = firstCity.getDouble("latitude")
        val lon = firstCity.getDouble("longitude")

        val weatherUrl = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&timezone=auto"
        )
        val weatherConn = (weatherUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
        }
        val weatherResponse = weatherConn.inputStream.bufferedReader().readText()
        val weatherJson = JSONObject(weatherResponse)

        val current = weatherJson.getJSONObject("current")
        val currentTemp = current.getDouble("temperature_2m").toInt()
        val currentCode = current.getInt("weather_code")

        val daily = weatherJson.getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val maxTemps = daily.getJSONArray("temperature_2m_max")
        val minTemps = daily.getJSONArray("temperature_2m_min")
        val codes = daily.getJSONArray("weather_code")

        val inputFmt = SimpleDateFormat("yyyy-MM-dd", Locale.FRENCH)
        val dayFmt = SimpleDateFormat("EEE", Locale.FRENCH)

        val forecasts = mutableListOf<DailyForecast>()
        for (i in 1 until minOf(4, times.length())) {
            val dateObj = inputFmt.parse(times.getString(i)) ?: Date()
            val dayLabel = dayFmt.format(dateObj).replaceFirstChar { it.titlecase(Locale.FRENCH) }
            forecasts.add(
                DailyForecast(
                    dayName = dayLabel,
                    maxTemp = maxTemps.getDouble(i).toInt(),
                    minTemp = minTemps.getDouble(i).toInt(),
                    description = weatherCodeToFrench(codes.getInt(i))
                )
            )
        }

        WeatherData(
            city = displayCity,
            temperature = currentTemp,
            description = weatherCodeToFrench(currentCode),
            forecasts = forecasts
        )
    } catch (e: Exception) {
        null
    }
}

fun weatherCodeToFrench(code: Int): String = when (code) {
    0 -> "Ciel dégagé"
    1, 2 -> "Partiellement nuageux"
    3 -> "Couvert"
    45, 48 -> "Brouillard"
    51, 53, 55 -> "Bruine légère"
    61, 63, 65 -> "Pluie"
    71, 73, 75 -> "Chute de neige"
    80, 81, 82 -> "Averses de pluie"
    95, 96, 99 -> "Orageux"
    else -> "Ciel dégagé"
}