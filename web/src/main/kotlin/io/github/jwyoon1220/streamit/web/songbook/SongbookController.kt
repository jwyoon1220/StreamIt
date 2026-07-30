package io.github.jwyoon1220.streamit.web.songbook

import io.github.jwyoon1220.streamit.security.RateLimiter
import io.github.jwyoon1220.streamit.web.common.ApiResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import io.github.jwyoon1220.streamit.web.security.StreamItUserDetails
import io.github.jwyoon1220.streamit.web.songbook.dto.AllowedSongDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SessionStatusDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SongDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SongRequestDto
import io.github.jwyoon1220.streamit.web.songbook.dto.SpotifyTrackDto
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/songbook")
class SongbookController(
    private val songbookService: SongbookService,
    private val spotifyClient: SpotifyClient,
    private val requestRateLimiter: RateLimiter
) {

    // ── Public ───────────────────────────────────────────────────────────────

    @GetMapping("/{chzzkId}/allowed-songs")
    fun getAllowedSongs(@PathVariable chzzkId: String): ResponseEntity<ApiResponse<List<AllowedSongDto>>> =
        ResponseEntity.ok(ApiResponse.ok(songbookService.listAllowedSongs(chzzkId)))

    @GetMapping("/{chzzkId}/queue")
    fun getQueue(@PathVariable chzzkId: String): ResponseEntity<ApiResponse<List<SongDto>>> =
        ResponseEntity.ok(ApiResponse.ok(songbookService.getQueue(chzzkId, forViewer = true)))

    @GetMapping("/{chzzkId}/session")
    fun getSessionStatus(@PathVariable chzzkId: String): ResponseEntity<ApiResponse<SessionStatusDto>> =
        ResponseEntity.ok(ApiResponse.ok(songbookService.getSessionStatus(chzzkId)))

    @PostMapping("/{chzzkId}/request")
    fun requestSong(
        @PathVariable chzzkId: String,
        @RequestBody @Valid req: SongRequestDto,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<SongDto>> {
        val ip = extractClientIp(httpRequest)
        if (!requestRateLimiter.tryAcquire("songbook:$ip")) {
            throw AppException.TooManyRequests("신청 횟수가 너무 많습니다. 잠시 후 다시 시도해 주세요")
        }
        val song = songbookService.requestSong(chzzkId, req)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(song))
    }

    @GetMapping("/search/spotify")
    fun searchSpotify(@RequestParam q: String): ResponseEntity<ApiResponse<List<SpotifyTrackDto>>> {
        if (q.isBlank()) return ResponseEntity.ok(ApiResponse.ok(emptyList()))
        return ResponseEntity.ok(ApiResponse.ok(spotifyClient.search(q.take(100))))
    }

    // ── Streamer session ─────────────────────────────────────────────────────

    @PostMapping("/session/start")
    fun startSession(
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Unit>> {
        songbookService.startSession(principal.userId)
        return ResponseEntity.ok(ApiResponse.ok())
    }

    @PostMapping("/session/stop")
    fun stopSession(
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Unit>> {
        songbookService.stopSession(principal.userId)
        return ResponseEntity.ok(ApiResponse.ok())
    }

    // ── Streamer: allowed songs management ───────────────────────────────────

    @PostMapping("/allowed-songs")
    fun addAllowedSong(
        @RequestBody track: SpotifyTrackDto,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<AllowedSongDto>> {
        val song = songbookService.addAllowedSong(principal.userId, track)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(song))
    }

    @DeleteMapping("/allowed-songs/{allowedSongId}")
    fun deleteAllowedSong(
        @PathVariable allowedSongId: String,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Unit>> {
        songbookService.deleteAllowedSong(principal.userId, allowedSongId)
        return ResponseEntity.ok(ApiResponse.ok())
    }

    // ── Streamer queue management ────────────────────────────────────────────

    @GetMapping("/queue")
    fun getFullQueue(
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<List<SongDto>>> =
        ResponseEntity.ok(ApiResponse.ok(songbookService.getOwnQueue(principal.userId)))

    @PatchMapping("/queue/songs/{songId}/status")
    fun updateStatus(
        @PathVariable songId: String,
        @RequestBody body: Map<String, String>,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<SongDto>> {
        val status = body["status"] ?: throw AppException.BadRequest("status 필드가 필요합니다")
        val song = songbookService.updateStatus(songId, principal.userId, status)
        return ResponseEntity.ok(ApiResponse.ok(song))
    }

    @PatchMapping("/queue/songs/{songId}/position")
    fun updatePosition(
        @PathVariable songId: String,
        @RequestBody body: Map<String, Int>,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<SongDto>> {
        val position = body["position"] ?: throw AppException.BadRequest("position 필드가 필요합니다")
        val song = songbookService.updatePosition(songId, principal.userId, position)
        return ResponseEntity.ok(ApiResponse.ok(song))
    }

    @PatchMapping("/queue/songs/{songId}/memo")
    fun updateMemo(
        @PathVariable songId: String,
        @RequestBody body: Map<String, String?>,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<SongDto>> {
        val song = songbookService.updateMemo(songId, principal.userId, body["memo"])
        return ResponseEntity.ok(ApiResponse.ok(song))
    }

    @DeleteMapping("/queue/songs/{songId}")
    fun deleteSong(
        @PathVariable songId: String,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Unit>> {
        songbookService.deleteSong(songId, principal.userId)
        return ResponseEntity.ok(ApiResponse.ok())
    }
}
