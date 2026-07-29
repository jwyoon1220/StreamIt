package io.github.jwyoon1220.streamit.web.profile.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

data class BecomeStreamerRequest(
    @field:NotBlank
    @field:Pattern(
        regexp = "^https://chzzk\\.naver\\.com/[0-9a-f]{32}$",
        message = "올바른 치지직 채널 URL을 입력하세요. 형식: https://chzzk.naver.com/<32자 hex>"
    )
    val chzzkChannelUrl: String
)
