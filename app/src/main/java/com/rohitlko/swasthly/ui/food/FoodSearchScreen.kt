package com.rohitlko.swasthly.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import kotlin.math.roundToInt

@Composable
fun FoodSearchScreen(
    onChoose: (foodKey: String) -> Unit,
    onBack: () -> Unit,
    viewModel: FoodSearchViewModel = hiltViewModel(),
) = FoodSearchContent(viewModel.state, viewModel::onQueryChange, onChoose, onBack)

@Composable
fun FoodSearchContent(
    state: FoodSearchState,
    onQueryChange: (String) -> Unit,
    onChoose: (foodKey: String) -> Unit,
    onBack: () -> Unit,
) {
    FoodPage(scrolls = false) {
        Text(stringResource(R.string.food_add), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = state.query,
            onValueChange = { onQueryChange(it.take(60)) },
            label = { Text(stringResource(R.string.food_search_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        val isSearching = state.query.isNotBlank()
        // New results start at the top, but coming back from a food keeps the place.
        val listState = rememberSaveable(state.results, saver = LazyListState.Saver) { LazyListState() }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (!isSearching && state.recent.isNotEmpty()) {
                item {
                    Text(stringResource(R.string.food_recent), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (isSearching && state.results?.isEmpty() == true) {
                item { Text(stringResource(R.string.food_no_results)) }
            }
            items(if (isSearching) state.results.orEmpty() else state.recent) { food ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onChoose(food.key) }
                        .padding(vertical = 12.dp),
                ) {
                    Text(food.name)
                    Text(
                        text = stringResource(R.string.food_per_100, food.caloriesPer100g.roundToInt()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                HorizontalDivider()
            }
        }
        Text(stringResource(R.string.food_source), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.profile_back))
        }
    }
}
