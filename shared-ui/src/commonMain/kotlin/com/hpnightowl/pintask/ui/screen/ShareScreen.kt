package com.hpnightowl.pintask.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_cancel
import com.hpnightowl.pintask.ui.resources.editor_add
import com.hpnightowl.pintask.ui.resources.editor_task_hint
import com.hpnightowl.pintask.ui.resources.editor_task_name
import com.hpnightowl.pintask.ui.resources.share_list_label
import com.hpnightowl.pintask.ui.resources.share_no_lists
import com.hpnightowl.pintask.ui.resources.share_title
import com.hpnightowl.pintask.viewmodel.ShareUiState
import org.jetbrains.compose.resources.stringResource

private val SheetScrim = Color(0x99000000)

/**
 * Bottom card drawn over the app that shared the text. [onAdd] gets the chosen list id, or null
 * when the user has no lists yet and a new one should be created.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    sharedText: String,
    uiState: ShareUiState?,
    onAdd: (listId: String?, text: String) -> Unit,
    onDismiss: () -> Unit
) {
    // Keyed on sharedText so a new share delivered through onNewIntent replaces the draft.
    var draft by rememberSaveable(sharedText, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(sharedText, selection = TextRange(sharedText.length)))
    }
    var pickedListId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val appear = remember { MutableTransitionState(false).apply { targetState = true } }

    val lists = uiState?.lists
    val selectedList = lists?.find { it.id == pickedListId }
        ?: lists?.find { it.id == uiState.defaultListId }
    val canAdd = draft.text.isNotBlank() && uiState != null

    fun submit() {
        if (canAdd) onAdd(selectedList?.id, draft.text)
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SheetScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visibleState = appear,
            enter = slideInVertically { it / 2 } + fadeIn()
        ) {
            // A Surface consumes touches, so taps on the card never reach the dismissing scrim.
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        stringResource(Res.string.share_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text(stringResource(Res.string.editor_task_name)) },
                        placeholder = { Text(stringResource(Res.string.editor_task_hint)) },
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submit() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )

                    when {
                        lists == null -> Unit

                        lists.isEmpty() -> Text(
                            stringResource(Res.string.share_no_lists),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        else -> ExposedDropdownMenuBox(
                            expanded = menuOpen,
                            onExpandedChange = { menuOpen = it }
                        ) {
                            OutlinedTextField(
                                value = selectedList?.name.orEmpty(),
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text(stringResource(Res.string.share_list_label)) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                modifier = Modifier.exposedDropdownSize()
                            ) {
                                lists.forEach { list ->
                                    DropdownMenuItem(
                                        text = { Text(list.name) },
                                        onClick = {
                                            pickedListId = list.id
                                            menuOpen = false
                                        },
                                        contentPadding =
                                        ExposedDropdownMenuDefaults.ItemContentPadding
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(Res.string.action_cancel))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { submit() }, enabled = canAdd) {
                            Text(stringResource(Res.string.editor_add))
                        }
                    }
                }
            }
        }
    }
}
