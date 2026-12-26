package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.measurement.*
import com.sairansorosie.form.domain.model.*
import kotlin.test.*

class WorkoutDraftTest {
    private val run = WorkoutDraft(" Run ", ActivityType.RUNNING)
    private fun section(id: String, duration: Long? = null, distance: Long? = null) =
        Section(id, 0, " $id ", duration, distance, "Line 1\nLine 2")

    @Test fun minimalAndRequired() {
        assertFalse(WorkoutDraft().errors().valid)
        assertTrue(run.errors().valid)
        assertEquals("Run", run.normalized().title)
        assertEquals(emptyList(), run.normalized().sections)
        assertEquals(
            setOf(ActivityType.RUNNING, ActivityType.WALKING, ActivityType.HIKING,
                ActivityType.CYCLING, ActivityType.SWIMMING, ActivityType.SKATING, ActivityType.HIIT, ActivityType.STRENGTH, ActivityType.OTHER),
            ActivityType.entries.filter { it.supportsDistance }.toSet(),
        )
        ActivityType.entries.forEach { assertTrue(WorkoutDraft("Title", it).errors().valid) }
    }

    @Test fun orderingAndIndependentTotals() {
        val draft = run.putSection(section("a", 600, 1000)).putSection(section("b", 1200, 2000))
        assertEquals(PlannedMeasurements(1800, 3000), draft.automatic())
        assertEquals(PlannedMeasurements(3600, 3000), draft.copy(durationSeconds = 3600).effective())
        assertEquals(PlannedMeasurements(1800, 4000), draft.copy(distanceMillimeters = 4000).effective())
        val moved = draft.moveSection("b", 0)
        assertEquals(listOf("b", "a"), moved.sections.map { it.id })
        assertEquals(listOf(0, 1), moved.sections.map { it.position })
        assertEquals(PlannedMeasurements(1200, 2000), moved.removeSection("a").automatic())
        assertEquals("Line 1\nLine 2", moved.normalized().sections.first().instructions)
        assertEquals(2, moved.putSection(section("b", 60)).sections.size)
    }

    @Test fun changeActivityRequiresConfirmationAndPreservesOtherFields() {
        val draft = run.copy(distanceMillimeters = 1000).putSection(section("a", 60, 500))
        assertTrue(draft.needsDistanceConfirmation(ActivityType.YOGA))
        assertFailsWith<IllegalArgumentException> { draft.changeActivity(ActivityType.YOGA) }
        assertEquals(1000L, draft.changeActivity(ActivityType.SWIMMING).distanceMillimeters)
        val yoga = draft.changeActivity(ActivityType.YOGA, true)
        assertFalse(yoga.hasDistance)
        assertEquals(60L, yoga.sections.single().durationSeconds)
        assertEquals(draft.sections.single().instructions, yoga.sections.single().instructions)
        assertFalse(yoga.changeActivity(ActivityType.RUNNING).hasDistance)
        assertFalse(draft.copy(activity = ActivityType.YOGA).errors().valid)
    }

    @Test fun invalidAndOverflow() {
        assertFalse(run.copy(durationSeconds = 0).errors().valid)
        assertFalse(run.putSection(section("a", -1)).errors().valid)
        assertFalse(run.putSection(section("a", Long.MAX_VALUE)).putSection(section("b", 1)).errors().valid)
        assertNull(run.putSection(section("a", 0)).effective().durationSeconds)
    }

    @Test fun conversions() {
        val imperial = MeasurementSystem.IMPERIAL
        assertEquals(3661L, MeasurementInput.duration("1", "1", "1", true))
        assertNull(MeasurementInput.duration("", "", "", true))
        assertEquals(0L, MeasurementInput.duration("0", "", "", false))
        assertFailsWith<IllegalArgumentException> { MeasurementInput.duration("", "60", "", true) }
        assertFailsWith<IllegalArgumentException> { MeasurementInput.duration("0", "0", "0", true) }
        assertFailsWith<ArithmeticException> { MeasurementInput.duration(Long.MAX_VALUE.toString(), "", "", true) }
        assertEquals(4_828_032L, MeasurementInput.distance("3", ActivityType.RUNNING, imperial, true))
        assertEquals(914_400L, MeasurementInput.distance("1000", ActivityType.SWIMMING, imperial, true))
        assertEquals(914L, MeasurementInput.distance("1", ActivityType.SWIMMING, imperial, true))
        assertEquals(10_000L, MeasurementInput.distance(".01", ActivityType.RUNNING, MeasurementSystem.METRIC, true))
        assertFailsWith<IllegalArgumentException> { MeasurementInput.distance("1.234", ActivityType.RUNNING, imperial, true) }
        assertFailsWith<IllegalArgumentException> { MeasurementInput.distance("-1", ActivityType.RUNNING, imperial, true) }
        assertFailsWith<IllegalArgumentException> { MeasurementInput.distance("NaN", ActivityType.RUNNING, imperial, true) }
        assertFailsWith<IllegalArgumentException> { MeasurementInput.distance("0", ActivityType.RUNNING, imperial, true) }
        assertEquals(0L, MeasurementInput.distance("0", ActivityType.RUNNING, imperial, false))
    }
}
