package org.ensodai.avalonmediacard.plugins.traktmetadata.domain

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.CommentItem

class GetMediaCommentsUseCase(
    private val repository: TraktMetadataRepository
) {
    suspend operator fun invoke(key: MediaKey, page: Int, limit: Int): List<CommentItem> {
        return repository.getComments(key, page, limit)
    }
}
