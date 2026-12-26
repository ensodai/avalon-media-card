package org.ensodai.avalonmediacard.plugins.torrserver.domain.repository

import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFieldKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId

interface ValidationStateStore {
    fun setValidationStatus(
        user: TorrOptionalUserId,
        fieldKey: TorrFieldKey,
        status: ValidationStatus,
        message: TorrOptionalText
    )
}
