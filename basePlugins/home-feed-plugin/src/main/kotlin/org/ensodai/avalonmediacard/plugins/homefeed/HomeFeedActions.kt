package org.ensodai.avalonmediacard.plugins.homefeed

import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.slot.ServerAction

@Serializable
data class LoadMoreDynamicSection(val sectionId: String, val page: Int) : ServerAction

@Serializable
data class RetryLoadDynamicSection(val sectionId: String) : ServerAction

@Serializable
data class LoadMoreSearchPageCommand(val page: Int) : ServerAction
