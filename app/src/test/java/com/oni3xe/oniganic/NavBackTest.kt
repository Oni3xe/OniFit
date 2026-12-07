package com.oni3xe.oniganic

import com.oni3xe.oniganic.ui.AppData
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.Workout
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.data.WorkoutFull
import com.oni3xe.oniganic.ui.OniUi
import com.oni3xe.oniganic.ui.Screen
import com.oni3xe.oniganic.ui.WorkoutDraft
import com.oni3xe.oniganic.ui.hasUnsavedChanges
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavBackTest {
    private val ex = WorkoutExercise(1, 7, 0, BodyGroup.CHEST.name, "Chest bench press", "Mid chest", null, 4, 8, 70.0)
    private val saved = WorkoutFull(Workout(7, "Push day", 1), listOf(ex))
    private val data = AppData(workouts = listOf(saved))

    @Test fun newDraftIsCleanUntilTyped() {
        assertFalse(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft()), data))
        assertTrue(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(name = "X")), data))
        assertTrue(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(exercises = listOf(ex))), data))
    }

    @Test fun editingASavedWorkoutIsCleanUntilChanged() {
        val same = WorkoutDraft(7, "Push day", listOf(ex))
        assertFalse(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = same), data))
        assertTrue(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = same.copy(name = "Push")), data))
        assertTrue(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = same.copy(exercises = emptyList())), data))
    }

    @Test fun readOnlyScreensNeverAsk() {
        val ui = OniUi(stack = listOf(Screen.Main, Screen.StartList), draft = WorkoutDraft(name = "X", exercises = listOf(ex)))
        assertFalse(hasUnsavedChanges(ui, data))
        assertFalse(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Library)), data))
        assertFalse(hasUnsavedChanges(OniUi(stack = listOf(Screen.Main, Screen.Session)), data))
    }
}
