package com.supikashi.diplom.feature.diagnostics

import androidx.lifecycle.ViewModelStore
import com.supikashi.diplom.feature.diagnostics.domain.CounterRepository
import com.supikashi.diplom.feature.diagnostics.presentation.DiagnosticsError
import com.supikashi.diplom.feature.diagnostics.presentation.DiagnosticsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @BeforeTest
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterTest
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun readsRestoredValueAndObservesFurtherChanges() = viewModelTest {
        val repository = FakeCounterRepository(41)
        val vm = createViewModel(repository)
        assertTrue(vm.uiState.value.isLoading)
        runCurrent()
        assertEquals(41L, vm.uiState.value.savedCount)
        assertTrue(vm.uiState.value.canWrite)
        repository.count.value = 42
        runCurrent()
        assertEquals(42L, vm.uiState.value.savedCount)
    }

    @Test
    fun waitsForPersistenceAndPreventsDuplicateWrites() = viewModelTest {
        val repository = FakeCounterRepository(5).apply { writeDelay = 250 }
        val vm = createViewModel(repository)
        runCurrent()
        vm.increment()
        vm.increment()
        assertTrue(vm.uiState.value.isWriting)
        runCurrent()
        assertEquals(5L, vm.uiState.value.savedCount)
        advanceTimeBy(250)
        runCurrent()
        assertEquals(6L, vm.uiState.value.savedCount)
        assertEquals(1, repository.writes)
        assertFalse(vm.uiState.value.isWriting)
        vm.reset()
        runCurrent()
        assertEquals(0L, vm.uiState.value.savedCount)
    }

    @Test
    fun failedReadCanBeRetried() = viewModelTest {
        val repository = FakeCounterRepository(7).apply { failRead = true }
        val vm = createViewModel(repository)
        runCurrent()
        assertEquals(DiagnosticsError.Read, vm.uiState.value.error)
        assertFalse(vm.uiState.value.canWrite)
        repository.failRead = false
        vm.retry()
        runCurrent()
        assertEquals(7L, vm.uiState.value.savedCount)
        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.canWrite)
    }

    @Test
    fun failedWriteKeepsSavedValueAndAllowsAnotherAttempt() = viewModelTest {
        val repository = FakeCounterRepository(7).apply { failWrite = true }
        val vm = createViewModel(repository)
        runCurrent()
        vm.increment()
        runCurrent()
        assertEquals(7L, vm.uiState.value.savedCount)
        assertEquals(DiagnosticsError.Write, vm.uiState.value.error)
        assertTrue(vm.uiState.value.canWrite)
        repository.failWrite = false
        vm.increment()
        runCurrent()
        assertEquals(8L, vm.uiState.value.savedCount)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun clearingViewModelCancelsTickerObservationAndPendingWrite() = viewModelTest {
        val repository = FakeCounterRepository().apply { writeDelay = 10_000 }
        val vm = createViewModel(repository)
        runCurrent()
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(2L, vm.uiState.value.elapsedSeconds)
        assertEquals(1, repository.count.subscriptionCount.value)
        vm.increment()
        runCurrent()
        store.clear()
        runCurrent()
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(2L, vm.uiState.value.elapsedSeconds)
        assertEquals(0, repository.count.subscriptionCount.value)
        assertEquals(0L, repository.count.value)
        assertNull(vm.uiState.value.error)
    }

    private fun createViewModel(repository: CounterRepository) = DiagnosticsViewModel(repository).also {
        store.put("diagnostics", it)
    }

    private fun viewModelTest(block: suspend TestScope.() -> Unit): TestResult = runTest(dispatcher) {
        try {
            block()
        } finally {
            store.clear()
            runCurrent()
        }
    }
}

private class FakeCounterRepository(initialCount: Long = 0) : CounterRepository {
    val count = MutableStateFlow(initialCount)
    var writeDelay = 0L
    var writes = 0
    var failRead = false
    var failWrite = false

    override fun observeCount() = flow {
        if (failRead) error("Read failed")
        emitAll(count)
    }

    override suspend fun increment() {
        writes++
        delay(writeDelay)
        if (failWrite) error("Write failed")
        count.value++
    }

    override suspend fun reset() { count.value = 0 }
}
