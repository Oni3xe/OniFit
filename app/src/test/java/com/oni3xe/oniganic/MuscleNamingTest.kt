package com.oni3xe.oniganic

import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.MuscleNaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleNamingTest {
    @Test fun everyCatalogMuscleHasBothNames() {
        MuscleCatalog.byGroup.values.flatten().forEach { m ->
            assertTrue(m, m in MuscleCatalog.gymNames && m in MuscleCatalog.scientificNames)
        }
    }

    @Test fun gymBroIsPlain() {
        assertEquals("Lats", MuscleCatalog.label("Latissimus dorsi", MuscleNaming.GYM))
        assertEquals("Quads", MuscleCatalog.label("quadriceps", MuscleNaming.GYM))
        assertEquals("Biceps brachii", MuscleCatalog.label("Biceps", MuscleNaming.SCIENTIFIC))
        assertEquals("My custom", MuscleCatalog.label("My custom", MuscleNaming.GYM))
    }

    @Test fun reducedCatalogMergesOldNames() {
        assertEquals(listOf("Biceps", "Triceps", "Forearms"), MuscleCatalog.byGroup[BodyGroup.ARMS])
        assertEquals(listOf("Rectus abdominis", "Obliques"), MuscleCatalog.byGroup[BodyGroup.ABS])
        assertEquals("Forearms", MuscleCatalog.canonical("forearm flexors"))
        assertEquals("Biceps", MuscleCatalog.canonical("Brachialis"))
        assertEquals("Trapezius", MuscleCatalog.canonical("Mid trapezius"))
        assertEquals("Latissimus dorsi", MuscleCatalog.canonical("Teres major"))
        assertEquals("Quadriceps", MuscleCatalog.canonical("Inner quads"))
        assertEquals(listOf("Upper chest", "Mid chest", "Lower chest"), MuscleCatalog.byGroup[BodyGroup.CHEST])
        assertEquals("Mid chest", MuscleCatalog.canonical("Pectoralis minor"))
        assertEquals(listOf("Front deltoid", "Side deltoid", "Rear deltoid"), MuscleCatalog.byGroup[BodyGroup.SHOULDERS])
        assertEquals("Rear deltoid", MuscleCatalog.canonical("rotator cuff"))
        assertEquals("Posterior deltoid", MuscleCatalog.label("Rotator cuff", MuscleNaming.SCIENTIFIC))
        assertEquals("Mid chest", MuscleCatalog.label("pectoralis minor", MuscleNaming.GYM))
        assertEquals(BodyGroup.ABS, MuscleCatalog.groupOf("Serratus anterior"))
        assertEquals("Traps", MuscleCatalog.label("Upper trapezius", MuscleNaming.GYM))
        assertEquals("Quads", MuscleCatalog.label("Outer quads", MuscleNaming.GYM))
        assertTrue(MuscleCatalog.retired.values.all { MuscleCatalog.canonical(it) == it })
        assertTrue(MuscleCatalog.retired.keys.none { MuscleCatalog.byGroup.values.flatten().contains(it) })
    }
}
