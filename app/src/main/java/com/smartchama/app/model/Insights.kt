package com.smartchama.app.model

data class Insights(
    val totalContributions: Double = 0.0,
    val totalUserContribution: Double = 0.0,
    val contributorCount: Int = 0,
    val averageContribution: Double = 0.0,
    val topContributorId: String = "",
    val topContributorAmount: Double = 0.0,
    val isTopContributor: Boolean = false,
    val userRank: Int = 0,
    val contributionCount: Int = 0,
    val highestContribution: Double = 0.0
)
