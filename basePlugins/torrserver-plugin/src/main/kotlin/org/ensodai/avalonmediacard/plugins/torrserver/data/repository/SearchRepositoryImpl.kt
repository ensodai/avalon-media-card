package org.ensodai.avalonmediacard.plugins.torrserver.data.repository

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.JackettResult
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers.JackettClient
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers.ProwlarrClient
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrApiKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrQuery
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.SearchRepository

class SearchRepositoryImpl(private val context: PluginContext) : SearchRepository {
    override suspend fun searchProwlarr(
        url: TorrUrl,
        apiKey: TorrApiKey,
        query: TorrQuery
    ): List<JackettResult> = suspendRunCatching {
        ProwlarrClient(context.httpClient, url.value, apiKey.value, context.logger).search(query.value)
    }.getOrElse { e ->
        context.logger.error("Ошибка при поиске через Prowlarr", e)
        emptyList()
    }

    override suspend fun searchJackett(
        url: TorrUrl,
        apiKey: TorrApiKey,
        query: TorrQuery
    ): List<JackettResult> = suspendRunCatching {
        JackettClient(context.httpClient, url.value, apiKey.value, context.logger).search(query.value)
    }.getOrElse { e ->
        context.logger.error("Ошибка при поиске через Jackett", e)
        emptyList()
    }
}
