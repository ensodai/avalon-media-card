package org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers

import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.JackettResult

interface TorrentSearchProvider {
    suspend fun search(query: String): List<JackettResult>
}
