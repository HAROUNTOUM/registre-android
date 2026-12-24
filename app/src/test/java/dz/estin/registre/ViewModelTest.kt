package dz.estin.registre

import dz.estin.registre.core.network.ApiError
import dz.estin.registre.core.network.ApiResult
import dz.estin.registre.core.network.Page
import dz.estin.registre.core.ui.ActionViewModel
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.PagedViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val offline = ApiResult.Failure(ApiError.Offline)

    @Test
    fun `a failed refresh keeps the data on screen`() {
        val answers = ArrayDeque(listOf(ApiResult.Success("données"), offline))
        val vm = LoadViewModel { answers.removeFirst() }
        vm.refresh()
        vm.refresh()
        assertEquals("données", vm.state.value.value)
        assertEquals(ApiError.Offline, vm.state.value.error)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `pages follow each other and stop at the last`() {
        val asked = mutableListOf<String?>()
        val vm = PagedViewModel { cursor ->
            asked += cursor
            ApiResult.Success(if (cursor == null) Page(listOf(1, 2), "c1") else Page(listOf(3)))
        }
        vm.refresh()
        vm.loadMore()
        vm.loadMore()
        assertEquals(listOf(1, 2, 3), vm.state.value.items)
        assertEquals(listOf(null, "c1"), asked)
    }

    @Test
    fun `retry resumes at the page that failed`() {
        val answers = ArrayDeque(listOf(ApiResult.Success(Page(listOf(1), "c1")), offline, ApiResult.Success(Page(listOf(2)))))
        val vm = PagedViewModel { answers.removeFirst() }
        vm.refresh()
        vm.loadMore()
        assertEquals(ApiError.Offline, vm.state.value.error)
        vm.loadMore() // the list keeps asking while visible: an error must not loop
        assertEquals(1, answers.size)
        vm.retry()
        assertEquals(listOf(1, 2), vm.state.value.items)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `a double tap runs the action once`() {
        val answer = CompletableDeferred<ApiResult<String>>()
        var calls = 0
        val vm = ActionViewModel<String>()
        repeat(2) { vm.run { calls++; answer.await() } }
        assertTrue(vm.state.value.busy)
        answer.complete(ApiResult.Success("ok"))
        assertEquals(1, calls)
        assertEquals("ok", vm.state.value.done)
    }
}
