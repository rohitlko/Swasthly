package com.rohitlko.swasthly.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.food.Dish
import com.rohitlko.swasthly.data.food.MyFoodRepository
import com.rohitlko.swasthly.data.food.SavedMeal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MyFoodState(
    val isLoading: Boolean = true,
    /** Null while loading, or if loading failed. */
    val dishes: List<Dish>? = null,
    /** Null while loading, or if loading failed. */
    val meals: List<SavedMeal>? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MyFoodViewModel @Inject constructor(
    authRepository: AuthRepository,
    myFoodRepository: MyFoodRepository,
) : ViewModel() {

    val state: StateFlow<MyFoodState> = authRepository.user.map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId == null) return@flatMapLatest flowOf(MyFoodState())
            combine(
                myFoodRepository.observeDishes(userId),
                myFoodRepository.observeMeals(userId),
            ) { dishes, meals ->
                MyFoodState(false, dishes, meals?.map { it.withCurrent(dishes.orEmpty()) })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyFoodState())
}
