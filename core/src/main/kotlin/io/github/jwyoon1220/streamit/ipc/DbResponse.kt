package io.github.jwyoon1220.streamit.ipc

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
sealed class DbResponse {

    /** SELECT 결과 — 0개 이상의 행. 열 이름은 SQL에서 결정됨. */
    @Serializable @SerialName("Rows")
    data class Rows(val rows: List<Map<String, JsonElement>>) : DbResponse()

    /** INSERT / UPDATE / DELETE 결과 — 영향받은 행 수. */
    @Serializable @SerialName("Affected")
    data class Affected(val count: Int) : DbResponse()

    /** 처리 실패. 스택 트레이스는 db 프로세스에만 남고 message만 전달됨. */
    @Serializable @SerialName("Failure")
    data class Failure(val message: String) : DbResponse()
}
