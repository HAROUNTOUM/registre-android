package dz.estin.registre.core.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dz.estin.registre.core.network.ApiError
import dz.estin.registre.core.network.ApiResult
import dz.estin.registre.core.network.Page
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [value] survives a failed refresh, so the screen can keep showing it next to [error]. */
data class LoadState<out T>(val value: T? = null, val loading: Boolean = true, val error: ApiError? = null)

/** Loads one object and reloads it on demand. */
class LoadViewModel<T : Any>(private val loader: suspend () -> ApiResult<T>) : ViewModel() {
    private val _state = MutableStateFlow(LoadState<T>())
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()
    private var job: Job? = null

    fun refresh() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            when (val result = loader()) {
                is ApiResult.Success -> _state.value = LoadState(result.value, loading = false)
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    /** Shows the fresh object returned by an action without another request. */
    fun replace(value: T) {
        job?.cancel()
        _state.value = LoadState(value, loading = false)
    }
}

data class PagedState<out T>(
    val items: List<T> = emptyList(),
    val loading: Boolean = true,
    val nextCursor: String? = null,
    val loaded: Boolean = false,
    val error: ApiError? = null,
)

/** Loads a collection page by page. */
class PagedViewModel<T : Any>(private val loader: suspend (cursor: String?) -> ApiResult<Page<T>>) : ViewModel() {
    private val _state = MutableStateFlow(PagedState<T>())
    val state: StateFlow<PagedState<T>> = _state.asStateFlow()
    private var job: Job? = null

    fun refresh() = load(cursor = null)

    fun loadMore() {
        val current = _state.value
        if (current.nextCursor != null && current.error == null && job?.isActive != true) load(current.nextCursor)
    }

    fun retry() = load(_state.value.nextCursor.takeIf { _state.value.loaded })

    private fun load(cursor: String?) {
        if (cursor == null) job?.cancel() else if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loader(cursor)) {
                is ApiResult.Success -> _state.update {
                    val page = result.value
                    PagedState(if (cursor == null) page.items else it.items + page.items, false, page.nextCursor, loaded = true)
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.error) }
            }
        }
    }
}

data class ActionState<out T>(val busy: Boolean = false, val done: T? = null, val error: ApiError? = null)

/** Runs one user action at a time; it survives a rotation. */
class ActionViewModel<T : Any> : ViewModel() {
    private val _state = MutableStateFlow(ActionState<T>())
    val state: StateFlow<ActionState<T>> = _state.asStateFlow()

    fun run(action: suspend () -> ApiResult<T>) {
        if (_state.value.busy) return
        _state.value = ActionState(busy = true)
        viewModelScope.launch {
            _state.value = when (val result = action()) {
                is ApiResult.Success -> ActionState(done = result.value)
                is ApiResult.Failure -> ActionState(error = result.error)
            }
        }
    }

    fun reset() {
        _state.value = ActionState()
    }
}

/** [key] must be unique per screen: generic view models share one class. */
@Composable
inline fun <reified VM : ViewModel> screenViewModel(key: String, crossinline create: () -> VM): VM =
    viewModel(key = key, factory = viewModelFactory { initializer { create() } })
