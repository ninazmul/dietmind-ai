package com.example.data.repository

import com.example.data.database.AppDatabase
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

class FitnessRepository(private val db: AppDatabase) {

    // Profile
    fun getProfileFlow(): Flow<UserProfile?> = db.userProfileDao().getProfileFlow()
    suspend fun getProfile(): UserProfile? = db.userProfileDao().getProfile()
    suspend fun saveProfile(profile: UserProfile) = db.userProfileDao().insertOrUpdateProfile(profile)

    // Weight Logs
    fun getAllWeightLogsFlow(): Flow<List<WeightLog>> = db.weightLogDao().getAllWeightLogsFlow()
    suspend fun getLatestWeightLog(): WeightLog? = db.weightLogDao().getLatestWeightLog()
    suspend fun insertWeightLog(log: WeightLog) = db.weightLogDao().insertWeightLog(log)
    suspend fun deleteWeightLogById(id: Int) = db.weightLogDao().deleteWeightLogById(id)

    // Food Entries
    fun getAllFoodEntriesFlow(): Flow<List<FoodEntry>> = db.foodEntryDao().getAllFoodEntriesFlow()
    fun getFoodEntriesByDateFlow(date: String): Flow<List<FoodEntry>> = db.foodEntryDao().getFoodEntriesByDateFlow(date)
    suspend fun getFoodEntriesByDate(date: String): List<FoodEntry> = db.foodEntryDao().getFoodEntriesByDate(date)
    suspend fun insertFoodEntry(entry: FoodEntry) = db.foodEntryDao().insertFoodEntry(entry)
    suspend fun deleteFoodEntryById(id: Int) = db.foodEntryDao().deleteFoodEntryById(id)

    // Goals
    fun getAllGoalsFlow(): Flow<List<Goal>> = db.goalDao().getAllGoalsFlow()
    suspend fun insertGoal(goal: Goal) = db.goalDao().insertGoal(goal)
    suspend fun deleteGoalById(id: Int) = db.goalDao().deleteGoalById(id)

    // Chat History
    fun getAllMessagesFlow(): Flow<List<ChatMessage>> = db.chatMessageDao().getAllMessagesFlow()
    suspend fun insertMessage(message: ChatMessage) = db.chatMessageDao().insertMessage(message)
    suspend fun clearChatHistory() = db.chatMessageDao().clearHistory()

    // Meal Plans
    fun getAllMealPlansFlow(): Flow<List<MealPlan>> = db.mealPlanDao().getAllMealPlansFlow()
    suspend fun insertMealPlan(plan: MealPlan) = db.mealPlanDao().insertMealPlan(plan)
    suspend fun deleteMealPlanById(id: Int) = db.mealPlanDao().deleteMealPlanById(id)
}
