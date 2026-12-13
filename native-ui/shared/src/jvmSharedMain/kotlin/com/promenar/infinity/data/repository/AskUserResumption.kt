package com.promenar.infinity.data.repository

import com.promenar.infinity.data.model.Message

data class AskUserResumption(val result: Message, val assistant: Message, val user: Message)
