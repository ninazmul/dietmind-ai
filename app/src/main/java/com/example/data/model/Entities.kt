package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class UserProfile(
    @PrimaryKey val id: Int = 1, // Singleton profile: there's only one user profile stored offline
    val fullName: String = "",
    val age: Int = 28,
    val gender: String = "Male",
    val height: Double = 175.0, // in cm
    val currentWeight: Double = 75.0, // in kg
    val targetWeight: Double = 70.0, // in kg
    val activityLevel: String = "Moderately Active",
    val fitnessGoal: String = "Weight Loss",
    
    // Calculated Targets
    val bmr: Double = 0.0,
    val tdee: Double = 0.0,
    val dailyCalorieTarget: Int = 2000,
    val proteinTargetGrams: Int = 140,
    val carbTargetGrams: Int = 200,
    val fatTargetGrams: Int = 65,
    val waterTargetMl: Int = 2500,
    val isPremium: Boolean = false,

    // V2 System Specs
    val coachingPersonality: String = "Balanced", // Strict, Balanced, Motivational, Fat-loss, Muscle-building
    val experiencePoints: Int = 120, // Gamification XP
    val dailyWaterMl: Int = 1200, // Water persistency
    val aiMemoryNotes: String = "Prefs: Prefers regional food, tends to skip dinner when busy. Goal: Body Recomp.",
    val loggingConfidenceScore: Int = 85, // Adjusts depending on user adherence
    val habitStreakDays: Int = 3 // Bullet habit streak
)

@Entity(tableName = "weight_logs")
data class WeightLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String, // YYYY-MM-DD
    val weight: Double, // in kg
    val waist: Double? = null, // cm
    val hips: Double? = null,
    val chest: Double? = null,
    val photoPath: String? = null // local URI
)

@Entity(tableName = "food_entries")
data class FoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String, // YYYY-MM-DD
    val mealType: String, // Breakfast, Lunch, Dinner, Snack
    val foodName: String,
    val calories: Int,
    val protein: Double, // grams
    val carbs: Double, // grams
    val fat: Double, // grams
    val servingSize: String,
    val photoPath: String? = null
)

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String, // "Weight", "Protein", "Water", "Steps", "Calories"
    val targetValue: Double,
    val currentValue: Double,
    val deadline: String, // e.g. "2026-09-30" or descriptive
    val isCompleted: Boolean = false,
    val percentage: Double = 0.0
)

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sender: String, // "user" or "ai"
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "meal_plans")
data class MealPlan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val dietaryPreference: String, // "Standard", "Keto", "Vegan", "High Protein", etc.
    val dayCalories: Int,
    val mealsJson: String, // Stores serialized or structured meal info (breakfast, lunch, dinner, snack)
    val createdTimestamp: Long = System.currentTimeMillis()
)
