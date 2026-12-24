package dz.estin.registre.student

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dz.estin.registre.R
import dz.estin.registre.core.files.Documents
import dz.estin.registre.core.files.Preparation
import dz.estin.registre.core.files.PreparedDocument
import dz.estin.registre.core.network.Absence
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.Justification
import dz.estin.registre.core.network.Page
import dz.estin.registre.core.ui.ActionViewModel
import dz.estin.registre.core.ui.BusyButton
import dz.estin.registre.core.ui.EmptyMessage
import dz.estin.registre.core.ui.ErrorBanner
import dz.estin.registre.core.ui.Formats
import dz.estin.registre.core.ui.LoadScreen
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.Secondary
import dz.estin.registre.core.ui.SectionTitle
import dz.estin.registre.core.ui.screenViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** The form's content, kept through rotations and trips to the camera. */
class JustifyFormViewModel(private val prepare: suspend (Uri) -> Preparation) : ViewModel() {
    data class Form(
        val selected: Set<Long> = emptySet(),
        val reason: String = "",
        val attachment: Preparation? = null,
        val preparing: Boolean = false,
    ) {
        val document: PreparedDocument? get() = (attachment as? Preparation.Ready)?.document
        val canSend: Boolean
            get() = selected.isNotEmpty() && reason.isNotBlank() && !preparing && (attachment == null || document != null)
    }

    private val _form = MutableStateFlow(Form())
    val form = _form.asStateFlow()

    fun toggle(id: Long) = change { copy(selected = if (id in selected) selected - id else selected + id) }
    fun reason(text: String) = change { copy(reason = text.take(MAX_REASON)) }
    fun removeAttachment() = change { copy(attachment = null) }

    fun attach(uri: Uri) {
        change { copy(attachment = null, preparing = true) }
        viewModelScope.launch {
            val result = prepare(uri)
            change { copy(attachment = result, preparing = false) }
        }
    }

    private fun change(block: Form.() -> Form) {
        _form.value = _form.value.block()
    }

    private companion object {
        const val MAX_REASON = 2000
    }
}

fun justificationParts(form: JustifyFormViewModel.Form): List<MultipartBody.Part> = buildList {
    form.selected.forEach { add(MultipartBody.Part.createFormData("absences", it.toString())) }
    add(MultipartBody.Part.createFormData("reason", form.reason.trim()))
    form.document?.let { add(MultipartBody.Part.createFormData("document", it.name, it.bytes.toRequestBody(it.mimeType.toMediaType()))) }
}

@Composable
fun JustifyScreen(api: ApiCaller, documents: Documents, onSent: () -> Unit) {
    val absences = screenViewModel("justify-absences") {
        LoadViewModel<Page<Absence>> { api.call { studentAbsences(null, eligible = 1) } }
    }
    val formVm = screenViewModel("justify-form") { JustifyFormViewModel(documents::prepare) }
    val sending = screenViewModel("justify-send") { ActionViewModel<Justification>() }
    val form by formVm.form.collectAsStateWithLifecycle()
    val action by sending.state.collectAsStateWithLifecycle()
    LaunchedEffect(action.done) { if (action.done != null) onSent() }

    LoadScreen(absences) { page ->
        if (page.items.isEmpty()) {
            item { EmptyMessage(stringResource(R.string.nothing_to_justify)) }
            return@LoadScreen
        }
        item { SectionTitle(stringResource(R.string.which_absences)) }
        item {
            Column { page.items.forEach { AbsenceChoice(it, it.id in form.selected) { formVm.toggle(it.id) } } }
        }
        item {
            OutlinedTextField(
                form.reason, formVm::reason, Modifier.fillMaxWidth().heightIn(min = 120.dp),
                label = { Text(stringResource(R.string.reason)) },
            )
        }
        item { AttachmentPicker(form, documents, formVm::attach, formVm::removeAttachment) }
        action.error?.let { item { ErrorBanner(it) } }
        item {
            BusyButton(
                stringResource(R.string.send), action.busy, { sending.run { api.call { submitJustification(justificationParts(form)) } } },
                Modifier.fillMaxWidth().padding(top = 8.dp), enabled = form.canSend,
            )
        }
    }
}

@Composable
private fun AbsenceChoice(absence: Absence, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() }).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, Modifier.padding(end = 12.dp))
        Column {
            Text(absence.subject, style = MaterialTheme.typography.titleSmall)
            Secondary("${Formats.day(absence.date)} · ${absence.start}")
        }
    }
}

@Composable
private fun AttachmentPicker(
    form: JustifyFormViewModel.Form,
    documents: Documents,
    onPicked: (Uri) -> Unit,
    onRemove: () -> Unit,
) {
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        photoUri?.let { if (taken) onPicked(it) }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onPicked) }
    Column {
        SectionTitle(stringResource(R.string.document_optional))
        Secondary(stringResource(R.string.document_help))
        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(10.dp)) {
            OutlinedButton({ documents.newPhotoUri().let { photoUri = it; camera.launch(it) } }) { Text(stringResource(R.string.take_photo)) }
            OutlinedButton({ files.launch(arrayOf("application/pdf", "image/*")) }) { Text(stringResource(R.string.choose_file)) }
        }
        val attached = form.document
        when {
            form.preparing -> Secondary(stringResource(R.string.preparing))
            attached != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.attached, attached.name, attached.bytes.size / 1024), Modifier.weight(1f))
                TextButton(onRemove) { Text(stringResource(R.string.remove)) }
            }
            form.attachment == Preparation.TooLarge ->
                Text(stringResource(R.string.file_too_large), color = MaterialTheme.colorScheme.error)
            form.attachment == Preparation.Unreadable ->
                Text(stringResource(R.string.file_unreadable), color = MaterialTheme.colorScheme.error)
        }
    }
}
