package com.example.project.chores.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.project.chores.Chore
import com.example.project.chores.ChoreIcon
import com.example.project.people.Person
import com.example.project.ui.theme.ProjectTheme

private val previewPeople = listOf(Person(1, "Асхат"), Person(2, "Данияр"), Person(3, "Нурмек"))

private val initialChores: List<Chore> = listOf(
    Chore(
        id = "trash",
        title = "Вынести мусор",
        participants = listOf("Асхат", "Данияр", "Нурмек"),
        icon = ChoreIcon.Trash,
        repeatDays = 3,
        dueInDays = 1,
    ),
    Chore(
        id = "dishes",
        title = "Помыть посуду",
        participants = listOf("Данияр", "Нурмек", "Асхат"),
        icon = ChoreIcon.Dishes,
        repeatDays = 1,
    ),
)

private val choresAfterTrash: List<Chore> = initialChores.map { chore ->
    if (chore.id == "trash") chore.advance() else chore
}

@Composable
private fun PreviewSurface(content: @Composable () -> Unit) {
    ProjectTheme {
        Surface(content = content)
    }
}

@Preview(name = "List / initial", showBackground = true)
@Composable
private fun ChoreListScreenInitialPreview() {
    PreviewSurface {
        ChoreListScreen(
            chores = initialChores,
            people = previewPeople,
            onOpenChore = {},
            onAdd = {},
            onComplete = {},
            onAddPeople = {},
        )
    }
}

@Preview(name = "List / after completion", showBackground = true)
@Preview(
    name = "List / after completion / dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ChoreListScreenCompletedPreview() {
    PreviewSurface {
        ChoreListScreen(
            chores = choresAfterTrash,
            people = previewPeople,
            onOpenChore = {},
            onAdd = {},
            onComplete = {},
            onAddPeople = {},
        )
    }
}

@Preview(name = "Card / before completion", showBackground = true)
@Composable
private fun ChoreCardInitialPreview() {
    PreviewSurface {
        ChoreCard(
            chore = initialChores.first(),
            onClick = {},
            onComplete = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(name = "Card / after completion", showBackground = true)
@Composable
private fun ChoreCardCompletedPreview() {
    PreviewSurface {
        ChoreCard(
            chore = choresAfterTrash.first(),
            onClick = {},
            onComplete = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(name = "Details / before completion", showBackground = true)
@Composable
private fun ChoreDetailScreenInitialPreview() {
    PreviewSurface {
        ChoreDetailScreen(
            chore = initialChores.first(),
            people = previewPeople,
            onComplete = {},
            onCompleteWithPhoto = {},
            onSkip = {},
            onEdit = {},
            onDelete = {},
        )
    }
}

@Preview(name = "Details / after completion", showBackground = true)
@Preview(name = "Details / large text", showBackground = true, fontScale = 2f)
@Composable
private fun ChoreDetailScreenCompletedPreview() {
    PreviewSurface {
        ChoreDetailScreen(
            chore = choresAfterTrash.first(),
            people = previewPeople,
            onComplete = {},
            onCompleteWithPhoto = {},
            onSkip = {},
            onEdit = {},
            onDelete = {},
        )
    }
}
