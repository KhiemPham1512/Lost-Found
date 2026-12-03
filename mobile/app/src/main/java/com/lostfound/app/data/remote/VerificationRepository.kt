package com.lostfound.app.data.remote

import com.lostfound.app.core.api.BackendApi
import kotlinx.coroutines.CancellationException

data class VerificationQuestion(
    val id: String,
    val position: Int,
    val questionText: String
)

data class QuestionsResponse(
    val postId: String,
    val questions: List<VerificationQuestion>,
    val attemptsLeft: Int
)

data class ClaimCreatedResponse(
    val claimId: String,
    val status: String
)

data class ClaimAnswer(
    val questionId: String,
    val answerText: String
)

/** GET /posts/{id}/questions qua [BackendApi] (client HTTP chung, lỗi tiếng Việt). */
class VerificationRepository {

    suspend fun getQuestions(postId: String): Result<QuestionsResponse> = try {
        val json = BackendApi.questions(postId)
        val questionsJson = json.getJSONArray("questions")
        Result.success(
            QuestionsResponse(
                postId = json.getString("post_id"),
                questions = (0 until questionsJson.length()).map { i ->
                    val item = questionsJson.getJSONObject(i)
                    VerificationQuestion(item.getString("id"), item.getInt("position"), item.getString("question_text"))
                },
                attemptsLeft = json.getInt("attempts_left")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
