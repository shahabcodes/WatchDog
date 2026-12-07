package com.shahaabapps.watchdog.feature.installguard

import androidx.lifecycle.SavedStateHandle
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class InstallGuardViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private class FakeGuards(initial: InstallGuard?) : InstallGuardRepository {
        val doc = MutableStateFlow(initial)
        val saved = mutableListOf<InstallGuard>()
        override fun observe(childId: String): Flow<InstallGuard> =
            kotlinx.coroutines.flow.flow { doc.collect { if (it != null) emit(it) } }
        override suspend fun setGuard(childId: String, guard: InstallGuard, shared: Boolean): AppResult<Unit> {
            saved += guard
            doc.value = guard
            return AppResult.Success(Unit)
        }
    }

    private object NoRules : AppRulesRepository {
        override fun observeAppRules(childId: String): Flow<List<AppRule>> = flowOf(emptyList())
        override suspend fun saveAppRule(childId: String, rule: AppRule, shared: Boolean) = AppResult.Success(Unit)
        override suspend fun deleteAppRule(childId: String, packageName: String, shared: Boolean) = AppResult.Success(Unit)
        override suspend fun reportInstalledApps(childId: String, apps: List<InstalledApp>) = AppResult.Success(Unit)
        override fun observeInstalledApps(childId: String): Flow<List<InstalledApp>> = flowOf(emptyList())
        override suspend fun reencryptPlaintext(childId: String) = Unit
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    /** Only the child's name is read here; nothing else of the repository is used. */
    private val noChild = Proxy.newProxyInstance(
        ChildRepository::class.java.classLoader,
        arrayOf(ChildRepository::class.java),
    ) { _, method, _ ->
        if (method.name == "observeChild") flowOf(null) else throw UnsupportedOperationException(method.name)
    } as ChildRepository

    private fun viewModel(repo: FakeGuards) =
        InstallGuardViewModel(SavedStateHandle(mapOf("childId" to "c1")), repo, NoRules, noChild)

    @Test
    fun `ticking an app keeps the guard on and the other apps`() = runTest(dispatcher) {
        val repo = FakeGuards(InstallGuard(enabled = true, allowlist = false, packages = listOf("com.tiktok")))
        val vm = viewModel(repo)
        backgroundScope.launch { vm.loadedGuard.collect {} } // what the screen does

        vm.togglePackage("com.familysafe.child", true)

        val saved = repo.saved.single()
        assertTrue(saved.enabled)
        assertEquals(listOf("com.tiktok", "com.familysafe.child"), saved.packages)
    }

    @Test
    fun `turning the guard on keeps the mode and the list`() = runTest(dispatcher) {
        val repo = FakeGuards(InstallGuard(enabled = false, allowlist = true, packages = listOf("com.tiktok")))
        val vm = viewModel(repo)
        backgroundScope.launch { vm.loadedGuard.collect {} }

        vm.setEnabled(true)

        assertEquals(InstallGuard(enabled = true, allowlist = true, packages = listOf("com.tiktok")), repo.saved.single())
    }

    @Test
    fun `nothing is saved before the policy has loaded`() = runTest(dispatcher) {
        val repo = FakeGuards(null)
        val vm = viewModel(repo)
        backgroundScope.launch { vm.loadedGuard.collect {} }

        vm.togglePackage("com.tiktok", true)

        assertTrue(repo.saved.isEmpty())
    }
}
