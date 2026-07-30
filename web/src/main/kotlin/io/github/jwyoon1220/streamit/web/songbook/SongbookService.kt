package io.github.jwyoon1220.streamit.web.songbook

import com.fasterxml.jackson.databind.ObjectMapper
import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.getInt
import io.github.jwyoon1220.streamit.web.common.getString
import io.github.jwyoon1220.streamit.web.common.getStringOrNull
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import io.github.jwyoon1220.streamit.web.songbook.dto.AllowedSongDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SessionStatusDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SongDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SongRequestDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SpotifyTrackDto
import jakarta.annotation.PostConstruct
import kotlinx.serialization.json.JsonElement
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Service
class SongbookService(
    private val udsClient: UdsClient,
    private val wsHandler: SongbookWebSocketHandler,
    private val chzzkSessionManager: ChzzkSessionManager,
    private val mapper: ObjectMapper
) {

    @PostConstruct
    fun init() {
        runCatching { execute("ClearAllActiveSessions") }
    }

    // ── Public: allowed songs & queue ────────────────────────────────────────

    fun listAllowedSongs(chzzkId: String): List<AllowedSongDto> {
        val streamerId = resolveStreamerId(chzzkId)
        return queryRows("ListAllowedSongs", "streamerId" to streamerId).map { it.toAllowedSongDto() }
    }

    fun getQueue(chzzkId: String, forViewer: Boolean = true): List<SongDto> {
        val streamerId = resolveStreamerId(chzzkId)
        val op = if (forViewer) "ListActiveSongQueue" else "ListSongQueue"
        return queryRows(op, "streamerId" to streamerId).map { it.toSongDto() }
    }

    fun getSessionStatus(chzzkId: String): SessionStatusDto {
        val streamerId = resolveStreamerId(chzzkId)
        val rows = queryRows("GetSongbookSession", "streamerId" to streamerId)
        if (rows.isEmpty()) return SessionStatusDto(active = false)
        val row = rows.first()
        val active = row.getInt("active") == 1
        return SessionStatusDto(active = active, startedAt = row.getStringOrNull("started_at"))
    }

    // ── Public: viewer song request (from allowed list) ──────────────────────

    fun requestSong(chzzkId: String, req: SongRequestDto): SongDto {
        val streamerId = resolveStreamerId(chzzkId)
        ensureSessionActive(streamerId)

        val allowedRows = queryRows("GetAllowedSongById", "id" to req.allowedSongId)
        val allowed = allowedRows.firstOrNull() ?: throw AppException.NotFound("허용되지 않은 곡입니다")
        if (allowed.getString("streamer_id") != streamerId) throw AppException.Forbidden("이 스트리머의 허용 목록에 없는 곡입니다")

        val duplicate = queryRows("FindActiveSongByAllowedSongId", "streamerId" to streamerId, "allowedSongId" to req.allowedSongId)
        if (duplicate.isNotEmpty()) throw AppException.Conflict("이미 신청된 곡입니다")

        val position = nextPosition(streamerId)
        val song = insertSong(
            streamerId = streamerId,
            allowedSongId = req.allowedSongId,
            title = allowed.getString("title"),
            artist = allowed.getStringOrNull("artist"),
            album = allowed.getStringOrNull("album"),
            spotifyId = allowed.getStringOrNull("spotify_id"),
            spotifyUrl = allowed.getStringOrNull("spotify_url"),
            coverUrl = allowed.getStringOrNull("cover_url"),
            requestedBy = "시청자",
            source = "WEB",
            position = position
        )
        broadcast(chzzkId, "QUEUE_UPDATE", song)
        return song
    }

    fun getOwnQueue(streamerId: String): List<SongDto> =
        queryRows("ListSongQueue", "streamerId" to streamerId).map { it.toSongDto() }

    // ── Chat integration ─────────────────────────────────────────────────────

    fun requestFromChat(chzzkId: String, title: String, senderNick: String, source: String) {
        val streamerId = resolveStreamerId(chzzkId)
        val position = nextPosition(streamerId)
        val song = insertSong(
            streamerId = streamerId,
            allowedSongId = null,
            title = title,
            artist = null,
            album = null,
            spotifyId = null,
            spotifyUrl = null,
            coverUrl = null,
            requestedBy = senderNick,
            source = source,
            position = position
        )
        broadcast(chzzkId, "QUEUE_UPDATE", song)
    }

    // ── Streamer: allowed songs management ───────────────────────────────────

    fun addAllowedSong(streamerId: String, dto: SpotifyTrackDto): AllowedSongDto {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        execute("CreateAllowedSong",
            "id" to id,
            "streamerId" to streamerId,
            "title" to dto.name,
            "artist" to dto.artist,
            "album" to dto.album,
            "spotifyId" to dto.id,
            "spotifyUrl" to dto.externalUrl,
            "coverUrl" to dto.coverUrl,
            "createdAt" to now
        )
        runCatching { broadcastEvent(getChzzkId(streamerId), "ALLOWED_SONGS_UPDATED") }
        return AllowedSongDto(
            id = id,
            title = dto.name,
            artist = dto.artist.ifBlank { null },
            album = dto.album,
            spotifyId = dto.id,
            spotifyUrl = dto.externalUrl,
            coverUrl = dto.coverUrl,
            createdAt = now
        )
    }

    fun deleteAllowedSong(streamerId: String, allowedSongId: String) {
        execute("DeleteAllowedSong", "id" to allowedSongId, "streamerId" to streamerId)
        runCatching { broadcastEvent(getChzzkId(streamerId), "ALLOWED_SONGS_UPDATED") }
    }

    // ── Streamer session management ──────────────────────────────────────────

    fun startSession(streamerId: String) {
        val rows = queryRows("FindUserById", "id" to streamerId)
        val row = rows.firstOrNull() ?: throw AppException.NotFound("User not found")
        val chzzkChannelId = row.getStringOrNull("chzzk_channel_id")
            ?: throw AppException.BadRequest("치지직 채널이 연결되지 않았습니다. 마이페이지에서 스트리머 전환을 완료해 주세요")

        execute("StartSongbookSession", "streamerId" to streamerId, "startedAt" to Instant.now().toString())
        chzzkSessionManager.start(chzzkChannelId)
        broadcastEvent(chzzkChannelId, "SESSION_STARTED")
    }

    fun stopSession(streamerId: String) {
        val rows = queryRows("FindUserById", "id" to streamerId)
        val chzzkChannelId = rows.firstOrNull()?.getStringOrNull("chzzk_channel_id")

        execute("StopSongbookSession", "stoppedAt" to Instant.now().toString(), "streamerId" to streamerId)
        if (chzzkChannelId != null) {
            chzzkSessionManager.stop(chzzkChannelId)
            broadcastEvent(chzzkChannelId, "SESSION_STOPPED")
        }
    }

    // ── Streamer queue management ────────────────────────────────────────────

    fun updateStatus(songId: String, streamerId: String, status: String): SongDto {
        validateStatus(status)
        val song = requireSongOwner(songId, streamerId)
        execute("UpdateSongStatus", "status" to status, "statusForPlayed" to status, "id" to songId)
        val updated = song.copy(status = status)
        broadcast(getChzzkId(streamerId), "QUEUE_UPDATE", updated)
        return updated
    }

    fun updatePosition(songId: String, streamerId: String, position: Int): SongDto {
        val song = requireSongOwner(songId, streamerId)
        execute("UpdateSongPosition", "position" to position, "id" to songId)
        val updated = song.copy(position = position)
        broadcast(getChzzkId(streamerId), "QUEUE_UPDATE", updated)
        return updated
    }

    fun updateMemo(songId: String, streamerId: String, memo: String?): SongDto {
        val song = requireSongOwner(songId, streamerId)
        execute("UpdateSongMemo", "memo" to memo, "id" to songId)
        val updated = song.copy(memo = memo)
        broadcast(getChzzkId(streamerId), "QUEUE_UPDATE", updated)
        return updated
    }

    fun deleteSong(songId: String, streamerId: String) {
        val song = requireSongOwner(songId, streamerId)
        execute("DeleteSongFromQueue", "id" to songId)
        broadcastDelete(getChzzkId(streamerId), songId)
        song.id
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun resolveStreamerId(chzzkId: String): String {
        val rows = queryRows("FindUserByChzzkChannelId", "chzzkChannelId" to chzzkId)
        return rows.firstOrNull()?.getString("id")
            ?: throw AppException.NotFound("스트리머를 찾을 수 없습니다")
    }

    private fun getChzzkId(streamerId: String): String {
        val rows = queryRows("FindUserById", "id" to streamerId)
        return rows.firstOrNull()?.getStringOrNull("chzzk_channel_id")
            ?: throw AppException.BadRequest("치지직 채널이 연결되지 않았습니다")
    }

    private fun ensureSessionActive(streamerId: String) {
        val rows = queryRows("GetSongbookSession", "streamerId" to streamerId)
        val active = rows.firstOrNull()?.getInt("active") ?: 0
        if (active == 0) throw AppException.BadRequest("현재 신청곡을 받고 있지 않습니다")
    }

    private fun nextPosition(streamerId: String): Int {
        val rows = queryRows("GetMaxSongPosition", "streamerId" to streamerId)
        val maxPos = rows.firstOrNull()?.getInt("max_pos") ?: -1
        return maxPos + 1
    }

    private fun insertSong(
        streamerId: String, allowedSongId: String?, title: String, artist: String?, album: String?,
        spotifyId: String?, spotifyUrl: String?, coverUrl: String?,
        requestedBy: String, source: String, position: Int
    ): SongDto {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        execute("AddSongToQueue",
            "id" to id,
            "streamerId" to streamerId,
            "allowedSongId" to allowedSongId,
            "title" to title,
            "artist" to (artist ?: ""),
            "album" to album,
            "spotifyId" to spotifyId,
            "spotifyUrl" to spotifyUrl,
            "coverUrl" to coverUrl,
            "requestedBy" to requestedBy,
            "source" to source,
            "position" to position,
            "createdAt" to now
        )
        return SongDto(
            id = id, allowedSongId = allowedSongId, title = title,
            artist = artist?.ifBlank { null }, album = album,
            spotifyId = spotifyId, spotifyUrl = spotifyUrl, coverUrl = coverUrl,
            requestedBy = requestedBy, source = source, status = "PENDING",
            position = position, memo = null, createdAt = now
        )
    }

    private fun requireSongOwner(songId: String, streamerId: String): SongDto {
        val rows = queryRows("GetSongById", "id" to songId)
        val row = rows.firstOrNull() ?: throw AppException.NotFound("곡을 찾을 수 없습니다")
        if (row.getString("streamer_id") != streamerId) throw AppException.Forbidden("권한이 없습니다")
        return row.toSongDto()
    }

    private fun validateStatus(status: String) {
        val allowed = setOf("PLAYING", "PLAYED", "REJECTED", "PENDING")
        if (status !in allowed) throw AppException.BadRequest("Invalid status: $status")
    }

    private fun broadcast(chzzkId: String, event: String, song: SongDto) {
        val payload = mapper.writeValueAsString(mapOf("event" to event, "song" to song))
        wsHandler.broadcast(chzzkId, payload)
    }

    private fun broadcastEvent(chzzkId: String, event: String) {
        wsHandler.broadcast(chzzkId, """{"event":"$event"}""")
    }

    private fun broadcastDelete(chzzkId: String, songId: String) {
        wsHandler.broadcast(chzzkId, """{"event":"SONG_DELETED","songId":"$songId"}""")
    }

    private fun Map<String, JsonElement>.toSongDto() = SongDto(
        id = getString("id"),
        allowedSongId = getStringOrNull("allowed_song_id"),
        title = getString("title"),
        artist = getStringOrNull("artist")?.ifBlank { null },
        album = getStringOrNull("album"),
        spotifyId = getStringOrNull("spotify_id"),
        spotifyUrl = getStringOrNull("spotify_url"),
        coverUrl = getStringOrNull("cover_url"),
        requestedBy = getString("requested_by"),
        source = getStringOrNull("source") ?: "WEB",
        status = getStringOrNull("status") ?: "PENDING",
        position = getInt("position"),
        memo = getStringOrNull("memo"),
        createdAt = getString("created_at")
    )

    private fun Map<String, JsonElement>.toAllowedSongDto() = AllowedSongDto(
        id = getString("id"),
        title = getString("title"),
        artist = getStringOrNull("artist")?.ifBlank { null },
        album = getStringOrNull("album"),
        spotifyId = getStringOrNull("spotify_id"),
        spotifyUrl = getStringOrNull("spotify_url"),
        coverUrl = getStringOrNull("cover_url"),
        createdAt = getString("created_at")
    )

    private fun queryRows(op: String, vararg params: Pair<String, Any?>): List<Map<String, JsonElement>> {
        val response = udsClient.send(DbRequest(op, jsonParams(*params)))
        return when (response) {
            is DbResponse.Rows -> response.rows
            is DbResponse.Failure -> throw RuntimeException("DB error: ${response.message}")
            else -> emptyList()
        }
    }

    private fun execute(op: String, vararg params: Pair<String, Any?>) {
        val response = udsClient.send(DbRequest(op, jsonParams(*params)))
        if (response is DbResponse.Failure) throw RuntimeException("DB error: ${response.message}")
    }
}
