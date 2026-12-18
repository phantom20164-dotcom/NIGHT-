
package com.nightai.app

data class NightMarketObservation(
    val assetName: String,
    val currentPrice: Double,
    val previousPrice: Double,
    val timeframe: String,
    val notes: String = ""
)

data class NightRiskResult(
    val priceChange: Double,
    val priceChangePercent: Double,
    val riskLevel: String,
    val explanation: String
)

class NightTradingAssistant {

    fun analyzeObservation(
        observation: NightMarketObservation
    ): NightRiskResult {

        val change = observation.currentPrice -
                observation.previousPrice

        val percentage = if (observation.previousPrice != 0.0) {
            (change / observation.previousPrice) * 100.0
        } else {
            0.0
        }

        val risk = when {
            observation.currentPrice <= 0.0 ||
            observation.previousPrice <= 0.0 -> "UNKNOWN"

            kotlin.math.abs(percentage) >= 5.0 -> "HIGH"
            kotlin.math.abs(percentage) >= 2.0 -> "MEDIUM"
            else -> "LOW"
        }

        val explanation = when (risk) {
            "HIGH" -> "Price movement is large. Further verification is needed."
            "MEDIUM" -> "Moderate price movement detected."
            "LOW" -> "Relatively small price movement detected."
            else -> "Valid positive price data is required."
        }

        return NightRiskResult(
            priceChange = change,
            priceChangePercent = percentage,
            riskLevel = risk,
            explanation = explanation
        )
    }

    fun buildMarketEducationPrompt(
        topic: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Trading Education Assistant.

            Explain this trading topic: $topic

            Response Language: $language

            Include:
            1. Simple definition.
            2. How it works.
            3. Important terminology.
            4. A basic educational example.
            5. Common mistakes.
            6. Risk factors.

            Do not promise profits or guaranteed results.
            Clearly distinguish educational examples from live data.
        """.trimIndent()
    }

    fun buildChartAnalysisPrompt(
        assetName: String,
        timeframe: String,
        chartDescription: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Chart Analysis Assistant.

            Asset: $assetName
            Timeframe: $timeframe
            Chart Information: $chartDescription
            Language: $language

            Analyze:
            1. Visible price trend.
            2. Possible support and resistance areas.
            3. Volatility observations.
            4. Important uncertainties.
            5. Risk factors.

            Do not invent chart values.
            Do not guarantee future price movement.
            Explain that historical patterns cannot guarantee future results.
        """.trimIndent()
    }

    fun buildRiskEducationPrompt(
        amount: String,
        riskDescription: String,
        language: String = "Hindi"
    ): String {
        return """
            Explain the risk concepts in this hypothetical example.

            Amount: $amount
            Risk Description: $riskDescription
            Language: $language

            Explain:
            1. What could go wrong.
            2. Possible sources of loss.
            3. Why risk management matters.
            4. What information is missing.

            Keep this educational.
            Do not tell the user to buy or sell an asset.
            Do not guarantee returns.
        """.trimIndent()
    }
}
