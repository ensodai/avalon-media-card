package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl

@Composable
fun ProxyProtocolSelector(
    selectedType: ProxyType,
    onTypeSelected: (ProxyType) -> Unit,
    modifier: Modifier = Modifier
) {
    AvalonSegmentedControl(
        items = ProxyType.entries,
        selectedItem = selectedType,
        onItemSelected = onTypeSelected,
        isCompact = true,
        modifier = modifier
    )
}
