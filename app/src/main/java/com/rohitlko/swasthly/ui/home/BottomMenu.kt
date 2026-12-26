package com.rohitlko.swasthly.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.components.shrinkWhenPressed


enum class MenuTab(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    Home(R.string.menu_home, R.drawable.ic_home),
    Diary(R.string.menu_diary, R.drawable.ic_habit_read),
    Gym(R.string.menu_gym, R.drawable.ic_gym),
    Progress(R.string.progress_title, R.drawable.ic_chart),
}

/** The four main pages, with the + button in the middle. */
@Composable
fun BottomMenu(selected: MenuTab, isAdding: Boolean, onSelect: (MenuTab) -> Unit, onAdd: () -> Unit) = NavigationBar(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    MenuTab.entries.take(2).forEach { MenuItem(it, it == selected, onSelect) }
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        val turn by animateFloatAsState(
            if (isAdding) 45f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "turn",
        )
        val touches = remember { MutableInteractionSource() }
        FilledIconButton(
            onClick = onAdd,
            modifier = Modifier
                .shrinkWhenPressed(touches, 0.88f)
                .size(56.dp),
            interactionSource = touches,
        ) {
            Icon(
                painterResource(R.drawable.ic_add),
                stringResource(R.string.menu_add),
                Modifier
                    .size(30.dp)
                    .rotate(turn),
            )
        }
    }
    MenuTab.entries.drop(2).forEach { MenuItem(it, it == selected, onSelect) }
}

@Composable
private fun RowScope.MenuItem(tab: MenuTab, isSelected: Boolean, onSelect: (MenuTab) -> Unit) = NavigationBarItem(
    selected = isSelected,
    onClick = { onSelect(tab) },
    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
    label = {
        // Large text still has to fit into a fifth of the page.
        val style = MaterialTheme.typography.labelMedium
        val most = (LocalDensity.current.fontScale / 1.05f).coerceAtLeast(1f)
        Text(stringResource(tab.title), style = style, fontSize = style.fontSize / most, maxLines = 1)
    },
)
