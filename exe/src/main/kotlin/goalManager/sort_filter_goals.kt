package com.windows.splanner

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.windows.splanner.GoalArchiveStorage
import com.windows.splanner.GoalDeadlineFilter
import com.windows.splanner.GoalSort
import com.windows.splanner.GoalState
import com.windows.splanner.GoalStorage
import com.windows.splanner.GoalTrashedStorage
import com.windows.splanner.UX
import com.windows.splanner.currentSelection
import com.windows.splanner.goalsRefreshKey
import com.windows.splanner.showMessage


@Composable
fun SortDropdownMenu(
    selectedSort: GoalSort,
    isAscending: Boolean,
    onSortSelected: (GoalSort, Boolean) -> Unit,
    isEmpty: Boolean? = null
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    val sortOptions = listOf(
        GoalSort.DEFAULT to "По умолчанию",
        GoalSort.TITLE to "По названию",
        GoalSort.DEADLINE_ASC to "По сроку выполнения",
        GoalSort.PROGRESS to "По прогрессу"
    )

    Box {
        val currentListEmpty by remember(currentSelection, goalsRefreshKey) {
            mutableStateOf(
                when (currentSelection) {
                    1 -> GoalStorage.load()
                    2 -> GoalArchiveStorage.load()
                    else -> GoalTrashedStorage.load()
                }.isEmpty()
            )
        }
        val lockedSort = isEmpty ?: currentListEmpty

        UX.LiquidGlassButton(
            "Сортировка",
            Icons.Default.Sort,
            {
                if (!lockedSort) {
                    expanded = true
                } else {
                    showMessage("Список пуст!")
                }
            },
            lockedSort
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {
            sortOptions.forEach { (sort, name) ->
                val isSelected = selectedSort == sort

                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name)
                            Spacer(Modifier.weight(1f))

                            if (isSelected) {
                                if (sort != GoalSort.DEFAULT) {
                                    Icon(
                                        imageVector = if (isAscending) {
                                            Icons.Default.ArrowUpward
                                        } else {
                                            Icons.Default.ArrowDownward
                                        },
                                        contentDescription = if (isAscending) {
                                            "По возрастанию"
                                        } else {
                                            "По убыванию"
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Выбрано"
                                    )
                                }
                            }
                        }
                    },
                    onClick = {
                        if (
                            isSelected &&
                            sort != GoalSort.DEFAULT
                        ) {
                            onSortSelected(sort, !isAscending)
                        } else {
                            onSortSelected(sort, true)
                        }

                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun FilterDropdownMenu(
    selectedStatus: Int?,
    selectedDeadline: GoalDeadlineFilter,
    onStatusSelected: (Int?) -> Unit,
    onDeadlineSelected: (GoalDeadlineFilter) -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    val statusOptions = listOf(
        null to "Любой статус",
        GoalState.NOT_STARTED to "Не начата",
        GoalState.IN_PROGRESS to "В процессе",
        GoalState.PAUSED to "Приостановлена",
        GoalState.COMPLETED to "Выполнена",
        GoalState.CANCELLED to "Отменена"
    )

    val deadlineOptions = listOf(
        GoalDeadlineFilter.ALL to "Любой срок",
        GoalDeadlineFilter.OVERDUE to "Просроченные",
        GoalDeadlineFilter.WITH_DEADLINE to "Со сроком",
        GoalDeadlineFilter.WITHOUT_DEADLINE to "Без срока"
    )

    Box {
        val lockedSort by remember(currentSelection, goalsRefreshKey) {
            mutableStateOf(
                when (currentSelection) {
                    1 -> GoalStorage.load()
                    2 -> GoalArchiveStorage.load()
                    else -> GoalTrashedStorage.load()
                }.isEmpty()
            )
        }

        UX.LiquidGlassButton(
            "Фильтр",
            Icons.Default.FilterAlt,
            {
                if (!lockedSort) {
                    expanded = true
                } else {
                    showMessage("Список пуст!")
                }
            },
            lockedSort
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        "Статус",
                        fontWeight = FontWeight.Bold
                    )
                },
                onClick = {},
                enabled = false
            )

            statusOptions.forEach { (status, name) ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name)
                            Spacer(Modifier.weight(1f))

                            if (selectedStatus == status) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Выбрано"
                                )
                            }
                        }
                    },
                    onClick = {
                        onStatusSelected(status)
                    }
                )
            }

            HorizontalDivider()

            DropdownMenuItem(
                text = {
                    Text(
                        "Срок выполнения",
                        fontWeight = FontWeight.Bold
                    )
                },
                onClick = {},
                enabled = false
            )

            deadlineOptions.forEach { (filter, name) ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name)
                            Spacer(Modifier.weight(1f))

                            if (selectedDeadline == filter) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Выбрано"
                                )
                            }
                        }
                    },
                    onClick = {
                        onDeadlineSelected(filter)
                    }
                )
            }

            HorizontalDivider()

            DropdownMenuItem(
                text = {
                    Text("Сбросить фильтры")
                },
                onClick = {
                    onStatusSelected(null)
                    onDeadlineSelected(GoalDeadlineFilter.ALL)
                    expanded = false
                }
            )
        }
    }
}