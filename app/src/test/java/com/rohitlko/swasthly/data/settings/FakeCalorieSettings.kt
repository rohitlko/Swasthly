package com.rohitlko.swasthly.data.settings

import kotlinx.coroutines.flow.MutableStateFlow

class FakeCalorieSettings(addsBurnt: Boolean? = false) : CalorieSettingsRepository {
    val addsBurnt = MutableStateFlow(addsBurnt)
    override fun observeAddsBurnt(userId: String) = addsBurnt
    override suspend fun setAddsBurnt(userId: String, addsBurnt: Boolean): Boolean {
        this.addsBurnt.value = addsBurnt
        return true
    }
}
