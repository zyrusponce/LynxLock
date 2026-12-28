package com.lynxlock.app.data.remote

import com.lynxlock.app.data.share.ReviewerSharePayload

/**
 * Optional cloud backup or link sharing hook for v1.5. The v1 app is offline only and uses the
 * no-op implementation.
 */
interface RemoteSyncDataSource {
    suspend fun pushReviewers(payloads: List<ReviewerSharePayload>): Result<Unit>

    suspend fun pullReviewers(): Result<List<ReviewerSharePayload>>
}

class LocalOnlyRemoteSync : RemoteSyncDataSource {
    override suspend fun pushReviewers(payloads: List<ReviewerSharePayload>): Result<Unit> =
        Result.success(Unit)

    override suspend fun pullReviewers(): Result<List<ReviewerSharePayload>> =
        Result.success(emptyList())
}
