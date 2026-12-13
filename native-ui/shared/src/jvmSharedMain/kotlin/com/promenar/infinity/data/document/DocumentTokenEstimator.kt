package com.promenar.infinity.data.document

object DocumentTokenEstimator {
    fun estimate(content: String): Int =
        ConservativeContextTokenEstimator.estimate(content)
}
