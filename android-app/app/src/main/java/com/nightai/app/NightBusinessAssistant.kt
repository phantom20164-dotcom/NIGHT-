package com.nightai.app

data class NightBusinessPlan(
    val businessName: String,
    val businessType: String,
    val targetCustomers: String,
    val budget: String,
    val goal: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class NightBusinessIdea(
    val title: String,
    val description: String,
    val requiredSkills: List<String>,
    val estimatedComplexity: String
)

class NightBusinessAssistant {

    fun createPlan(
        businessName: String,
        businessType: String,
        targetCustomers: String,
        budget: String,
        goal: String
    ): NightBusinessPlan {
        return NightBusinessPlan(
            businessName = businessName.trim(),
            businessType = businessType.trim(),
            targetCustomers = targetCustomers.trim(),
            budget = budget.trim(),
            goal = goal.trim()
        )
    }

    fun buildBusinessPlanPrompt(
        plan: NightBusinessPlan,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Business Assistant.

            Create a practical business plan using these details:

            Business Name: ${plan.businessName}
            Business Type: ${plan.businessType}
            Target Customers: ${plan.targetCustomers}
            Available Budget: ${plan.budget}
            Main Goal: ${plan.goal}

            Response Language: $language

            Include:
            1. Business overview.
            2. Target customer analysis.
            3. Products or services.
            4. Basic marketing strategy.
            5. Expected expenses and possible revenue sources.
            6. Possible risks and challenges.
            7. Step-by-step starting plan.

            Important:
            - Do not guarantee profit.
            - Clearly label estimates.
            - Do not invent market statistics.
            - Mention when current market research is needed.
        """.trimIndent()
    }

    fun buildIdeaPrompt(
        interest: String,
        budget: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Business Idea Assistant.

            Suggest suitable business ideas.

            User Interest: $interest
            Available Budget: $budget
            Response Language: $language

            For every idea include:
            1. Idea name.
            2. How it works.
            3. Required skills.
            4. Possible expenses.
            5. Challenges.
            6. First steps.

            Do not promise guaranteed income.
            Clearly identify assumptions and estimates.
        """.trimIndent()
    }

    fun buildMarketingPrompt(
        product: String,
        audience: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Marketing Assistant.

            Product or Service: $product
            Target Audience: $audience
            Language: $language

            Create:
            1. Marketing strategy.
            2. Customer attraction ideas.
            3. Social media content ideas.
            4. Brand positioning.
            5. Customer retention ideas.
            6. Ways to measure results.

            Keep suggestions practical and honest.
        """.trimIndent()
    }

    fun buildBusinessAnalysisPrompt(
        businessDescription: String,
        language: String = "Hindi"
    ): String {
        return """
            Analyze this business:

            $businessDescription

            Language: $language

            Explain:
            1. Strengths.
            2. Weaknesses.
            3. Opportunities.
            4. Risks.
            5. Possible improvements.
            6. Information that needs verification.

            Do not present guesses as facts.
        """.trimIndent()
    }
}

