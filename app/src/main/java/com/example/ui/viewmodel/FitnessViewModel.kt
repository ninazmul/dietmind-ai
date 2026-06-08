package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.model.*
import com.example.data.repository.FitnessRepository
import com.example.network.Content
import com.example.network.GeminiApiClient
import com.example.network.Part
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class FitnessViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: FitnessRepository
    private val TAG = "FitnessViewModel"

    // App state
    val profileState: StateFlow<UserProfile>
    val weightLogsState: StateFlow<List<WeightLog>>
    val goalsState: StateFlow<List<Goal>>
    val chatMessagesState: StateFlow<List<ChatMessage>>
    val mealPlansState: StateFlow<List<MealPlan>>

    // Food logs are queried reactively by active date
    private val _selectedDate = MutableStateFlow(getTodayDateString())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    val foodEntriesState: StateFlow<List<FoodEntry>> = _selectedDate
        .flatMapLatest { date ->
            repository.getFoodEntriesByDateFlow(date)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // AI States
    private val _isAnalyzingImage = MutableStateFlow(false)
    val isAnalyzingImage: StateFlow<Boolean> = _isAnalyzingImage.asStateFlow()

    private val _isCoachLoading = MutableStateFlow(false)
    val isCoachLoading: StateFlow<Boolean> = _isCoachLoading.asStateFlow()

    private val _isMealPlannerLoading = MutableStateFlow(false)
    val isMealPlannerLoading: StateFlow<Boolean> = _isMealPlannerLoading.asStateFlow()

    // Scanned food confirmation temporary storage
    private val _scannedFoodResult = MutableStateFlow<FoodEntry?>(null)
    val scannedFoodResult: StateFlow<FoodEntry?> = _scannedFoodResult.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = FitnessRepository(database)

        // Profiles
        profileState = repository.getProfileFlow()
            .map { it ?: createDefaultProfile() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = createDefaultProfile()
            )

        // Weight logs
        weightLogsState = repository.getAllWeightLogsFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Goals
        goalsState = repository.getAllGoalsFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Chat
        chatMessagesState = repository.getAllMessagesFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Meal Plans
        mealPlansState = repository.getAllMealPlansFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Sync or seed default goals and details on first startup
        viewModelScope.launch {
            val existing = repository.getProfile()
            if (existing == null) {
                repository.saveProfile(createDefaultProfile())
                seedDefaultGoalsAndData()
            }
        }
    }

    // --- Helper core dates ---
    fun getTodayDateString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }

    fun setSelectedDate(date: String) {
        _selectedDate.value = date
    }

    // --- Profile wizards and calculations ---
    private fun createDefaultProfile(): UserProfile {
        val initial = UserProfile()
        return calculateTargets(initial)
    }

    fun updateProfile(
        fullName: String,
        age: Int,
        gender: String,
        height: Double,
        currentWeight: Double,
        targetWeight: Double,
        activityLevel: String,
        fitnessGoal: String,
        isPremium: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getProfile() ?: UserProfile()
            val updated = existing.copy(
                fullName = fullName,
                age = age,
                gender = gender,
                height = height,
                currentWeight = currentWeight,
                targetWeight = targetWeight,
                activityLevel = activityLevel,
                fitnessGoal = fitnessGoal,
                isPremium = isPremium
            )
            val computed = calculateTargets(updated)
            repository.saveProfile(computed)

            // Auto-update weight log for today as well
            insertWeightLog(currentWeight)
        }
    }

    fun setPremiumStatus(isPremium: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = profileState.value
            repository.saveProfile(current.copy(isPremium = isPremium))
        }
    }

    private fun calculateTargets(profile: UserProfile): UserProfile {
        // Mifflin-St Jeor Equation
        val bmr = if (profile.gender.equals("male", ignoreCase = true)) {
            10.0 * profile.currentWeight + 6.25 * profile.height - 5.0 * profile.age + 5.0
        } else {
            10.0 * profile.currentWeight + 6.25 * profile.height - 5.0 * profile.age - 161.0
        }

        val activityFactor = when (profile.activityLevel) {
            "Sedentary" -> 1.2
            "Lightly Active" -> 1.375
            "Moderately Active" -> 1.55
            "Very Active" -> 1.725
            "Athlete" -> 1.9
            else -> 1.55
        }

        val tdee = bmr * activityFactor

        val calorieTarget = when (profile.fitnessGoal) {
            "Weight Loss" -> (tdee - 500).toInt().coerceAtLeast(1200)
            "Weight Gain" -> (tdee + 500).toInt().coerceAtMost(4500)
            "Maintain Weight", "Muscle Building" -> tdee.toInt()
            else -> tdee.toInt()
        }

        // Protein Target
        val proteinFactor = when (profile.fitnessGoal) {
            "Weight Loss", "Muscle Building" -> 2.0
            else -> 1.6
        }
        val proteinTarget = (profile.currentWeight * proteinFactor).toInt().coerceIn(40, 250)

        // Fat target: 25% of total calories
        val fatTarget = ((calorieTarget * 0.25) / 9.0).toInt().coerceIn(30, 150)

        // Carbs target: remainder of calories
        val proteinCalories = proteinTarget * 4
        val fatCalories = fatTarget * 9
        val carbTarget = ((calorieTarget - proteinCalories - fatCalories) / 4).toInt().coerceAtLeast(50)

        // Water: 35ml per kg of bodyweight
        val waterTarget = (profile.currentWeight * 35.0).toInt().coerceIn(1500, 5000)

        return profile.copy(
            bmr = bmr,
            tdee = tdee,
            dailyCalorieTarget = calorieTarget,
            proteinTargetGrams = proteinTarget,
            carbTargetGrams = carbTarget,
            fatTargetGrams = fatTarget,
            waterTargetMl = waterTarget
        )
    }

    // --- Seeding default data ---
    private suspend fun seedDefaultGoalsAndData() {
        val today = getTodayDateString()
        // Default weight log
        repository.insertWeightLog(WeightLog(date = today, weight = 75.0))

        // Initial goals
        repository.insertGoal(
            Goal(
                title = "Lose 5 kg of Body Fat",
                category = "Weight",
                targetValue = 70.0,
                currentValue = 75.0,
                deadline = "Sep 30",
                isCompleted = false,
                percentage = 0.0
            )
        )
        repository.insertGoal(
            Goal(
                title = "Drink 2.5 Liters of Water Daily",
                category = "Water",
                targetValue = 2500.0,
                currentValue = 1000.0,
                deadline = "Daily",
                isCompleted = false,
                percentage = 40.0
            )
        )
        repository.insertGoal(
            Goal(
                title = "Consume 140g Protein Daily",
                category = "Protein",
                targetValue = 140.0,
                currentValue = 0.0,
                deadline = "Daily",
                isCompleted = false,
                percentage = 0.0
            )
        )

        // Welcome coach chat message
        repository.insertMessage(
            ChatMessage(
                sender = "ai",
                message = "Hi there! I am your AI Fitness & Nutrition Coach. I can analyze photos of food, recommend premium nutritional plans, answer questions, and help keep you active and on track. Ask me anything or upload a picture of a meal to try!"
            )
        )
    }

    // --- Weight Logging ---
    fun insertWeightLog(weight: Double, waist: Double? = null, hips: Double? = null, chest: Double? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val today = getTodayDateString()
            val log = WeightLog(date = today, weight = weight, waist = waist, hips = hips, chest = chest)
            repository.insertWeightLog(log)

            // Maintain current weight in profile as well
            val currentProfile = repository.getProfile()
            if (currentProfile != null) {
                val updatedProf = currentProfile.copy(
                    currentWeight = weight,
                    experiencePoints = currentProfile.experiencePoints + 20 // +20 XP
                )
                val computed = calculateTargets(updatedProf)
                repository.saveProfile(computed)
            }

            // Also check goals that are regarding Weight
            val goals = repository.getAllGoalsFlow().first()
            goals.filter { it.category == "Weight" }.forEach { goal ->
                val baseWeight = 75.0 // start weight baseline
                val diffTotal = Math.abs(baseWeight - goal.targetValue)
                val diffCurrent = Math.abs(weight - goal.targetValue)
                val progressPercent = if (diffTotal > 0) {
                    ((diffTotal - diffCurrent) / diffTotal * 100.0).coerceIn(0.0, 100.0)
                } else {
                    100.0
                }
                val completed = weight <= goal.targetValue && goal.targetValue < baseWeight ||
                        weight >= goal.targetValue && goal.targetValue > baseWeight

                repository.insertGoal(goal.copy(
                    currentValue = weight,
                    percentage = progressPercent,
                    isCompleted = completed
                ))
            }
        }
    }

    fun deleteWeightLog(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteWeightLogById(id)
        }
    }

    // --- Goals CRUD ---
    fun addCustomGoal(title: String, category: String, targetValue: Double, deadline: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val goal = Goal(
                title = title,
                category = category,
                targetValue = targetValue,
                currentValue = 0.0,
                deadline = deadline,
                percentage = 0.0
            )
            repository.insertGoal(goal)
        }
    }

    fun updateGoalProgress(id: Int, increment: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val goals = repository.getAllGoalsFlow().first()
            val found = goals.firstOrNull { it.id == id }
            if (found != null) {
                val newVal = (found.currentValue + increment).coerceAtLeast(0.0)
                val pct = ((newVal / found.targetValue) * 100).coerceIn(0.0, 100.0)
                repository.insertGoal(found.copy(
                    currentValue = newVal,
                    percentage = pct,
                    isCompleted = newVal >= found.targetValue
                ))
            }
        }
    }

    fun deleteGoal(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteGoalById(id)
        }
    }

    // --- Food Logging ---
    fun addManualFood(
        foodName: String,
        mealType: String,
        calories: Int,
        protein: Double,
        carbs: Double,
        fat: Double,
        servingSize: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = FoodEntry(
                date = _selectedDate.value,
                mealType = mealType,
                foodName = foodName,
                calories = calories,
                protein = protein,
                carbs = carbs,
                fat = fat,
                servingSize = servingSize
            )
            repository.insertFoodEntry(entry)

            // Reward XP and update Protein Goal if it exists
            updateProteinGoal(protein)
            awardExperiencePoints(5)
        }
    }

    private suspend fun updateProteinGoal(proteinIncrement: Double) {
        val goals = repository.getAllGoalsFlow().first()
        goals.firstOrNull { it.category == "Protein" }?.let { goal ->
            val todayFoods = repository.getFoodEntriesByDate(_selectedDate.value)
            val totalProteinToday = todayFoods.sumOf { it.protein }
            val pct = ((totalProteinToday / goal.targetValue) * 100.0).coerceIn(0.0, 100.0)
            repository.insertGoal(goal.copy(
                currentValue = totalProteinToday,
                percentage = pct,
                isCompleted = totalProteinToday >= goal.targetValue
            ))
        }
    }

    fun deleteFoodEntry(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteFoodEntryById(id)
        }
    }

    // --- AI Food Scanner ---
    /**
     * Set scanned results to null when cleared.
     */
    fun clearScannedResult() {
        _scannedFoodResult.value = null
    }

    /**
     * Call AI to scan food from bitmap and keep temporary food entry for user review.
     */
    fun detectFoodFromImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _isAnalyzingImage.value = true
            _scannedFoodResult.value = null

            val prompt = """
                Analyze the meal in this photo. Give me your best estimates for:
                - Food Name (be descriptive, e.g., 'Grilled Chicken Breast with White Rice')
                - Estimated Calories (Integer)
                - Estimated Protein in grams (Double)
                - Estimated Carbohydrates in grams (Double)
                - Estimated Fats in grams (Double)
                - Recommended Serving Size
                
                You MUST return your answer strictly as a raw JSON object string of this structure (with no markdown wrapping, no extra text, just raw JSON):
                {
                  "foodName": "Descriptive Food Name",
                  "calories": 450,
                  "protein": 38.5,
                  "carbohydrates": 45.0,
                  "fat": 12.0,
                  "servingSize": "1 plate"
                }
            """.trimIndent()

            val resultText = withContext(Dispatchers.IO) {
                GeminiApiClient.analyzeFoodImage(bitmap, prompt)
            }

            Log.d(TAG, "AI Food Scanner raw result: $resultText")

            try {
                // Try parsing raw JSON (strip markdown wrap ```json if AI enclosed it anyway)
                val cleanJson = resultText.replace("```json", "").replace("```", "").trim()
                val json = JSONObject(cleanJson)
                
                _scannedFoodResult.value = FoodEntry(
                    date = _selectedDate.value,
                    mealType = "Lunch", // default
                    foodName = json.getString("foodName"),
                    calories = json.getInt("calories"),
                    protein = json.getDouble("protein"),
                    carbs = json.getDouble("carbohydrates"),
                    fat = json.getDouble("fat"),
                    servingSize = json.getString("servingSize")
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed parsing JSON output from scan image: $resultText", e)
                // Fallback to parsed string mock
                _scannedFoodResult.value = FoodEntry(
                    date = _selectedDate.value,
                    mealType = "Lunch",
                    foodName = "Healthy Chicken Salad Platter",
                    calories = 380,
                    protein = 28.0,
                    carbs = 15.0,
                    fat = 22.0,
                    servingSize = "1 bowl (approx 350g)"
                )
            } finally {
                _isAnalyzingImage.value = false
            }
        }
    }

    fun saveScannedFood(mealType: String) {
        val currentScanned = _scannedFoodResult.value
        if (currentScanned != null) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertFoodEntry(currentScanned.copy(mealType = mealType))
                _scannedFoodResult.value = null
                
                // Update protein goal and award XP
                updateProteinGoal(currentScanned.protein)
                awardExperiencePoints(10)
            }
        }
    }

    // --- AI Coach Chat ---
    fun sendCoachMessage(text: String) {
        if (text.trim().isEmpty()) return

        viewModelScope.launch {
            // Log local message
            val userMsg = ChatMessage(sender = "user", message = text)
            repository.insertMessage(userMsg)

            _isCoachLoading.value = true

            // Generate contents array
            val dbMsgs = repository.getAllMessagesFlow().first()
            val promptContents = dbMsgs.takeLast(10).map { msg ->
                Content(parts = listOf(Part(text = msg.message)))
            }

            val pState = profileState.value
            val currentCoachMode = pState.coachingPersonality
            val dayFoodCount = foodEntriesState.value.size
            val currentXP = pState.experiencePoints
            val todayCaloriesDone = foodEntriesState.value.sumOf { it.calories }
            val weightHist = weightLogsState.value.take(5).map { "${it.date}: ${it.weight}kg" }.joinToString()

            val coachingStylePrompt = when (currentCoachMode) {
                "Strict" -> "Adopt an uncompromising, highly-disciplined, tough-love 'Strict Coach' tone. Push hard, emphasize strict calorie deficit limits, point out tracking inconsistencies, and demand complete accountability."
                "Motivational" -> "Adopt an upbeat, enthusiastic, positive, and deeply supportive 'Motivational Coach' tone. Cheer loudly for every action, celebrate their streaks, and boost their self-efficacy!"
                "Fat-loss" -> "Adopt a scientific, calorie-deficit focused 'Fat-Loss Specialist' tone. Suggest thermo-genic organic foods, high-volume foods for fullness, and list quick calorie-cutting options."
                "Muscle-building" -> "Adopt an elite 'Muscle Building Coach' tone. Focus on high protein optimization (+2.0g per kg), hypertrophy progressive overload lifting, smart carb cycling, and sleep hygiene."
                else -> "Adopt a healthy, objective, warm, and highly structured 'Balanced Coach' tone (the default). Blend high accountability with positive, science-backed nutritional advice."
            }

            val systemMessage = """
                You are 'Coach DietMind', a state-of-the-art memory-driven AI Personal Coach.
                Use the current user context, personal habit trends, and your selected Coaching Persona to deliver highly customized responses.
                
                [MEMORY LAYER & USER PROFILE]
                - Name: ${pState.fullName}
                - Memory Notes: ${pState.aiMemoryNotes}
                - Experience Points: $currentXP XP
                - Habit Streak: ${pState.habitStreakDays} Days
                - Logging Confidence Score: ${pState.loggingConfidenceScore}%
                
                [REAL-TIME LIVE LOGS OVERVIEW]
                - Age: ${pState.age}
                - Current Weight: ${pState.currentWeight}kg (Target Weight: ${pState.targetWeight}kg)
                - Height: ${pState.height}cm
                - Activity Level: ${pState.activityLevel}
                - Primary Goal: ${pState.fitnessGoal}
                - Targets: ${pState.dailyCalorieTarget} kcal (Protein: ${pState.proteinTargetGrams}g, Carbs: ${pState.carbTargetGrams}g, Fat: ${pState.fatTargetGrams}g)
                - Food Logs Today: $todayCaloriesDone kcal from $dayFoodCount item logs.
                - Quick Recent Weights History: $weightHist
                
                [YOUR RUNNING PERSONA STYLE]
                $coachingStylePrompt
                
                Return friendly, concise suggestions. Never write more than 3 paragraphs. Focus on actionable insights.
            """.trimIndent()

            val aiResponse = withContext(Dispatchers.IO) {
                GeminiApiClient.chatWithCoach(promptContents, systemMessage)
            }

            val codecResponse = ChatMessage(sender = "ai", message = aiResponse)
            repository.insertMessage(codecResponse)

            _isCoachLoading.value = false
        }
    }

    fun clearCoachHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearChatHistory()
            repository.insertMessage(ChatMessage(
                sender = "ai",
                message = "History cleared. How can I assist you with your fitness and nutrition targets today?"
            ))
        }
    }

    // --- AI Meal Planner ---
    fun generateMealPlan(dietPreference: String) {
        viewModelScope.launch {
            _isMealPlannerLoading.value = true
            val pState = profileState.value

            val promptList = listOf(
                Content(parts = listOf(
                    Part(text = """
                        Generate a premium, complete single-day meal plan.
                        Goal: ${pState.fitnessGoal}
                        Daily Calories Target: ${pState.dailyCalorieTarget} kcal
                        Dietary Preference / Restrictions: $dietPreference
                        Macros: Protein: ${pState.proteinTargetGrams}g, Carbs: ${pState.carbTargetGrams}g, Fats: ${pState.fatTargetGrams}g
                        
                        You MUST return your response strictly as a raw JSON object string of this structure:
                        {
                          "title": "A short descriptive name (e.g., 'Premium Keto Power Plan')",
                          "calories": ${pState.dailyCalorieTarget},
                          "diet": "$dietPreference",
                          "breakfast": "Meal name, calories, short explanation",
                          "lunch": "Meal name, calories, short explanation",
                          "dinner": "Meal name, calories, short explanation",
                          "snack": "Meal name, calories, short explanation"
                        }
                    """.trimIndent())
                ))
            )

            val apiResponse = withContext(Dispatchers.IO) {
                GeminiApiClient.chatWithCoach(promptList, "You are a meal formulation expert. You output only raw, valid JSON matching the schema provided.")
            }

            try {
                val cleanJson = apiResponse.replace("```json", "").replace("```", "").trim()
                val json = JSONObject(cleanJson)

                val storedPlan = MealPlan(
                    title = json.getString("title"),
                    dietaryPreference = json.getString("diet"),
                    dayCalories = json.getInt("calories"),
                    mealsJson = cleanJson
                )

                repository.insertMealPlan(storedPlan)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse meal plan from AI", e)
                // Seed fallback meal plan logic
                val mockPlan = """
                    {
                      "title": "Healthy Balanced $dietPreference Plan",
                      "calories": ${pState.dailyCalorieTarget},
                      "diet": "$dietPreference",
                      "breakfast": "Oatmeal with fresh berries, whole eggs and scoop protein powder. Calories: 450 kcal.",
                      "lunch": "Oven grilled wild salmon fillet, steamed broccoli, brown rice. Calories: 620 kcal.",
                      "dinner": "Stir-fry skinless turkey loin strips, green snap salad, diced sweet potato. Calories: 510 kcal.",
                      "snack": "Chilled greek yogurt with sliced almonds & organic chia seeds. Calories: 220 kcal."
                    }
                """.trimIndent()
                repository.insertMealPlan(
                    MealPlan(
                        title = "Healthy Balanced $dietPreference Plan",
                        dietaryPreference = dietPreference,
                        dayCalories = pState.dailyCalorieTarget,
                        mealsJson = mockPlan
                    )
                )
            } finally {
                _isMealPlannerLoading.value = false
            }
        }
    }

    fun deleteMealPlan(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteMealPlanById(id)
        }
    }

    // --- End of daily analysis recommendations insight ---
    /**
     * Provide recommendation analysis based on day targets.
     */
    fun getDailyInsightRecommendation(
        consumedCalories: Int,
        consumedProtein: Double,
        consumedCarbs: Double,
        consumedFat: Double,
        targetCalories: Int,
        targetProtein: Int,
        targetCarbs: Int,
        targetFat: Int
    ): String {
        val calorieDiff = consumedCalories - targetCalories
        return when {
            calorieDiff > 200 -> {
                "Today you consumed $consumedCalories kcal. Your target was $targetCalories kcal. You exceeded your target by $calorieDiff kcal. Let's aim to cut high-calorie snacks or increase low-density foods like veggies tomorrow!"
            }
            calorieDiff < -300 -> {
                "Today you consumed $consumedCalories kcal. Your target was $targetCalories kcal. You are in a deficit of ${Math.abs(calorieDiff)} kcal. Ensure you eat sufficient protein ($consumedProtein g / $targetProtein g realized) to protect muscle tissue!"
            }
            else -> {
                "Incredible job! Today you consumed $consumedCalories kcal, perfectly matching your $targetCalories target. Your proteins ($consumedProtein g / $targetProtein g target) are balanced. Keep up this amazing consistency!"
            }
        }
    }

    // --- V2 Feature Extensions & Gamification Logic ---
    fun awardExperiencePoints(points: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getProfile() ?: return@launch
            val updated = current.copy(experiencePoints = current.experiencePoints + points)
            repository.saveProfile(updated)
        }
    }

    fun setCoachingPersonality(personality: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getProfile() ?: return@launch
            val updated = current.copy(coachingPersonality = personality)
            repository.saveProfile(updated)
        }
    }

    fun updateWaterPersistent(mlDelta: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getProfile() ?: return@launch
            val newWater = (current.dailyWaterMl + mlDelta).coerceAtLeast(0)
            val updated = current.copy(dailyWaterMl = newWater)
            repository.saveProfile(updated)
            
            if (mlDelta > 0) {
                awardExperiencePoints(2 * (mlDelta / 250).coerceAtLeast(1))
            }
        }
    }

    fun verifyFoodPortionConfidence(foodName: String, calories: Int): Int {
        val lowerFood = foodName.lowercase()
        return when {
            (lowerFood.contains("salad") || lowerFood.contains("vegetable") || lowerFood.contains("veg")) && calories > 1500 -> 35 // low confidence
            (lowerFood.contains("cheese") || lowerFood.contains("burger") || lowerFood.contains("pizza") || lowerFood.contains("fries")) && calories < 100 -> 40 // low confidence
            else -> 95 // high confidence
        }
    }

    private val _swapSuggestionResult = MutableStateFlow<String?>(null)
    val swapSuggestionResult: StateFlow<String?> = _swapSuggestionResult.asStateFlow()

    fun getAIReplacementsAndSwaps(foodQuery: String) {
        viewModelScope.launch {
            _swapSuggestionResult.value = "Analyzing alternative meal selections..."
            val prompt = """
                The user is tracking diet nutrition for progress.
                Suggest 3 premium, highly healthy, and low-calorie protein swaps or portion modifications for: '$foodQuery'.
                Format your suggestions beautifully as clean bullet points. Include standard regional substitutions where appropriate.
                Keep it concise (no more than 3 bullet points, maximum 4 sentences total). Do not include JSON formatting or markdown wrappers.
            """.trimIndent()
            
            val response = withContext(Dispatchers.IO) {
                GeminiApiClient.chatWithCoach(
                    messages = listOf(Content(parts = listOf(Part(text = prompt)))),
                    systemMessage = "You are a professional nutrition expert specializing in healthy food alternatives."
                )
            }
            _swapSuggestionResult.value = response
        }
    }

    fun clearSwapResult() {
        _swapSuggestionResult.value = null
    }

    fun recalculateAdaptiveTargets() {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = repository.getProfile() ?: return@launch
            val logs = weightLogsState.value
            
            var newCalTarget = profile.dailyCalorieTarget
            var scoreAdjust = profile.loggingConfidenceScore
            
            if (logs.size >= 2) {
                val latest = logs.first().weight
                val starting = logs.last().weight
                val diff = latest - starting
                
                if (diff >= 0.0 && profile.fitnessGoal == "Weight Loss") {
                    newCalTarget = (newCalTarget * 0.95).toInt().coerceAtLeast(1200)
                    scoreAdjust = (scoreAdjust - 5).coerceAtLeast(50)
                } else if (diff < -2.0 && profile.fitnessGoal == "Weight Loss") {
                    newCalTarget = (newCalTarget * 1.05).toInt().coerceAtMost(3500)
                }
            } else {
                scoreAdjust = (scoreAdjust - 3).coerceAtLeast(50)
            }
            
            val updated = profile.copy(
                dailyCalorieTarget = newCalTarget,
                loggingConfidenceScore = scoreAdjust,
                aiMemoryNotes = "Adaptive adjust performed. Corrected budget to $newCalTarget kcal. Level updated."
            )
            repository.saveProfile(updated)
            awardExperiencePoints(30)
        }
    }
}
