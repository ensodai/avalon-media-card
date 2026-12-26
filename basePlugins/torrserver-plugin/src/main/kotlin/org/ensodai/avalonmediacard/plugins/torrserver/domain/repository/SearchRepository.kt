package org.ensodai.avalonmediacard.plugins.torrserver.domain.repository

import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.JackettResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrApiKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrQuery
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl

interface SearchRepository {
    suspend fun searchProwlarr(url: TorrUrl, apiKey: TorrApiKey, query: TorrQuery): List<JackettResult>
    suspend fun searchJackett(url: TorrUrl, apiKey: TorrApiKey, query: TorrQuery): List<JackettResult>
}
