package org.ensodai.avalonmediacard.domain.repository

import org.ensodai.avalonmediacard.contract.model.DayActivityDto
import org.ensodai.avalonmediacard.contract.model.UserStatsDto
import org.ensodai.avalonmediacard.domain.model.ActivityDate

interface StatsRepository {
    suspend fun getUserStats(): UserStatsDto
    suspend fun getDayActivity(date: ActivityDate): DayActivityDto
}
