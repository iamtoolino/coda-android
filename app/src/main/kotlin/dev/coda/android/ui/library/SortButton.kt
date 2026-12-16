package dev.coda.android.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.coda.android.ui.common.CapsText
import dev.coda.android.ui.common.PageSides
import dev.coda.android.ui.common.WindowShape
import dev.coda.android.ui.common.windowShape
import dev.coda.android.ui.theme.AccentState
import kotlinx.coroutines.launch

/** Sorts under one heading of the sheet; a null [title] has none. */
internal data class SortGroup<T>(val title: String?, val sorts: List<T>)

/** The fill of the sort button and of the buttons beside it. */
@Composable
internal fun sortButtonFill(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

/**
 * One button that names the current sort and opens a sheet with all of them (BP-U-66). [title] heads the sheet, [note] says
 * what a sort lists. [trailing] stands beside the button (Albums' Reshuffle). Test tags: [tag] for the button, [tag]`Sheet`
 * for the sheet, [tag]`-` + name per sort.
 */
@Composable
internal fun <T : Enum<T>> SortButton(title: String, groups: List<SortGroup<T>>, sort: T, label: (T) -> String, note: (T) -> String?,
    tag: String, select: (T) -> Unit, accent: AccentState, sides: PageSides, trailing: @Composable RowScope.() -> Unit = {}) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = sides.start, end = sides.end, bottom = 8.dp).heightIn(min = 48.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        FilledTonalButton({ open = true }, Modifier.heightIn(min = 40.dp).testTag(tag).semantics { contentDescription = "Sort: ${label(sort)}" },
            colors = ButtonDefaults.filledTonalButtonColors(sortButtonFill(), LibText1), contentPadding = PaddingValues(start = 14.dp, end = 10.dp)) {
            Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(20.dp), tint = accent.text)
            Text(label(sort), Modifier.padding(start = 8.dp, end = 6.dp).clearAndSetSemantics { }, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, null, Modifier.size(20.dp), tint = LibText2)
        }
        trailing()
    }
    if (open) SortSheet(title, groups, sort, label, note, tag, select, accent) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T : Enum<T>> SortSheet(title: String, groups: List<SortGroup<T>>, sort: T, label: (T) -> String, note: (T) -> String?, tag: String,
    select: (T) -> Unit, accent: AccentState, dismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val group: @Composable (SortGroup<T>, Modifier) -> Unit = { group, modifier ->
        Column(modifier) {
            if (group.title != null) CapsText(group.title, Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp).semantics { heading() })
            group.sorts.forEach { choice ->
                SortRow(label(choice), note(choice), choice == sort, accent, tag + "-" + choice.name) {
                    if (choice != sort) select(choice)
                    scope.launch { state.hide() }.invokeOnCompletion { dismiss() }
                }
            }
        }
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = state, containerColor = SheetColor, contentColor = LibText1, modifier = Modifier.testTag(tag + "Sheet")) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(title, Modifier.padding(horizontal = 20.dp).semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            // A phone lying down has the width for both groups, not the height.
            if (groups.size > 1 && windowShape() == WindowShape.PhoneLandscape)
                Row(Modifier.selectableGroup()) { groups.forEach { group(it, Modifier.weight(1f)) } }
            else Column(Modifier.selectableGroup()) { groups.forEach { group(it, Modifier) } }
        }
    }
}

@Composable
private fun SortRow(label: String, note: String?, selected: Boolean, accent: AccentState, tag: String, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp))
        .background(if (selected) accent.container else Color.Transparent)
        .selectable(selected, role = Role.RadioButton, onClick = choose).testTag(tag).heightIn(min = 52.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null, colors = RadioButtonDefaults.colors(selectedColor = accent.text, unselectedColor = LibText2))
        Text(label, Modifier.weight(1f).padding(start = 16.dp), color = if (selected) accent.text else LibText1, fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (note != null) Text(note, Modifier.padding(start = 12.dp), color = LibText2, fontSize = 13.sp, maxLines = 1)
    }
}
