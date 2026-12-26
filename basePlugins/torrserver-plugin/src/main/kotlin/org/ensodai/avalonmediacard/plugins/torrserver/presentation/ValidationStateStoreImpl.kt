package org.ensodai.avalonmediacard.plugins.torrserver.presentation

import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFieldKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.ValidationStateStore

class ValidationStateStoreImpl : ValidationStateStore {
    override fun setValidationStatus(
        user: TorrOptionalUserId,
        fieldKey: TorrFieldKey,
        status: ValidationStatus,
        message: TorrOptionalText
    ) {
        ValidationStateTracker.setValidationStatus(
            userId = (user as? TorrOptionalUserId.Identified)?.userId?.toString(),
            fieldKey = fieldKey.value,
            status = status,
            message = (message as? TorrOptionalText.Present)?.text?.value
        )
    }
}
