package com.smartchama.app.domain

import com.smartchama.app.model.Contribution
import com.smartchama.app.model.Insights

class CalculateInsightsUseCase {
    operator fun invoke(contributions: List<Contribution>, currentUserId: String): Insights {
        if (contributions.isEmpty()) return Insights()

        val total = contributions.sumOf { it.amount }
        val userTotal = contributions.filter { it.userId == currentUserId }.sumOf { it.amount }
        val byUser = contributions.groupBy { it.userId }
        val contributorCount = byUser.size
        val average = total / contributions.size
        val highest = contributions.maxOfOrNull { it.amount } ?: 0.0

        val sorted = byUser.mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { (_, amount) -> amount }
        val topId = sorted.firstOrNull()?.first ?: ""
        val topAmount = sorted.firstOrNull()?.second ?: 0.0
        val rank = sorted.indexOfFirst { (userId, _) -> userId == currentUserId } + 1

        return Insights(
            totalContributions = total,
            totalUserContribution = userTotal,
            contributorCount = contributorCount,
            averageContribution = average,
            topContributorId = topId,
            topContributorAmount = topAmount,
            isTopContributor = topId == currentUserId,
            userRank = if (rank > 0) rank else 0,
            contributionCount = contributions.size,
            highestContribution = highest
        )
    }
}