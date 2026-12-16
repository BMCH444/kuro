package eu.kanade.presentation.reader.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.KuroGradientPillButton
import eu.kanade.presentation.kuro.KuroSheetDragHandle
import eu.kanade.presentation.theme.LocalKuroCinematicUi
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ModeSelectionDialog(
    onApply: () -> Unit,
    onUseDefault: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val cinematic = LocalKuroCinematicUi.current
    Box(
        modifier = Modifier.padding(
            top = if (cinematic) 0.dp else 16.dp,
            bottom = 16.dp,
        ),
    ) {
        Column {
            if (cinematic) {
                KuroSheetDragHandle()
            }
            content()

            Row(
                modifier = Modifier.padding(
                    horizontal = SettingsItemsPaddings.Horizontal,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onUseDefault?.let {
                    if (cinematic) {
                        OutlinedButton(
                            onClick = it,
                            shape = CircleShape,
                        ) {
                            Text(text = stringResource(MR.strings.action_revert_to_default))
                        }
                    } else {
                        OutlinedButton(onClick = it) {
                            Text(text = stringResource(MR.strings.action_revert_to_default))
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (cinematic) {
                    KuroGradientPillButton(
                        text = stringResource(MR.strings.action_apply),
                        onClick = onApply,
                        icon = MaterialSymbols.Rounded.Check,
                        shimmer = false,
                    )
                } else {
                    FilledTonalButton(
                        onClick = onApply,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Check,
                                contentDescription = null,
                            )
                            Text(text = stringResource(MR.strings.action_apply))
                        }
                    }
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun Preview() {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                ModeSelectionDialog(
                    onApply = {},
                    onUseDefault = {},
                ) {
                    Text("Dummy content")
                }

                ModeSelectionDialog(
                    onApply = {},
                ) {
                    Text("Dummy content without default")
                }
            }
        }
    }
}
