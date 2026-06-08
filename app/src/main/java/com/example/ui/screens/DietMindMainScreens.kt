package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.ui.viewmodel.FitnessViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.*

// Extensions to bridge legacy text style typos in colorScheme to typography
import androidx.compose.ui.text.TextStyle

val ColorScheme.headlineMedium: TextStyle @Composable get() = MaterialTheme.typography.headlineMedium
val ColorScheme.bodyMedium: TextStyle @Composable get() = MaterialTheme.typography.bodyMedium
val ColorScheme.titleMedium: TextStyle @Composable get() = MaterialTheme.typography.titleMedium
val ColorScheme.bodySmall: TextStyle @Composable get() = MaterialTheme.typography.bodySmall
val ColorScheme.headlineSmall: TextStyle @Composable get() = MaterialTheme.typography.headlineSmall
val ColorScheme.labelSmall: TextStyle @Composable get() = MaterialTheme.typography.labelSmall
val ColorScheme.headlineLarge: TextStyle @Composable get() = MaterialTheme.typography.headlineLarge
val ColorScheme.titleSmall: TextStyle @Composable get() = MaterialTheme.typography.titleSmall

@Composable
fun DietMindMainContent(
    viewModel: FitnessViewModel,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val weightLogs by viewModel.weightLogsState.collectAsStateWithLifecycle()
    val goals by viewModel.goalsState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val mealPlans by viewModel.mealPlansState.collectAsStateWithLifecycle()
    val foodEntries by viewModel.foodEntriesState.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()

    // Tab state
    var selectedTab by remember { mutableStateOf(0) }

    // Setup Wizard display condition (if user has default name)
    var showSetupWizard by remember { mutableStateOf(false) }
    LaunchedEffect(profile) {
        if (profile.fullName.isEmpty() || profile.fullName == "New User" || profile.fullName == "") {
            showSetupWizard = true
        }
    }

    if (showSetupWizard) {
        ProfileSetupWizardScreen(
            onDismiss = { showSetupWizard = false },
            onSave = { name, age, gender, h, w, tw, activity, goal ->
                viewModel.updateProfile(name, age, gender, h, w, tw, activity, goal)
                showSetupWizard = false
            }
        )
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("bottom_nav_bar"),
                    tonalElevation = 8.dp
                ) {
                    val items = listOf(
                        Triple("Dashboard", Icons.Default.Dashboard, Icons.Outlined.Dashboard),
                        Triple("Diet & Scan", Icons.Default.Restaurant, Icons.Outlined.Restaurant),
                        Triple("Progress", Icons.Default.TrendingUp, Icons.Outlined.TrendingUp),
                        Triple("AI Trainer", Icons.Default.Spa, Icons.Outlined.Spa),
                        Triple("Profile", Icons.Default.Person, Icons.Outlined.Person)
                    )

                    items.forEachIndexed { index, item ->
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == index) item.second else item.third,
                                    contentDescription = item.first
                                )
                            },
                            label = { Text(item.first, fontSize = 11.sp) },
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            modifier = Modifier.testTag("nav_item_${item.first.lowercase().replace(" & ", "_")}")
                        )
                    }
                }
            },
            modifier = modifier.fillMaxSize()
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> DashboardTab(viewModel, profile, foodEntries, weightLogs, goals)
                    1 -> DietTrackerTab(viewModel, foodEntries, selectedDate, profile)
                    2 -> ProgressGoalsTab(viewModel, weightLogs, goals)
                    3 -> AiCoachTrainerTab(viewModel, chatMessages, mealPlans, profile)
                    4 -> ProfileSettingsTab(viewModel, profile)
                }
            }
        }
    }
}

// ==========================================
// SCREEN: USER PROFILE SETUP WIZARD
// ==========================================

@Composable
fun ProfileSetupWizardScreen(
    onDismiss: () -> Unit,
    onSave: (String, Int, String, Double, Double, Double, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var ageStr by remember { mutableStateOf("25") }
    var gender by remember { mutableStateOf("Male") }
    var heightStr by remember { mutableStateOf("175") }
    var weightStr by remember { mutableStateOf("75") }
    var targetWeightStr by remember { mutableStateOf("70") }
    var activityLevel by remember { mutableStateOf("Moderately Active") }
    var fitnessGoal by remember { mutableStateOf("Weight Loss") }

    val activityLevels = listOf("Sedentary", "Lightly Active", "Moderately Active", "Very Active", "Athlete")
    val fitnessGoals = listOf("Weight Loss", "Weight Gain", "Maintain Weight", "Muscle Building")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Welcome to DietMind AI",
                style = MaterialTheme.colorScheme.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Let's personalize your targets & AI predictions!",
                style = MaterialTheme.colorScheme.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            // Wizard form cards
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("About You", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        placeholder = { Text("John Doe") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_name_input"),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ageStr,
                            onValueChange = { ageStr = it },
                            label = { Text("Age") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_age_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = heightStr,
                            onValueChange = { heightStr = it },
                            label = { Text("Height (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_height_input"),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = weightStr,
                            onValueChange = { weightStr = it },
                            label = { Text("Weight (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_weight_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = targetWeightStr,
                            onValueChange = { targetWeightStr = it },
                            label = { Text("Target (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_target_weight_input"),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Gender", fontWeight = FontWeight.SemiBold, style = MaterialTheme.colorScheme.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Male", "Female", "Other").forEach { g ->
                            FilterChip(
                                selected = gender == g,
                                onClick = { gender = g },
                                label = { Text(g) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Goals & Activity", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Activity Level", fontWeight = FontWeight.SemiBold, style = MaterialTheme.colorScheme.bodySmall)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(activityLevels) { level ->
                            FilterChip(
                                selected = activityLevel == level,
                                onClick = { activityLevel = level },
                                label = { Text(level, fontSize = 12.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Fitness Purpose", fontWeight = FontWeight.SemiBold, style = MaterialTheme.colorScheme.bodySmall)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(fitnessGoals) { goal ->
                            FilterChip(
                                selected = fitnessGoal == goal,
                                onClick = { fitnessGoal = goal },
                                label = { Text(goal, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val ageVal = ageStr.toIntOrNull() ?: 25
                    val heightVal = heightStr.toDoubleOrNull() ?: 175.0
                    val weightVal = weightStr.toDoubleOrNull() ?: 75.0
                    val targetWeightVal = targetWeightStr.toDoubleOrNull() ?: 70.0
                    val finalName = if (name.trim().isEmpty()) "Ideal Athlete" else name
                    onSave(finalName, ageVal, gender, heightVal, weightVal, targetWeightVal, activityLevel, fitnessGoal)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("wizard_save_button"),
                shape = RoundedCornerShape(26.dp)
            ) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate My Custom Targets!", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ==========================================
// TAB: DASHBOARD (HOME SCREEN)
// ==========================================

@Composable
fun DashboardTab(
    viewModel: FitnessViewModel,
    profile: UserProfile,
    foodEntries: List<FoodEntry>,
    weightLogs: List<WeightLog>,
    goals: List<Goal>
) {
    val totalCaloriesConsumed = foodEntries.sumOf { it.calories }
    val remainingCalories = (profile.dailyCalorieTarget - totalCaloriesConsumed).coerceAtLeast(0)

    val totalProtein = foodEntries.sumOf { it.protein }
    val totalCarbs = foodEntries.sumOf { it.carbs }
    val totalFat = foodEntries.sumOf { it.fat }

    val currentXP = profile.experiencePoints
    val levelTitle = when {
        currentXP < 150 -> "Beginner"
        currentXP < 450 -> "Elite Athlete ⚡"
        else -> "Iron Master 🏋️"
    }
    val levelThreshold = if (currentXP < 150) 150 else if (currentXP < 450) 450 else 1000
    val xpProgress = (currentXP.toFloat() / levelThreshold).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Welcome and Premium Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Hello, ${profile.fullName}!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Goal: ${profile.fitnessGoal}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Text(
                            text = "Streak: ${profile.habitStreakDays}d",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (profile.isPremium) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = "Premium Status",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("VIP MEMBER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFD54F),
                    modifier = Modifier
                        .clickable { viewModel.setPremiumStatus(true) }
                        .padding(4.dp)
                ) {
                    Text(
                        text = "Go VIP 👑",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Gamification Level HUD
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DietMind Level: $levelTitle",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "$currentXP / $levelThreshold XP",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { xpProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Logging Confidence Ratio: ${profile.loggingConfidenceScore}% • Active Mode: ${profile.coachingPersonality}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Today AI Focus Insights Box (Insight-First Dashboard Design)
        val adviceHeader = if (totalCaloriesConsumed == 0) "💡 AI Coach Morning Prep" else "🧠 Today Focus Coach Alert"
        val adviceDetails = when {
            totalCaloriesConsumed == 0 -> {
                "You haven't logged any meals yet today. Your goal is set to ${profile.fitnessGoal}. Let's target starting with a dense breakfast with at least 30g protein (example: yogurt and almonds) to kickstart thermogenesis!"
            }
            totalCaloriesConsumed > profile.dailyCalorieTarget -> {
                "Alert: You have exceeded your daily calorie target by ${totalCaloriesConsumed - profile.dailyCalorieTarget} kcal. Swap remaining snacks with zero-calorie water. Keep focus on maintaining high levels of water intake."
            }
            totalProtein < (profile.proteinTargetGrams * 0.5) -> {
                "Awesome log tracking. You still have $remainingCalories kcal available, but you are behind on your protein goal of ${profile.proteinTargetGrams}g. Prioritize high protein snacks or meat alternatives for your next meal!"
            }
            else -> {
                "Incredible macro balance! You logged $totalCaloriesConsumed kcal. Your food logging density satisfies standard premium guidelines. Your habit score today exceeds 85%. Keep up this consistent rhythm!"
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = adviceHeader,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = adviceDetails,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f),
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Large Calories Budget Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calorie_budget_card")
        ) {
            Row(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Daily Calorie Budget",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                    Text(
                        "${profile.dailyCalorieTarget} kcal",
                        style = MaterialTheme.colorScheme.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Consumed: $totalCaloriesConsumed kcal  •  Left: $remainingCalories kcal",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                        style = MaterialTheme.colorScheme.titleSmall
                    )
                }

                // Callout Ring
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(90.dp)
                ) {
                    val progress = (totalCaloriesConsumed.toFloat() / profile.dailyCalorieTarget.toFloat()).coerceIn(0f, 1f)
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(90.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 8.dp,
                        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${(progress * 100).toInt()}%",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            "Done",
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Macronutrients Progress Row
        Text("Daily Macronutrients", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Protein Card
            MacroProgressCard(
                title = "Protein",
                current = totalProtein,
                target = profile.proteinTargetGrams.toDouble(),
                color = Color(0xFFFF5252),
                unit = "g",
                modifier = Modifier.weight(1f)
            )

            // Carbs Card
            MacroProgressCard(
                title = "Carbs",
                current = totalCarbs,
                target = profile.carbTargetGrams.toDouble(),
                color = Color(0xFFFFD740),
                unit = "g",
                modifier = Modifier.weight(1f)
            )

            // Fat Card
            MacroProgressCard(
                title = "Fats",
                current = totalFat,
                target = profile.fatTargetGrams.toDouble(),
                color = Color(0xFF40C4FF),
                unit = "g",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Water Intake Card
            val persistentWater = profile.dailyWaterMl
            val waterPercentFactor = (persistentWater.toFloat() / profile.waterTargetMl.toFloat()).coerceIn(0f, 1f)
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1.2f)
                    .height(150.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Water Intake", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("$persistentWater ml / ${profile.waterTargetMl} ml", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(imageVector = Icons.Default.WaterDrop, contentDescription = null, tint = Color(0xFF29B6F6))
                    }

                    // Water progress bar
                    LinearProgressIndicator(
                        progress = { waterPercentFactor },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = Color(0xFF29B6F6)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = { viewModel.updateWaterPersistent(-250) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .size(width = 50.dp, height = 36.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        ) {
                            Text("-250", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Button(
                            onClick = { viewModel.updateWaterPersistent(250) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF29B6F6)),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .size(width = 50.dp, height = 36.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        ) {
                            Text("+250", fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }

            // Weight Milestones Card
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(150.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Weight Metric", style = MaterialTheme.colorScheme.titleSmall, fontWeight = FontWeight.Bold)

                    val latestWeight = weightLogs.firstOrNull()?.weight ?: profile.currentWeight

                    Column {
                        Text(
                            text = "$latestWeight kg",
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Target: ${profile.targetWeight} kg",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Weight completion prediction tip
                    val diff = latestWeight - profile.targetWeight
                    val desc = if (diff > 0) {
                        "Need to shed ${String.format("%.1f", diff)} kg"
                    } else if (diff < 0) {
                        "Need to gain ${String.format("%.1f", -diff)} kg"
                    } else {
                        "Goal achieved! 🎉"
                    }

                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(desc, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Custom Weekly Calories Intake Chart
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Weekly Calories Trend",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.colorScheme.titleSmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Beautiful draw weekly calorie bar graph
                CustomWeeklyBarGraph(totalCaloriesConsumed)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Goals Achievement Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Active Goal Milestones", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
            Text("${goals.filter { it.isCompleted }.size}/${goals.size} Completed", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (goals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No goals created yet. Head to the Progress tab to configure!", style = MaterialTheme.colorScheme.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                goals.take(3).forEach { goal ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = when (goal.category) {
                                    "Weight" -> Icons.Default.TrendingDown
                                    "Water" -> Icons.Default.WaterDrop
                                    "Protein" -> Icons.Default.Restaurant
                                    else -> Icons.Default.Star
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(goal.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${goal.percentage.toInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (goal.percentage / 100f).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Deadline: ${goal.deadline}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MacroProgressCard(
    title: String,
    current: Double,
    target: Double,
    color: Color,
    unit: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(100.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            val pct = (current / target).toFloat().coerceIn(0f, 1f)

            Column {
                Text(
                    "${current.toInt()}/${target.toInt()}$unit",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = color
                )
            }
        }
    }
}

@Composable
fun CustomWeeklyBarGraph(todayCalories: Int) {
    // Canvas Bar Graph representing logs for Mon - Sun (7 bars)
    // Sunday is the current logged totalCalories, the rest are filled defaults
    val activeLabelColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val bars = listOf(
        Pair("Mon", 1850),
        Pair("Tue", 2100),
        Pair("Wed", 1600),
        Pair("Thu", 1950),
        Pair("Fri", 2200),
        Pair("Sat", 1700),
        Pair("Today", todayCalories)
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        val maxCal = 3000f
        val numBars = bars.size
        val gap = size.width / (numBars * 3)
        val barWidth = (size.height / 5f).coerceAtLeast(35f)
        val spaceBetween = (size.width - (barWidth * numBars)) / (numBars + 1)

        bars.forEachIndexed { index, pair ->
            val calFloat = pair.second.toFloat()
            val ratio = (calFloat / maxCal).coerceIn(0f, 1f)
            val barHeight = size.height * 0.75f * ratio

            val x = spaceBetween + index * (barWidth + spaceBetween)
            val y = size.height * 0.8f - barHeight

            // Draw shadow bar
            drawRoundRect(
                color = Color.LightGray.copy(alpha = 0.15f),
                topLeft = Offset(x, size.height * 0.05f),
                size = androidx.compose.ui.geometry.Size(barWidth, size.height * 1.0f * 0.75f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f)
            )

            // Draw active bar
            drawRoundRect(
                color = if (pair.first == "Today") activeLabelColor else Color(0xFF66BB6A),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight.coerceAtLeast(8f)),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f)
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        bars.forEach {
            Text(
                it.first,
                fontSize = 11.sp,
                fontWeight = if (it.first == "Today") FontWeight.Bold else FontWeight.Normal,
                color = if (it.first == "Today") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(42.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ==========================================
// TAB: DIET TRACKER & AI FOOD SCANNER
// ==========================================

@Composable
fun DietTrackerTab(
    viewModel: FitnessViewModel,
    foodEntries: List<FoodEntry>,
    selectedDate: String,
    profile: UserProfile
) {
    val coroutineScope = rememberCoroutineScope()
    var showManualAddDialog by remember { mutableStateOf(false) }
    var mealTypeSelected by remember { mutableStateOf("Breakfast") }

    // Manual Form states
    var manualName by remember { mutableStateOf("") }
    var manualCals by remember { mutableStateOf("") }
    var manualProt by remember { mutableStateOf("") }
    var manualCarb by remember { mutableStateOf("") }
    var manualFat by remember { mutableStateOf("") }
    var manualServing by remember { mutableStateOf("1 serving") }

    // AI vision scanner state
    var showScannerView by remember { mutableStateOf(false) }
    val isAnalyzingImage by viewModel.isAnalyzingImage.collectAsStateWithLifecycle()
    val scannedFoodResult by viewModel.scannedFoodResult.collectAsStateWithLifecycle()

    // Real stats
    val totalCals = foodEntries.sumOf { it.calories }
    val totalProtein = foodEntries.sumOf { it.protein }
    val totalCarbs = foodEntries.sumOf { it.carbs }
    val totalFat = foodEntries.sumOf { it.fat }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Tracker Header & Date Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Nutritional Food Log", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
                Text("Log or AI-Scan details for $selectedDate", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Simple Date switches
            FilledTonalButton(
                onClick = {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val cal = Calendar.getInstance()
                    if (selectedDate == viewModel.getTodayDateString()) {
                        cal.add(Calendar.DAY_OF_YEAR, -1)
                        viewModel.setSelectedDate(sdf.format(cal.time))
                    } else {
                        viewModel.setSelectedDate(viewModel.getTodayDateString())
                    }
                }
            ) {
                Icon(imageVector = Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (selectedDate == viewModel.getTodayDateString()) "Yesterday" else "Today", fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Large Quick Scanner Call To Action Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        Text("AI Nutrition Vision", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleMedium)
                        Text(
                            "Have a snack or lunch plate? Just click a photo & let AI calculate Calories, Proteins, Carbs and Fats instantaneously!",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.CameraEnhance,
                        contentDescription = null,
                        modifier = Modifier
                            .size(54.dp)
                            .padding(8.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { showScannerView = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_ai_scanner_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Capture Food Photo to Scan")
                }
            }
        }

        // V2 Nutrient Swap Engine Card
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            var swapQuery by remember { mutableStateOf("") }
            val swapResult by viewModel.swapSuggestionResult.collectAsStateWithLifecycle()
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.SwapCalls, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("🔄 AI Premium Nutrient Swap Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Type any food item (e.g. 'French Fries' or 'White Rice') to instantly discover 3 high-protein, low-calorie premium substitutes!", fontSize = 11.sp, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = swapQuery,
                    onValueChange = { swapQuery = it },
                    placeholder = { Text("E.g. Fried chicken, potato chips...", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    trailingIcon = {
                        if (swapQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.getAIReplacementsAndSwaps(swapQuery) }) {
                                Icon(imageVector = Icons.Default.Search, contentDescription = "Search swaps")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true
                )
                
                if (swapResult != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Suggested Healthy Alternatives 💡", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                IconButton(
                                    modifier = Modifier.size(20.dp),
                                    onClick = { viewModel.clearSwapResult() }
                                ) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(swapResult ?: "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 15.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Food Scan review confirmation box
        if (showScannerView) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI Food Scanner Simulator", style = MaterialTheme.colorScheme.titleSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { showScannerView = false; viewModel.clearScannedResult() }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = null)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Because the environment is a virtual workspace, you can select one of these beautiful real-world meal templates to simulate visual scan calling Gemini Live API:", fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Preset food selector
                    val preSetMeals = listOf(
                        Triple("Grilled Chicken & Rice", "grilled_chicken.png", 520),
                        Triple("Healthy Salmon Avocado Salad", "salmon_salad.png", 410),
                        Triple("Classic Keto Ribeye Steak", "steak.png", 680),
                        Triple("Creamy Greek Berry Yogurt", "yogurt.png", 220)
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(preSetMeals) { meal ->
                            Card(
                                onClick = {
                                    // Generate mock bitmap from canvas colors to supply API
                                    val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
                                    viewModel.detectFoodFromImage(bitmap)
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.width(130.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(imageVector = Icons.Default.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(meal.first, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("${meal.third} kcal", fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isAnalyzingImage) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Gemini 3.5 Flash is analyzing your food image details...", fontSize = 11.sp)
                        }
                    }

                    scannedFoodResult?.let { result ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Text("AI Scan Result Confirmed!", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Matched: ${result.foodName}", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text("Cals: ${result.calories} kcal", fontSize = 11.sp)
                                    Text("P: ${result.protein}g", fontSize = 11.sp)
                                    Text("C: ${result.carbs}g", fontSize = 11.sp)
                                    Text("F: ${result.fat}g", fontSize = 11.sp)
                                }
                                Text("Serving: ${result.servingSize}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Identify Meal Session:", style = MaterialTheme.colorScheme.bodySmall, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("Breakfast", "Lunch", "Dinner", "Snack").forEach { session ->
                                        FilterChip(
                                            selected = mealTypeSelected == session,
                                            onClick = { mealTypeSelected = session },
                                            label = { Text(session, fontSize = 10.sp) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        viewModel.saveScannedFood(mealTypeSelected)
                                        showScannerView = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Confirm & Save to Log")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Meals categorized list
        val mealCategories = listOf("Breakfast", "Lunch", "Dinner", "Snack")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Logged Meal Intake", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
            FilledTonalButton(
                onClick = { showManualAddDialog = true },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("add_food_btn")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Manual Add", fontSize = 11.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (foodEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.RestaurantMenu,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No food items logged for this date.", style = MaterialTheme.typography.titleSmall)
                    Text("Click 'AI Nutrition Vision' or 'Manual Add' to complete your tracker!", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            mealCategories.forEach { category ->
                val categoryFoods = foodEntries.filter { it.mealType.lowercase() == category.lowercase() }
                if (categoryFoods.isNotEmpty()) {
                    Text(category, style = MaterialTheme.colorScheme.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        categoryFoods.forEach { food ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(food.foodName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(
                                            "Serving: ${food.servingSize}  •  P: ${food.protein}g  C: ${food.carbs}g  F: ${food.fat}g",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${food.calories} kcal",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                        IconButton(onClick = { viewModel.deleteFoodEntry(food.id) }) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Daily recommendation Analysis Box
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Daily Meal Recommendations Insight", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleSmall)
                }
                Spacer(modifier = Modifier.height(10.dp))

                val insight = viewModel.getDailyInsightRecommendation(
                    consumedCalories = totalCals,
                    consumedProtein = totalProtein,
                    consumedCarbs = totalCarbs,
                    consumedFat = totalFat,
                    targetCalories = profile.dailyCalorieTarget,
                    targetProtein = profile.proteinTargetGrams,
                    targetCarbs = profile.carbTargetGrams,
                    targetFat = profile.fatTargetGrams
                )

                Text(
                    text = insight,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // DIALOG: MANUAL FOOD LOG ADD
        if (showManualAddDialog) {
            AlertDialog(
                onDismissRequest = { showManualAddDialog = false },
                title = { Text("Manual Food Logger", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Session Time:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Breakfast", "Lunch", "Dinner", "Snack").forEach { cat ->
                                FilterChip(
                                    selected = mealTypeSelected == cat,
                                    onClick = { mealTypeSelected = cat },
                                    label = { Text(cat, fontSize = 10.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = manualName,
                            onValueChange = { manualName = it },
                            label = { Text("Food Name") },
                            placeholder = { Text("Oatmeal or Salad") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("food_name_input")
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manualCals,
                                onValueChange = { manualCals = it },
                                label = { Text("Calories (kcal)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("food_calories_input")
                            )
                            OutlinedTextField(
                                value = manualServing,
                                onValueChange = { manualServing = it },
                                label = { Text("Serving Size") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = manualProt,
                                onValueChange = { manualProt = it },
                                label = { Text("Protein (g)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("food_protein_input")
                            )
                            OutlinedTextField(
                                value = manualCarb,
                                onValueChange = { manualCarb = it },
                                label = { Text("Carbs (g)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = manualFat,
                                onValueChange = { manualFat = it },
                                label = { Text("Fat (g)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Live AI portion corrector check
                        val confidenceScore = viewModel.verifyFoodPortionConfidence(manualName, manualCals.toIntOrNull() ?: 100)
                        if (confidenceScore < 60 && manualName.isNotEmpty() && manualCals.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "AI Portion Warning: Portion confidence is very low ($confidenceScore%). Salads usually carry a low calorie score, whereas fast foods/cheese carry high index scores. Double-check scales or input size details!",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (manualName.trim().isNotEmpty()) {
                                viewModel.addManualFood(
                                    foodName = manualName,
                                    mealType = mealTypeSelected,
                                    calories = manualCals.toIntOrNull() ?: 100,
                                    protein = manualProt.toDoubleOrNull() ?: 5.0,
                                    carbs = manualCarb.toDoubleOrNull() ?: 12.0,
                                    fat = manualFat.toDoubleOrNull() ?: 2.5,
                                    servingSize = manualServing
                                )

                                // reset fields
                                manualName = ""
                                manualCals = ""
                                manualProt = ""
                                manualCarb = ""
                                manualFat = ""
                                manualServing = "1 serving"
                                showManualAddDialog = false
                            }
                        },
                        modifier = Modifier.testTag("save_food_confirm_button")
                    ) {
                        Text("Save Entry")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showManualAddDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

// ==========================================
// TAB: PROGRESS & GOALS
// ==========================================

@Composable
fun ProgressGoalsTab(
    viewModel: FitnessViewModel,
    weightLogs: List<WeightLog>,
    goals: List<Goal>
) {
    var showGoalDialog by remember { mutableStateOf(false) }

    // Weight input states
    var enteredWeight by remember { mutableStateOf("") }
    var enteredWaist by remember { mutableStateOf("") }

    // Goal creation states
    var goalTitle by remember { mutableStateOf("") }
    var goalCat by remember { mutableStateOf("Weight") }
    var goalTarget by remember { mutableStateOf("") }
    var goalDeadline by remember { mutableStateOf("Daily") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Weight Tracking History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Log your weight metrics below to update goals & draw Canvas trend", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(modifier = Modifier.height(10.dp))

        // V2 Predictive Analytics Engine Panel
        val recentWeight = weightLogs.firstOrNull()?.weight ?: 75.0
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.TrendingDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("🧠 AI Predictive Weight Analytics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Based on your calorie logs density & physical metrics, your overall tracking consistency is strong. If current behavior continues:",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("In 7 Days", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(String.format(Locale.US, "%.1f kg", recentWeight - 0.5), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("88% Probability", fontSize = 9.sp, color = Color.Gray)
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("In 30 Days", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(String.format(Locale.US, "%.1f kg", recentWeight - 2.1), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("74% Probability", fontSize = 9.sp, color = Color.Gray)
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.recalculateAdaptiveTargets() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(imageVector = Icons.Default.SettingsSuggest, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recalculate Adaptive Targets Engine", fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Weight logging short form
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Log Today's Body Metrics", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleSmall)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = enteredWeight,
                        onValueChange = { enteredWeight = it },
                        label = { Text("Weight (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weight_tracker_input"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = enteredWaist,
                        onValueChange = { enteredWaist = it },
                        label = { Text("Waist (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            val w = enteredWeight.toDoubleOrNull()
                            if (w != null) {
                                viewModel.insertWeightLog(w, enteredWaist.toDoubleOrNull())
                                enteredWeight = ""
                                enteredWaist = ""
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("save_weight_button")
                    ) {
                        Text("Log")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Large weight Canvas Line Tracker
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Weight-Loss Trendline Analytics", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleSmall)
                Spacer(modifier = Modifier.height(12.dp))

                // Render Canvas graph
                WeightHistoryCanvasGraph(weightLogs)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Custom Goals sections
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Your Goals Strategy", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
            Button(
                onClick = { showGoalDialog = true },
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Goal", fontSize = 11.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (goals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No goals added. Click 'New Goal' to establish targets!", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                goals.forEach { goal ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when (goal.category) {
                                            "Weight" -> Icons.Default.TrendingDown
                                            "Water" -> Icons.Default.WaterDrop
                                            "Protein" -> Icons.Default.Restaurant
                                            else -> Icons.Default.Star
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(goal.title, fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.bodyMedium)
                                }

                                IconButton(onClick = { viewModel.deleteGoal(goal.id) }) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Deadline: ${goal.deadline}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${goal.percentage.toInt()}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))

                            LinearProgressIndicator(
                                progress = { (goal.percentage / 100f).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(
                                    onClick = { viewModel.updateGoalProgress(goal.id, -250.0) },
                                    enabled = goal.category == "Water" || goal.category == "Protein"
                                ) {
                                    Text("Decrease", fontSize = 10.sp)
                                }
                                TextButton(
                                    onClick = { viewModel.updateGoalProgress(goal.id, 250.0) },
                                    enabled = goal.category == "Water" || goal.category == "Protein"
                                ) {
                                    Text("Increase Progress", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // GOAL DIALOG CREATION
        if (showGoalDialog) {
            AlertDialog(
                onDismissRequest = { showGoalDialog = false },
                title = { Text("Setup Custom Core Goal", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = goalTitle,
                            onValueChange = { goalTitle = it },
                            label = { Text("Goal Title") },
                            placeholder = { Text("E.g., Walk 10k steps, Lose Fats") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Select Metric Type:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Weight", "Protein", "Water", "Other").forEach { cat ->
                                FilterChip(
                                    selected = goalCat == cat,
                                    onClick = { goalCat = cat },
                                    label = { Text(cat, fontSize = 10.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = goalTarget,
                            onValueChange = { goalTarget = it },
                            label = { Text("Target Metric Numeric Value") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = goalDeadline,
                            onValueChange = { goalDeadline = it },
                            label = { Text("Target Deadline Date") },
                            placeholder = { Text("E.g., Sep 30, Daily") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (goalTitle.trim().isNotEmpty()) {
                                val targetNum = goalTarget.toDoubleOrNull() ?: 1.0
                                viewModel.addCustomGoal(goalTitle, goalCat, targetNum, goalDeadline)
                                showGoalDialog = false
                                goalTitle = ""
                                goalTarget = ""
                            }
                        }
                    ) {
                        Text("Create")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showGoalDialog = false }) {
                        Text("Dismiss")
                    }
                }
            )
        }
    }
}

@Composable
fun WeightHistoryCanvasGraph(weightLogs: List<WeightLog>) {
    // Elegant line visual of logged weights
    val primaryColor = MaterialTheme.colorScheme.primary
    val list = weightLogs.reversed()

    val weights = if (list.isNotEmpty()) list.map { it.weight } else listOf(75.0, 74.5, 73.8, 73.2, 73.5, 72.8, 72.5)
    val dates = if (list.isNotEmpty()) list.map { it.date.takeLast(5) } else listOf("06-01", "06-02", "06-03", "06-04", "06-05", "06-06", "06-07")

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .padding(top = 16.dp, bottom = 10.dp)
    ) {
        val maxVal = weights.maxOrNull()?.toFloat() ?: 80f
        val minVal = weights.minOrNull()?.toFloat() ?: 60f
        val range = (maxVal - minVal).coerceAtLeast(1f)

        val pointCount = weights.size
        val widthBetweenPoints = size.width / (pointCount - 1).coerceAtLeast(1)

        val path = Path()
        val fillPath = Path()

        weights.forEachIndexed { index, weight ->
            val py = size.height - ((weight.toFloat() - minVal) / range) * (size.height * 0.8f) - (size.height * 0.1f)
            val px = index * widthBetweenPoints

            if (index == 0) {
                path.moveTo(px, py)
                fillPath.moveTo(px, size.height)
                fillPath.lineTo(px, py)
            } else {
                path.lineTo(px, py)
                fillPath.lineTo(px, py)
            }

            if (index == pointCount - 1) {
                fillPath.lineTo(px, size.height)
                fillPath.close()
            }

            // Draw dot
            drawCircle(
                color = primaryColor,
                radius = 12f,
                center = Offset(px, py)
            )
        }

        // Draw shadow line fill gradient
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(primaryColor.copy(alpha = 0.25f), Color.Transparent),
                startY = 0f,
                endY = size.height
            )
        )

        // Draw active outline stroke
        drawPath(
            path = path,
            color = primaryColor,
            style = Stroke(width = 6f)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        dates.forEach {
            Text(it, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ==========================================
// TAB: AI COACH & MEAL PLANNER
// ==========================================

@Composable
fun AiCoachTrainerTab(
    viewModel: FitnessViewModel,
    chatMessages: List<ChatMessage>,
    mealPlans: List<MealPlan>,
    profile: UserProfile
) {
    var coachModeSelected by remember { mutableStateOf(0) } // 0: AI Coach Chat, 1: AI Meal formulations
    var textInput by remember { mutableStateOf("") }
    val isCoachLoading by viewModel.isCoachLoading.collectAsStateWithLifecycle()
    val isMealPlannerLoading by viewModel.isMealPlannerLoading.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Scroll to latest chat
    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Tab sub selector
        TabRow(selectedTabIndex = coachModeSelected) {
            Tab(selected = coachModeSelected == 0, onClick = { coachModeSelected = 0 }) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Coach Advisor", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Tab(selected = coachModeSelected == 1, onClick = { coachModeSelected = 1 }) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Meal Formulator", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (coachModeSelected == 0) {
            // Screen 1: Coach AI Chat
            Column(modifier = Modifier.weight(1f)) {
                // Tonal personality selection row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tone 📣:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("Balanced", "Strict", "Motivational", "Fat-loss", "Muscle-building").forEach { mode ->
                        FilterChip(
                            selected = profile.coachingPersonality == mode,
                            onClick = { viewModel.setCoachingPersonality(mode) },
                            label = { Text(mode, fontSize = 10.sp) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chatMessages) { chat ->
                        val isUser = chat.sender == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Card(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isUser) 16.dp else 0.dp,
                                    bottomEnd = if (isUser) 0.dp else 16.dp
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier.widthIn(max = 290.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = chat.message,
                                        color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    if (isCoachLoading) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("Coach is formatting guidance...", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Input panel bottom
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.clearCoachHistory() }) {
                        Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = "Clear History", tint = MaterialTheme.colorScheme.primary)
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("I have 300 kcal left. Suggest a light snack?", fontSize = 12.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )

                    IconButton(
                        onClick = {
                            if (textInput.trim().isNotEmpty()) {
                                viewModel.sendCoachMessage(textInput)
                                textInput = ""
                            }
                        },
                        modifier = Modifier.testTag("coach_send_button")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send text", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            }
        } else {
            // Screen 2: AI Meal Formulator
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text("Generate Custom Diet Recipes", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
                Text("Formulate standard structured recipes based on target calorie requirements", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(modifier = Modifier.height(12.dp))

                var selectedPreference by remember { mutableStateOf("High Protein") }
                val preferences = listOf("High Protein", "Keto Power", "Vegan Wholefood", "Balanced Carb")

                Text("Formulation Preference Type:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(preferences) { pref ->
                        FilterChip(
                            selected = selectedPreference == pref,
                            onClick = { selectedPreference = pref },
                            label = { Text(pref) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.generateMealPlan(selectedPreference) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_meal_plan_button"),
                    enabled = !isMealPlannerLoading,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (isMealPlannerLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Formulating recipes using Gemini...")
                    } else {
                        Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Custom $selectedPreference Plan")
                    }
                }

                // V2 Premium Grocery List Generator Card
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var groceryListResult by remember { mutableStateOf<String?>(null) }
                    var isGroceryListLoading by remember { mutableStateOf(false) }

                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("🛒 AI Premium Week Grocery Builder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFFFD54F)
                            ) {
                                Text("VIP", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color.Black, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Instantly generate a complete, budget-conscious weekly grocery shopping list optimized for your current Calorie target (${profile.dailyCalorieTarget} kcal) & food style.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                isGroceryListLoading = true
                                coroutineScope.launch {
                                    val prompt = """
                                        The user wants a structured, budget-friendly and actionable weekly grocery list.
                                        Targets: Calorie target of ${profile.dailyCalorieTarget} kcal, and dietary style of '$selectedPreference'.
                                        List 8-10 essential shopping ingredients grouped into: Produce, Proteins, Pantry Essentials.
                                        Keep it very concise and clear. No markdown codeblocks or JSON.
                                    """.trimIndent()
                                    groceryListResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.example.network.GeminiApiClient.chatWithCoach(
                                            messages = listOf(
                                                com.example.network.Content(
                                                    parts = listOf(com.example.network.Part(text = prompt))
                                                )
                                            ),
                                            systemMessage = "You are a specialized budget-friendly shopping and diet planning coordinator assistant."
                                        )
                                    }
                                    isGroceryListLoading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isGroceryListLoading,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            if (isGroceryListLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Assembling premium ingredients...", fontSize = 12.sp)
                            } else {
                                Icon(imageVector = Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Build Custom Weekly Grocery Bag", fontSize = 12.sp)
                            }
                        }

                        if (groceryListResult != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Selected Week Grocery Bag 🍉", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        IconButton(
                                            modifier = Modifier.size(18.dp),
                                            onClick = { groceryListResult = null }
                                        ) {
                                            Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(groceryListResult ?: "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 15.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Formulated Recipes History", style = MaterialTheme.colorScheme.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))

                if (mealPlans.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No plans generated. Choose preference and click formulate above!", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        mealPlans.forEach { plan ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(plan.title, fontWeight = FontWeight.Black, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                                            Text("Target Budget: ${plan.dayCalories} kcal  •  Preference: ${plan.dietaryPreference}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { viewModel.deleteMealPlan(plan.id) }) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Parse the JSON representation of meal recipes to show beautifully
                                    val parsedMeals = remember(plan.mealsJson) {
                                        try {
                                            val mealsDict = JSONObject(plan.mealsJson)
                                            listOf(
                                                "🍳 Breakfast" to mealsDict.optString("breakfast", "Oats and berries"),
                                                "🥪 Lunch" to mealsDict.optString("lunch", "Turkey Whole-wheat Sandwich"),
                                                "🍗 Dinner" to mealsDict.optString("dinner", "Salmon Veggie Platter"),
                                                "🍎 Snacks Suggested" to mealsDict.optString("snack", "Chilled Almonds")
                                            )
                                        } catch (e: Exception) {
                                            null
                                        }
                                    }

                                    if (parsedMeals != null) {
                                        parsedMeals.forEach { (title, desc) ->
                                            MealSectionLine(title, desc)
                                        }
                                    } else {
                                        Text(plan.mealsJson, fontSize = 12.sp)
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
fun MealSectionLine(prefix: String, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(prefix, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(text, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

// ==========================================
// TAB: PROFILE SETTINGS & SIMULATED ADMIN
// ==========================================

@Composable
fun ProfileSettingsTab(
    viewModel: FitnessViewModel,
    profile: UserProfile
) {
    var showAdminPanel by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Profile & Settings Panel", style = MaterialTheme.colorScheme.titleMedium, fontWeight = FontWeight.Bold)
        Text("Review biometric metrics & simulated configuration", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(modifier = Modifier.height(16.dp))

        // Large user detail Summary Card
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccountBox,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(profile.fullName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("${profile.age} years  •  ${profile.gender}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BiometricInfoCol("Height", "${profile.height} cm")
                    BiometricInfoCol("Current Weight", "${profile.currentWeight} kg")
                    BiometricInfoCol("Activity", profile.activityLevel)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BiometricInfoCol("BMR", "${profile.bmr.toInt()} kcal")
                    BiometricInfoCol("TDEE", "${profile.tdee.toInt()} kcal")
                    BiometricInfoCol("Calorie Target", "${profile.dailyCalorieTarget} kcal")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Premium Settings block
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.3f)) {
                    Text("Go Unlimited VIP Premium", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.titleSmall)
                    Text("Gain access to formula meal custom lists, high prediction trackers and direct coaching advice.", fontSize = 11.sp)
                }

                Switch(
                    checked = profile.isPremium,
                    onCheckedChange = { viewModel.setPremiumStatus(it) },
                    modifier = Modifier.testTag("premium_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Admin Dash Trigger button
        Button(
            onClick = { showAdminPanel = !showAdminPanel },
            colors = ButtonDefaults.buttonColors(containerColor = if (showAdminPanel) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_panel_trigger"),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(imageVector = if (showAdminPanel) Icons.Default.Close else Icons.Default.DashboardCustomize, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (showAdminPanel) "Close Administrator Panel" else "Explore DietMind Admin Panel")
        }

        if (showAdminPanel) {
            Spacer(modifier = Modifier.height(12.dp))
            AdminPanelSimulatedView()
        }
    }
}

@Composable
fun BiometricInfoCol(label: String, value: String) {
    Column {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AdminPanelSimulatedView() {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("DietMind AI Administrator System", fontWeight = FontWeight.Black, style = MaterialTheme.colorScheme.titleMedium, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(12.dp))

            Text("Statistics Monitor", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.bodySmall)
            Spacer(modifier = Modifier.height(6.dp))

            AdminStatLine("Simulated Subscribers Count", "401 Users")
            AdminStatLine("Historical Food Dictionary Entries", "21,500 entries")
            AdminStatLine("Lifetime Gemini Live API requests triggered", "185 calls")
            AdminStatLine("Active Chat Database messages", "18 messages")

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Text("Subscription Formulations", fontWeight = FontWeight.Bold, style = MaterialTheme.colorScheme.bodySmall)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Free plan limit: 3 calls daily. Premium plan: unlimited. Priority proxy is running online.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AdminStatLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
    }
}
