package com.promenar.infinity.domain.storage

class ExternalFolderException(val code: String, override val message: String) : Exception(message)
