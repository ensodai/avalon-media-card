package org.ensodai.avalonmediacard.plugins.persondetails.domain

import org.ensodai.avalonmediacard.contract.model.PersonMetadata

@JvmInline
value class PersonDetailsErrorMessage(val value: String)

sealed interface PersonDetailsState {
    data object Loading : PersonDetailsState
    data class Content(val metadata: PersonMetadata) : PersonDetailsState
    data class Error(val message: PersonDetailsErrorMessage) : PersonDetailsState
}
