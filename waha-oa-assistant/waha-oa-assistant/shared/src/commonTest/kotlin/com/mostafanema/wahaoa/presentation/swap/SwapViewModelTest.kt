package com.mostafanema.wahaoa.presentation.swap

import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.domain.repository.*
import com.mostafanema.wahaoa.domain.usecase.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class SwapViewModelTest {
    @Test fun failedSaveRetriesSameDraftAndIgnoresDuplicateClicks() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val employee = Employee("608", "Employee", "E123", "", "18", "Engineer")
            val repository = object : SwapRepository {
                var creates = 0
                var saves = 0
                override suspend fun createDraft(): Result<SwapDraft> {
                    creates++
                    return Result.success(SwapDraft("216255", "27495003", "Swap", LocalDate(2026,10,10), "", emptyMap()))
                }
                override suspend fun saveDraft(input: SwapDraftInput): Result<Unit> {
                    saves++
                    return if (saves == 1) Result.failure(IllegalStateException("Network failed")) else Result.success(Unit)
                }
            }
            val vm = SwapViewModel(GetEmployeesUseCase(object : EmployeeRepository {
                override suspend fun getEmployees() = listOf(employee)
            }), CreateSwapDraftUseCase(repository), SaveSwapDraftUseCase(repository))
            advanceUntilIdle()
            vm.selectEmployee(employee)
            assertEquals("Engineer", vm.uiState.value.position)
            vm.setWorkStart("2026/10/16"); vm.setWorkEnd("2026/10/16")
            vm.setRestStart("2026/10/11"); vm.setRestEnd("2026/10/11")
            vm.setLocation("Office"); vm.setReason("Reason"); vm.setAssignment("Assignment")
            assertFalse(vm.uiState.value.canSave)
            vm.setConfirmed(true)
            assertTrue(vm.uiState.value.canSave)
            vm.save(); vm.save()
            advanceUntilIdle()
            assertEquals(1, repository.creates)
            assertEquals(1, repository.saves)
            assertEquals("216255", vm.uiState.value.draft?.runId)
            assertNotNull(vm.uiState.value.errorMessage)
            vm.save()
            advanceUntilIdle()
            assertEquals(1, repository.creates)
            assertEquals(2, repository.saves)
            assertNotNull(vm.uiState.value.successMessage)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun failedFormLoadResumesAllocatedDraftWithoutCreatingAnother() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val employee = Employee("608", "Employee", "E123", "", "18", "Engineer")
            val repository = object : SwapRepository {
                var creates = 0
                var saves = 0
                var resumes = 0
                override suspend fun createDraft(): Result<SwapDraft> {
                    creates++
                    return Result.failure(PendingSwapDraftException("https://oa.petroalwaha.com/general/approve_center/list/input_form/?RUN_ID=216255&FLOW_ID=178", "216255", IllegalStateException("HTTP 403")))
                }
                override suspend fun resumeDraft(wrapperUrl: String): Result<SwapDraft> {
                    resumes++
                    return Result.success(SwapDraft("216255", "27495003", "Swap", LocalDate(2026,10,10), "", emptyMap()))
                }
                override suspend fun saveDraft(input: SwapDraftInput): Result<Unit> {
                    saves++
                    return Result.success(Unit)
                }
            }
            val vm = SwapViewModel(GetEmployeesUseCase(object : EmployeeRepository {
                override suspend fun getEmployees() = listOf(employee)
            }), CreateSwapDraftUseCase(repository), SaveSwapDraftUseCase(repository))
            advanceUntilIdle()
            vm.selectEmployee(employee)
            assertEquals("Engineer", vm.uiState.value.position)
            vm.setWorkStart("2026/10/16"); vm.setWorkEnd("2026/10/16")
            vm.setRestStart("2026/10/11"); vm.setRestEnd("2026/10/11")
            vm.setLocation("Office"); vm.setReason("Reason"); vm.setAssignment("Assignment")
            assertFalse(vm.uiState.value.canSave)
            vm.setConfirmed(true)
            assertTrue(vm.uiState.value.canSave)
            vm.save(); vm.save()
            advanceUntilIdle()
            assertEquals(1, repository.creates)
            assertEquals(0, repository.saves)
            assertNotNull(vm.uiState.value.pendingDraftUrl)
            assertNotNull(vm.uiState.value.errorMessage)
            vm.save()
            advanceUntilIdle()
            assertEquals(1, repository.creates)
            assertEquals(1, repository.saves)
            assertEquals(1, repository.resumes)
            assertNotNull(vm.uiState.value.successMessage)
        } finally { Dispatchers.resetMain() }
    }
}
